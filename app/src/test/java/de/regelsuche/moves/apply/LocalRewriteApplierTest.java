package de.regelsuche.moves.apply;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.moves.model.RewriteMoveKind;
import de.regelsuche.moves.apply.LocalRewriteApplier.LocalRewriteResult;
import de.regelsuche.moves.enumerate.Depth1MoveEnumerator.CandidateMove;
import de.regelsuche.moves.enumerate.TreeLocalMoveEnumerator;
import de.regelsuche.moves.enumerate.TreePosition;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LocalRewriteApplierTest {

    private final TreeLocalMoveEnumerator enumerator = new TreeLocalMoveEnumerator();
    private final LocalRewriteApplier applier = new LocalRewriteApplier();
    private final ExpressionParser parser = new ExpressionParser();

    // ── String-based API ──────────────────────────────────────────────────────

    @Test
    void appliesRootRewriteToFullExpression() {
        LocalRewriteResult result = applyCompleteSquare("x^2 + 6*x + 5", "root");

        assertTrue(result.success(), result.failureReason());
        assertEquals("x ^ 2 + 6 * x + 5", result.subtreeBefore());
        assertEquals("(x + 3) ^ 2 - 4", result.subtreeAfter());
        assertEquals("(x + 3) ^ 2 - 4", result.expressionAfter());
        assertEquals("COMPLETE_SQUARE", result.kind());
        assertEquals(2, result.bindings().size());
        assertRoundTrips(result);
    }

    @Test
    void appliesNestedRewriteInsideSinToFullExpression() {
        LocalRewriteResult result = applyCompleteSquare(
                "sin(x^2 + 6*x + 5)",
                "000");

        assertTrue(result.success(), result.failureReason());
        assertEquals("x ^ 2 + 6 * x + 5", result.subtreeBefore());
        assertEquals("(x + 3) ^ 2 - 4", result.subtreeAfter());
        assertEquals("sin((x + 3) ^ 2 - 4)", result.expressionAfter());
        assertRoundTrips(result);
    }

    @Test
    void appliesRewriteOnLeftSideOfBinaryExpression() {
        LocalRewriteResult result = applyCompleteSquare(
                "(x^2 + 6*x + 5) + y",
                "000");

        assertTrue(result.success(), result.failureReason());
        assertEquals("(x + 3) ^ 2 - 4 + y", result.expressionAfter());
        assertRoundTrips(result);
    }

    @Test
    void appliesRewriteOnRightSideOfBinaryExpression() {
        LocalRewriteResult result = applyCompleteSquare(
                "y + (x^2 + 6*x + 5)",
                "001");

        assertTrue(result.success(), result.failureReason());
        assertEquals("y + (x + 3) ^ 2 - 4", result.expressionAfter());
        assertRoundTrips(result);
    }

    @Test
    void stalePositionReturnsFailure() {
        List<TreeLocalMoveEnumerator.LocalCandidateMove> moves = enumerator.enumerate("sin(x^2 + 6*x + 5)");
        TreeLocalMoveEnumerator.LocalCandidateMove nested = moves.stream()
                .filter(candidate -> "000".equals(candidate.position().pathKey()))
                .filter(candidate -> candidate.move().kind() == RewriteMoveKind.COMPLETE_SQUARE)
                .findFirst()
                .orElseThrow();
        TreePosition stale = new TreePosition(
                nested.position().path(),
                "stale subtree snapshot");

        LocalRewriteResult result = applier.apply(
                "sin(x^2 + 6*x + 5)",
                stale,
                nested.move());

        assertFalse(result.success());
        assertEquals("position is stale", result.failureReason());
        assertTrue(result.expressionAfter() == null || result.expressionAfter().isBlank());
    }

    @Test
    void invalidAndMissingPositionsReportDistinctFailures() {
        List<CandidateMove> candidates = enumerator.enumerate("x^2 + 6*x + 5").stream()
                .filter(candidate -> "root".equals(candidate.position().pathKey()))
                .filter(candidate -> candidate.move().kind() == RewriteMoveKind.COMPLETE_SQUARE)
                .map(TreeLocalMoveEnumerator.LocalCandidateMove::move)
                .toList();
        assertFalse(candidates.isEmpty());

        LocalRewriteResult invalid = applier.apply(
                "x + 1",
                new TreePosition(List.of(2), "invalid"),
                candidates);
        LocalRewriteResult missing = applier.apply(
                "x + 1",
                new TreePosition(List.of(0, 0), "missing"),
                candidates);

        assertFalse(invalid.success());
        assertEquals("position path is invalid", invalid.failureReason());
        assertFalse(missing.success());
        assertEquals("position is not present in expression", missing.failureReason());
    }

    // ── Expr-based API ────────────────────────────────────────────────────────

    @Test
    void exprApiAppliesRootRewrite() {
        Expr root = parser.parseTerm("x^2 + 6*x + 5");
        List<TreeLocalMoveEnumerator.LocalCandidateMove> matches = enumerator.enumerate("x^2 + 6*x + 5")
                .stream()
                .filter(c -> "root".equals(c.position().pathKey()))
                .filter(c -> c.move().kind() == RewriteMoveKind.COMPLETE_SQUARE)
                .toList();
        assertFalse(matches.isEmpty(), "no COMPLETE_SQUARE matches at root");

        TreePosition position = matches.getFirst().position();
        List<CandidateMove> candidates = matches.stream()
                .map(TreeLocalMoveEnumerator.LocalCandidateMove::move)
                .toList();

        LocalRewriteResult result = applier.apply(root, position, candidates);

        assertTrue(result.success(), result.failureReason());
        assertEquals("(x + 3) ^ 2 - 4", result.expressionAfter());
        assertRoundTrips(result);
    }

    @Test
    void exprApiAppliesNestedRewriteInsideSin() {
        Expr root = parser.parseTerm("sin(x^2 + 6*x + 5)");
        List<TreeLocalMoveEnumerator.LocalCandidateMove> matches = enumerator.enumerate("sin(x^2 + 6*x + 5)")
                .stream()
                .filter(c -> "000".equals(c.position().pathKey()))
                .filter(c -> c.move().kind() == RewriteMoveKind.COMPLETE_SQUARE)
                .toList();
        assertFalse(matches.isEmpty(), "no COMPLETE_SQUARE matches at 000");

        TreePosition position = matches.getFirst().position();
        List<CandidateMove> candidates = matches.stream()
                .map(TreeLocalMoveEnumerator.LocalCandidateMove::move)
                .toList();

        LocalRewriteResult result = applier.apply(root, position, candidates);

        assertTrue(result.success(), result.failureReason());
        assertEquals("sin((x + 3) ^ 2 - 4)", result.expressionAfter());
        assertRoundTrips(result);
    }

    @Test
    void exprApiNullRootReturnsFailure() {
        List<TreeLocalMoveEnumerator.LocalCandidateMove> matches =
                enumerator.enumerate("x^2 + 6*x + 5").stream()
                        .filter(c -> "root".equals(c.position().pathKey()))
                        .filter(c -> c.move().kind() == RewriteMoveKind.COMPLETE_SQUARE)
                        .toList();
        TreePosition pos = matches.getFirst().position();
        List<CandidateMove> candidates = matches.stream()
                .map(TreeLocalMoveEnumerator.LocalCandidateMove::move).toList();

        LocalRewriteResult result = applier.apply((Expr) null, pos, candidates);

        assertFalse(result.success());
        assertNotNull(result.failureReason());
    }

    // ── Shared TreePosition contract ──────────────────────────────────────────

    @Test
    void treePositionReplacesTheRootWithoutCopyingAnAncestor() {
        Expr root = parser.parseTerm("x + 1");
        Expr replacement = new VariableExpr("y");
        TreePosition position = new TreePosition(List.of(), "x + 1");

        TreePosition.SelectionResult selection = position.selectAt(root);
        TreePosition.ReplacementResult result = position.replaceAt(root, replacement);

        assertTrue(selection.success());
        assertSame(root, selection.selectedSubtree().orElseThrow());
        assertTrue(result.success());
        assertSame(root, result.selectedSubtree().orElseThrow());
        assertSame(replacement, result.rewrittenRoot().orElseThrow());
        assertEquals(0, result.copiedAncestors());
    }

    @Test
    void treePositionPreservesUntouchedReferences() {
        FunctionExpr root = (FunctionExpr) parser.parseTerm("f(x + y, z)");
        BinaryExpr originalSum = (BinaryExpr) root.arguments().getFirst();
        Expr untouchedLeft = originalSum.left();
        Expr untouchedSecondArgument = root.arguments().get(1);
        Expr replacement = new VariableExpr("t");
        TreePosition position = new TreePosition(List.of(0, 1), "y");

        TreePosition.ReplacementResult result = position.replaceAt(root, replacement);

        assertTrue(result.success());
        assertSame(originalSum.right(), result.selectedSubtree().orElseThrow());
        assertEquals(2, result.copiedAncestors());
        FunctionExpr rewritten = (FunctionExpr) result.rewrittenRoot().orElseThrow();
        BinaryExpr rewrittenSum = (BinaryExpr) rewritten.arguments().getFirst();
        assertSame(untouchedLeft, rewrittenSum.left());
        assertSame(replacement, rewrittenSum.right());
        assertSame(untouchedSecondArgument, rewritten.arguments().get(1));
        assertEquals("f(x + t, z)", ExpressionFormatter.format(rewritten));
    }

    @Test
    void treePositionDistinguishesInvalidAndMissingPaths() {
        Expr root = parser.parseTerm("x + 1");
        Expr replacement = new VariableExpr("y");
        TreePosition negativePosition = new TreePosition(List.of(-1), "negative");
        TreePosition invalidBinaryPosition = new TreePosition(List.of(2), "invalid");
        TreePosition missingPosition = new TreePosition(List.of(0, 0), "missing");

        TreePosition.SelectionResult negativeSelection = negativePosition.selectAt(root);
        TreePosition.SelectionResult invalidSelection = invalidBinaryPosition.selectAt(root);
        TreePosition.SelectionResult missingSelection = missingPosition.selectAt(root);
        TreePosition.ReplacementResult invalidReplacement =
                invalidBinaryPosition.replaceAt(root, replacement);
        TreePosition.ReplacementResult missingReplacement =
                missingPosition.replaceAt(root, replacement);

        assertFalse(negativeSelection.success());
        assertEquals(TreePosition.Status.INVALID_PATH, negativeSelection.status());
        assertFalse(invalidSelection.success());
        assertEquals(TreePosition.Status.INVALID_PATH, invalidSelection.status());
        assertFalse(missingSelection.success());
        assertEquals(TreePosition.Status.POSITION_NOT_PRESENT, missingSelection.status());
        assertFalse(invalidReplacement.success());
        assertEquals(TreePosition.Status.INVALID_PATH, invalidReplacement.status());
        assertFalse(missingReplacement.success());
        assertEquals(TreePosition.Status.POSITION_NOT_PRESENT, missingReplacement.status());
    }

    @Test
    void treePositionHandlesDeepPathsIteratively() {
        int depth = 8_000;
        Expr root = new VariableExpr("x");
        List<Integer> path = new ArrayList<>(depth);
        for (int index = 0; index < depth; index++) {
            root = new FunctionExpr("f", List.of(root));
            path.add(0);
        }
        Expr replacement = new VariableExpr("y");
        TreePosition position = new TreePosition(path, "x");

        TreePosition.ReplacementResult result = position.replaceAt(root, replacement);
        TreePosition.SelectionResult replayed =
                position.selectAt(result.rewrittenRoot().orElseThrow());

        assertTrue(result.success());
        assertEquals(depth, result.copiedAncestors());
        assertTrue(replayed.success());
        assertSame(replacement, replayed.selectedSubtree().orElseThrow());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private LocalRewriteResult applyCompleteSquare(String expression, String pathKey) {
        List<TreeLocalMoveEnumerator.LocalCandidateMove> matches = enumerator.enumerate(expression).stream()
                .filter(candidate -> pathKey.equals(candidate.position().pathKey()))
                .filter(candidate -> candidate.move().kind() == RewriteMoveKind.COMPLETE_SQUARE)
                .toList();
        assertFalse(matches.isEmpty(), () -> "no COMPLETE_SQUARE matches at " + pathKey);
        TreePosition position = matches.getFirst().position();
        List<CandidateMove> candidates = matches.stream()
                .map(TreeLocalMoveEnumerator.LocalCandidateMove::move)
                .toList();
        return applier.apply(expression, position, candidates);
    }

    private void assertRoundTrips(LocalRewriteResult result) {
        assertTrue(result.success(), result.failureReason());
        assertNotNull(result.expressionAfter());

        Expr parsedAfter = parser.parseTerm(result.expressionAfter());
        String renderedAfter = ExpressionFormatter.format(parsedAfter);
        Expr reparsedAfter = parser.parseTerm(renderedAfter);

        assertEquals(parsedAfter, reparsedAfter);
        assertEquals(renderedAfter, ExpressionFormatter.format(reparsedAfter));
    }
}
