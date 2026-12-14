package de.regelsuche.cli;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.proof.LeanProofBridge;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.PatternRewriteRule;
import de.regelsuche.transform.RequiredAssumptionTemplate;
import de.regelsuche.transform.RewriteApplicabilitySchema;
import de.regelsuche.transform.RewriteRule;
import de.regelsuche.validation.CandidateProofStatus;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Projects compiled rule semantics through the existing typed Lean bridge. */
final class RuleLeanExporter {
    String export(RewriteRule rule) {
        Patterns patterns = patterns(rule);
        Map<String, Expr> bindings = new TreeMap<>();
        bindNames(patterns.source(), bindings);
        bindNames(patterns.target(), bindings);
        patterns.assumptions().forEach(condition -> bindNames(condition.expressionPattern(), bindings));

        var attempt = new LeanProofBridge().prove(
            ExpressionFormatter.formatStructure(patterns.source().instantiate(bindings)),
            ExpressionFormatter.formatStructure(patterns.target().instantiate(bindings)),
            patterns.assumptions().stream().map(condition -> condition.instantiate(bindings)).toList());
        if (attempt.status() != CandidateProofStatus.FORMALLY_PROVABLE) {
            throw new IllegalArgumentException(attempt.artifact());
        }
        // FORMALLY_PROVABLE is the bridge's artifact-generation status. No
        // external prover has run, and the CLI must report generated/unverified.
        return attempt.artifact();
    }

    private static Patterns patterns(RewriteRule rule) {
        if (rule instanceof ConditionalPatternRewriteRule conditional) {
            return new Patterns(conditional.source(), conditional.target(), conditional.requiredAssumptions());
        }
        if (rule.getClass() == PatternRewriteRule.class) {
            PatternRewriteRule pattern = (PatternRewriteRule) rule;
            return new Patterns(pattern.source(), pattern.target(),
                RewriteApplicabilitySchema.inferNonZeroDenominatorAssumptions(pattern.source(), pattern.target()));
        }
        throw new IllegalArgumentException("Lean export requires a supported compiled pattern rule: " + rule.id());
    }

    private static void bindNames(PatternExpr pattern, Map<String, Expr> bindings) {
        switch (pattern) {
            case PatternExpr.Placeholder placeholder ->
                bindings.putIfAbsent(placeholder.name(), new VariableExpr(placeholder.name()));
            case PatternExpr.Operation operation -> {
                bindNames(operation.left(), bindings);
                bindNames(operation.right(), bindings);
            }
            case PatternExpr.Function function -> function.arguments().forEach(argument -> bindNames(argument, bindings));
            case PatternExpr.LiteralNumber ignored -> { }
            case PatternExpr.LiteralVariable ignored -> { }
        }
    }

    private record Patterns(PatternExpr source, PatternExpr target, List<RequiredAssumptionTemplate> assumptions) { }
}
