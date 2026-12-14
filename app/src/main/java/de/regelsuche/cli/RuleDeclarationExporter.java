package de.regelsuche.cli;

import de.regelsuche.plugin.RuleFileCompiler;
import de.regelsuche.plugin.RuleFileParser;
import de.regelsuche.plugin.RuleFileWriter;
import de.regelsuche.plugin.RuleRegistry;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import java.math.MathContext;
import java.util.Locale;
import java.util.stream.Collectors;

/** Exports Java conditional rules through the shared, explicitly unverified declaration contracts. */
final class RuleDeclarationExporter {
    private RuleDeclarationExporter() { }

    static String write(RuleRegistry.RuleRegistration registration) {
        if (!(registration.rule() instanceof ConditionalPatternRewriteRule rule)) {
            throw new IllegalArgumentException("Expected a conditional pattern rule: " + registration.id());
        }
        try {
            int priority;
            try {
                priority = Math.negateExact(rule.estimatedCostDelta());
            } catch (ArithmeticException exception) {
                throw new IllegalArgumentException("priority is outside the supported declaration range", exception);
            }
            // These are the executor's actual conditions. Registration metadata
            // alone cannot add, replace, or remove executable requirements.
            var conditions = rule.requiredAssumptions().stream()
                .map(template -> new RuleFileParser.RuleCondition(template.kind().name().toLowerCase(Locale.ROOT),
                    render(template.expressionPattern(), false)))
                .toList();
            var declaration = new RuleFileParser.RuleDefinition(registration.id(), 1,
                render(rule.source(), true), render(rule.target(), true),
                RuleFileParser.RuleDirection.FORWARD, priority, registration.tags(), conditions,
                registration.explanation(), "");
            var restored = (ConditionalPatternRewriteRule) new RuleFileCompiler().compile(declaration).getFirst();
            if (!rule.source().equals(restored.source())) {
                throw new IllegalArgumentException("source pattern cannot be represented without changing its matching structure");
            }
            if (!rule.target().equals(restored.target())) {
                throw new IllegalArgumentException("target pattern cannot be represented without changing its structure");
            }
            return new RuleFileWriter().write(declaration);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Cannot export conditional rule '" + rule.id() + "': "
                + exception.getMessage(), exception);
        }
    }

    private static String render(PatternExpr expression, boolean structural) {
        return switch (expression) {
            case PatternExpr.Placeholder placeholder -> placeholder.name();
            case PatternExpr.LiteralVariable literal -> throw new IllegalArgumentException(
                "literal variable '" + literal.name() + "' cannot be represented by the placeholder-only grammar");
            case PatternExpr.LiteralNumber number -> structural
                ? numericLiteral(number.value()) : "(" + number.value().canonicalText() + ")";
            case PatternExpr.Operation operation -> "(" + render(operation.left(), structural) + " "
                + operation.operator().symbol() + " " + render(operation.right(), structural) + ")";
            case PatternExpr.Function function -> function.name() + "(" + function.arguments().stream()
                .map(argument -> render(argument, structural)).collect(Collectors.joining(", ")) + ")";
        };
    }

    /** A literal pattern must return as one NumberExpr, rather than a division operation. */
    private static String numericLiteral(ExactRational value) {
        try {
            return value.toBigDecimal(MathContext.UNLIMITED).stripTrailingZeros().toPlainString();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("non-terminating numeric literal " + value.canonicalText()
                + " cannot be represented exactly as a pattern literal", exception);
        }
    }
}
