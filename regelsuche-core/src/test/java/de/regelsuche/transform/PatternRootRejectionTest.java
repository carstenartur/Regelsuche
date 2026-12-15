package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.retention.RetainedGraph;
import de.regelsuche.retention.RetainedOperation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PatternRootRejectionTest {
    private final ExpressionParser parser = new ExpressionParser();

    @Test
    void ordinaryAttemptsMatchTheObservedContinuationAcrossRootShapesAndBudgets() {
        var patterns = new ArrayList<>(List.of(
            PatternExpr.var("A"), PatternExpr.num(2), PatternExpr.variable("x"),
            PatternExpr.fn("f", PatternExpr.var("A")),
            PatternExpr.fn("f", PatternExpr.var("A"), PatternExpr.var("B"))));
        for (BinaryOperator operator : BinaryOperator.values()) {
            patterns.add(PatternExpr.op(operator, PatternExpr.var("A"), PatternExpr.var("B")));
        }
        patterns.add(PatternExpr.op(BinaryOperator.ADD, PatternExpr.var("A"), PatternExpr.var("A")));
        List<Expr> inputs = List.of("0", "2", "x", "y", "x+y", "x*y", "x-y", "x/y", "x^2",
                "f(x)", "f(x,y)", "g(x)", "x+(y+z)", "y+x", "2*2", "x+x")
            .stream().map(parser::parseTerm).toList();
        for (var profile : List.of(RecognitionProfile.exact(), RecognitionProfile.arithmeticAc())) {
            for (var pattern : patterns) {
                for (Expr input : inputs) {
                    for (int branches : new int[]{1, 10_000}) {
                        for (Map<String, Expr> seed : List.of(Map.<String, Expr>of(), Map.of("A", parser.parseTerm("x")))) {
                            var bindings = new HashMap<>(seed);
                            var ordinary = EquivalenceAwarePatternMatcher.matchDetailed(
                                pattern, input, bindings, profile, branches);
                            EquivalenceAwarePatternMatcher.MatchAttempt observed;
                            var sink = new CountingSink();
                            try (var scope = RetainedOperation.open(sink)) {
                                long workBefore = sink.work;
                                int checkpointsBefore = sink.checkpoints;
                                observed = EquivalenceAwarePatternMatcher.matchDetailed(
                                    pattern, input, new HashMap<>(seed), profile, branches);
                                assertTrue(sink.work > workBefore, "the matcher must retain its observed work");
                                assertTrue(sink.checkpoints > checkpointsBefore, "the matcher must observe its workspace");
                            }
                            assertEquals(observed, ordinary, () -> pattern + " / " + input + " / " + profile);
                            assertEquals(seed, bindings, "detailed attempts do not publish partial bindings");
                        }
                    }
                }
            }
        }
    }

    @Test
    void algebraicRecognitionStillCrossesRootShapes() {
        assertTrue(EquivalenceAwarePatternMatcher.matchDetailed(
            PatternExpr.num(4), parser.parseTerm("2*2"), Map.of(), RecognitionProfile.algebraicAc()).matched());
        assertTrue(EquivalenceAwarePatternMatcher.matchDetailed(
            PatternExpr.op(BinaryOperator.POW, PatternExpr.var("A"), PatternExpr.num(2)),
            parser.parseTerm("x*x"), Map.of(), RecognitionProfile.algebraicAc()).matched());
    }

    @Test
    void definiteFailurePreservesBooleanCallerBindingsAndInputValidation() {
        var bindings = new HashMap<>(Map.of("A", parser.parseTerm("x")));
        assertFalse(EquivalenceAwarePatternMatcher.match(
            PatternExpr.op(BinaryOperator.ADD, PatternExpr.var("A"), PatternExpr.var("B")),
            parser.parseTerm("x*y"), bindings, RecognitionProfile.exact()));
        assertEquals(Map.of("A", parser.parseTerm("x")), bindings);
        bindings.put("invalid", null);
        assertThrows(NullPointerException.class, () -> EquivalenceAwarePatternMatcher.matchDetailed(
            PatternExpr.num(2), parser.parseTerm("x"), bindings, RecognitionProfile.exact()));
        assertThrows(IllegalArgumentException.class, () -> EquivalenceAwarePatternMatcher.matchDetailed(
            PatternExpr.num(2), parser.parseTerm("x"), Map.of(), RecognitionProfile.exact(), 0));
    }

    @Test
    void incompatibleRootsStillPropagateAnObservedBudgetAbort() {
        var sink = new CountingSink();
        PatternExpr pattern = PatternExpr.num(2);
        Expr input = parser.parseTerm("x");
        RecognitionProfile profile = RecognitionProfile.exact();
        try (var scope = RetainedOperation.open(sink)) {
            sink.abort = true;
            try {
                assertSame(sink.failure, assertThrows(IllegalStateException.class,
                    () -> EquivalenceAwarePatternMatcher.matchDetailed(
                        pattern, input, Map.of(), profile)));
            } finally {
                sink.abort = false;
            }
        }
    }

    private static final class CountingSink implements RetainedOperation.Sink {
        private long work;
        private int checkpoints;
        private boolean abort;
        private final IllegalStateException failure = new IllegalStateException("matcher-budget-exhausted");
        @Override public void executionWork(long units) {
            if (abort) throw failure;
            work += units;
        }
        @Override public void validationWork(long units) { work += units; }
        @Override public void checkpoint() { checkpoints++; }
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) { }
    }
}
