package de.regelsuche.egraph.proof;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.work.DeclaredWorkBudget;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ScalarProofWorkAdmissionTest {
    private final ExpressionParser parser = new ExpressionParser();

    @Test void constructionAndDetachedReplayShareExactlyTheObservedProofWork() {
        var rules = AstRewriteTransformationEngine.allBuiltInRules();
        var context = ScalarExtractionProof.Context.create(rules, List.of(), "a".repeat(40));
        var source = parser.parseTerm("x+0");
        var target = parser.parseTerm("x");
        var observations = List.of(new ScalarExtractionProof.Lemma("ast_add_zero_right", source, target));
        var observed = new AtomicLong();
        var legacy = ScalarExtractionProof.buildObserved(source, target, context, observations, ProofLimits.defaults(), observed::addAndGet);
        var exact = new DeclaredWorkBudget("proof-test/v1", List.of("proof"), observed.get()).open();
        var bounded = ScalarExtractionProof.buildBudgeted(source, target, context, observations, ProofLimits.defaults(), exact.before("proof"));
        assertEquals(legacy, bounded);
        assertArrayEquals(ScalarCertificateCodec.encode(legacy.orElseThrow(), ProofLimits.defaults()),
            ScalarCertificateCodec.encode(bounded.orElseThrow(), ProofLimits.defaults()));
        assertEquals(observed.get(), exact.finish().totalUnits().orElseThrow());

        var shortRun = new DeclaredWorkBudget("proof-test/v1", List.of("proof"), observed.get() - 1).open();
        assertThrows(DeclaredWorkBudget.Exhausted.class, () -> ScalarExtractionProof.buildBudgeted(source, target, context,
            observations, ProofLimits.defaults(), shortRun.before("proof")));
        assertEquals(DeclaredWorkBudget.Status.BUDGET_EXHAUSTED, shortRun.finish().status());
    }

    @Test void zeroAllowanceStopsTheSyntaxBuilderBeforeItInternsTheInput() {
        var ledger = new DeclaredWorkBudget("syntax-test/v1", List.of("source"), 0).open();
        var builder = new ExtractionProofBuilder(List.of(), ProofLimits.defaults(), ledger.before("source"));
        assertThrows(DeclaredWorkBudget.Exhausted.class, () -> builder.addExpression(parser.parseTerm("x+y")));
        assertEquals(0, builder.workUsed());
        assertEquals(0, ledger.finish().observedUnits());
    }

    @Test void aRejectedWitnessKeepsItsWorkAndCannotConvertGlobalExhaustionIntoRejection() {
        var context = ScalarExtractionProof.Context.create(AstRewriteTransformationEngine.allBuiltInRules(), List.of(), "a".repeat(40));
        var invalid = new ScalarExtractionProof.Lemma("ast_add_zero_right", parser.parseTerm("x+1"), parser.parseTerm("x"));
        var observed = new AtomicLong();
        assertFalse(ScalarExtractionProof.admitsObserved(context, invalid, observed::addAndGet));
        var ledger = new DeclaredWorkBudget("proof-test/v1", List.of("proof"), observed.get()).open();
        assertFalse(ScalarExtractionProof.admitsBudgeted(context, invalid, ledger.before("proof")));
        assertEquals(observed.get(), ledger.finish().observedUnits());
        var limited = new DeclaredWorkBudget("proof-test/v1", List.of("proof"), observed.get() / 2).open();
        assertThrows(DeclaredWorkBudget.Exhausted.class, () -> ScalarExtractionProof.admitsBudgeted(context, invalid, limited.before("proof")));
        assertEquals(DeclaredWorkBudget.Status.BUDGET_EXHAUSTED, limited.finish().status());
    }
}
