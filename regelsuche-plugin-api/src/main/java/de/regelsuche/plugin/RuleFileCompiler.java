package de.regelsuche.plugin;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.ConditionalPatternRewriteRule;
import de.regelsuche.transform.PatternExpr;
import de.regelsuche.transform.RequiredAssumptionTemplate;
import de.regelsuche.transform.RewriteKind;
import de.regelsuche.transform.RewriteRule;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Compiles the supported rule-file language into the ordinary typed rewrite
 * contract. Declarations remain unverified: syntax, a tag or registration
 * never grants mathematical proof authority.
 *
 * <p>Typed parameters currently range over real scalar expressions. Hypotheses
 * accept one arithmetic comparison using {@code = != < <= > >=} or their
 * Unicode equivalents. Their conditions and inferred denominator restrictions
 * execute through {@link ConditionalPatternRewriteRule}, including for legacy
 * declarations. Unsupported conditions and unbound placeholders are errors.</p>
 */
public final class RuleFileCompiler {
    private static final Pattern COMPARISON = Pattern.compile("!=|≠|<=|≤|>=|≥|=|<|>");
    private final ExpressionParser parser = new ExpressionParser();

    /**
     * Compiles one declaration without registering or executing it. Both-way
     * rules produce {@code .forward} and {@code .backward} identities, with
     * binding and side-condition checks performed independently per direction.
     *
     * @throws IllegalArgumentException if the declaration cannot be represented
     *         with its complete semantics by the supported rewrite contract
     */
    public List<RewriteRule> compile(RuleFileParser.RuleDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        if (definition.id() == null || !definition.id().matches("[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid rule identity");
        }
        Set<String> parameters = new LinkedHashSet<>();
        for (var parameter : definition.parameters()) {
            if (!parameters.add(parameter.name())) {
                throw new IllegalArgumentException("Duplicate binder '" + parameter.name() + "'");
            }
        }
        Set<String> names = new LinkedHashSet<>(parameters);
        for (var hypothesis : definition.hypotheses()) {
            if (!names.add(hypothesis.name())) {
                throw new IllegalArgumentException("Duplicate binder '" + hypothesis.name() + "'");
            }
        }
        boolean typed = definition.typed() || !parameters.isEmpty() || !definition.hypotheses().isEmpty();
        Set<String> allowed = typed ? parameters : null;
        PatternExpr source = expression(definition.pattern(), allowed);
        PatternExpr target = expression(definition.replace(), allowed);
        List<RequiredAssumptionTemplate> requirements = new ArrayList<>();
        for (String parameter : parameters) {
            requirements.add(new RequiredAssumptionTemplate(Assumption.Kind.REAL, PatternExpr.var(parameter)));
        }
        for (var hypothesis : definition.hypotheses()) {
            requirements.addAll(comparison(hypothesis.predicate(), allowed));
        }
        for (var condition : definition.conditions()) {
            addLegacyCondition(condition, source, allowed, requirements);
        }
        int costDelta;
        try {
            costDelta = Math.negateExact(definition.priority());
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Rule priority is outside the supported cost range", ex);
        }
        return switch (Objects.requireNonNull(definition.direction(), "direction")) {
            case FORWARD -> List.of(rule(definition.id(), source, target, requirements, costDelta));
            case BACKWARD -> List.of(rule(definition.id(), target, source, requirements, costDelta));
            case BOTH -> List.of(
                rule(definition.id() + ".forward", source, target, requirements, costDelta),
                rule(definition.id() + ".backward", target, source, requirements, costDelta));
        };
    }

    private RewriteRule rule(String id, PatternExpr source, PatternExpr target,
            List<RequiredAssumptionTemplate> requirements, int costDelta) {
        return new ConditionalPatternRewriteRule(id, source, target, requirements,
            RewriteKind.NORMALIZE, false, costDelta, false);
    }

    private PatternExpr expression(String text, Set<String> allowed) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Empty rule expression");
        return pattern(parser.parseTerm(text), allowed);
    }

    private PatternExpr pattern(Expr expression, Set<String> allowed) {
        return switch (expression) {
            case NumberExpr number -> PatternExpr.num(number.value());
            case VariableExpr variable -> {
                if (allowed != null && !allowed.contains(variable.name())) {
                    throw new IllegalArgumentException("Undeclared parameter '" + variable.name() + "'");
                }
                yield PatternExpr.var(variable.name());
            }
            case BinaryExpr binary -> PatternExpr.op(binary.operator(),
                pattern(binary.left(), allowed), pattern(binary.right(), allowed));
            case FunctionExpr function -> new PatternExpr.Function(function.name(),
                function.arguments().stream().map(argument -> pattern(argument, allowed)).toList());
        };
    }

    private List<RequiredAssumptionTemplate> comparison(String predicate, Set<String> allowed) {
        String text = unwrap(predicate.trim());
        var matcher = COMPARISON.matcher(text);
        if (!matcher.find()) throw new IllegalArgumentException("Unsupported hypothesis '" + predicate
            + "'; expected one arithmetic comparison");
        int start = matcher.start();
        int end = matcher.end();
        String operator = matcher.group();
        if (matcher.find()) throw new IllegalArgumentException("Use separate named hypotheses for multiple comparisons");
        PatternExpr left = expression(text.substring(0, start).trim(), allowed);
        PatternExpr right = expression(text.substring(end).trim(), allowed);
        return switch (operator) {
            case "!=", "≠" -> List.of(RequiredAssumptionTemplate.nonZero(difference(left, right)));
            case ">" -> List.of(RequiredAssumptionTemplate.positive(difference(left, right)));
            case ">=", "≥" -> List.of(RequiredAssumptionTemplate.nonNegative(difference(left, right)));
            case "<" -> List.of(RequiredAssumptionTemplate.positive(difference(right, left)));
            case "<=", "≤" -> List.of(RequiredAssumptionTemplate.nonNegative(difference(right, left)));
            case "=" -> List.of(RequiredAssumptionTemplate.nonNegative(difference(left, right)),
                RequiredAssumptionTemplate.nonNegative(difference(right, left)));
            default -> throw new IllegalArgumentException("Unsupported comparison " + operator);
        };
    }

    private static PatternExpr difference(PatternExpr left, PatternExpr right) {
        return right instanceof PatternExpr.LiteralNumber number && number.value().isZero()
            ? left : PatternExpr.op(BinaryOperator.SUB, left, right);
    }

    private static String unwrap(String text) {
        while (text.startsWith("(") && text.endsWith(")")) {
            int depth = 0;
            boolean enclosesWhole = true;
            for (int index = 0; index < text.length() - 1; index++) {
                char character = text.charAt(index);
                if (character == '(') depth++;
                if (character == ')') depth--;
                if (depth == 0) { enclosesWhole = false; break; }
            }
            if (!enclosesWhole) break;
            text = text.substring(1, text.length() - 1).trim();
        }
        return text;
    }

    private void addLegacyCondition(RuleFileParser.RuleCondition condition, PatternExpr source,
            Set<String> allowed, List<RequiredAssumptionTemplate> requirements) {
        String name = Objects.requireNonNull(condition.name(), "condition name");
        String value = Objects.requireNonNull(condition.value(), "condition value").trim();
        // These historical fields describe the scalar expression grammar. They
        // do not assert a proof, numeric bound or arbitrary plugin-side predicate.
        if (value.equals("expression") && placeholders(source).contains(name)) return;
        if (Set.of("commutative_addition", "commutative_multiplication").contains(name)
                && value.equals("true")) return;
        Assumption.Kind kind = switch (name.toLowerCase(Locale.ROOT)) {
            case "nonzero", "non_zero" -> Assumption.Kind.NON_ZERO;
            case "positive" -> Assumption.Kind.POSITIVE;
            case "nonnegative", "non_negative" -> Assumption.Kind.NON_NEGATIVE;
            case "real" -> Assumption.Kind.REAL;
            case "integer" -> Assumption.Kind.INTEGER;
            case "natural" -> Assumption.Kind.NATURAL;
            case "rational" -> Assumption.Kind.RATIONAL;
            case "invertible" -> Assumption.Kind.INVERTIBLE;
            default -> throw new IllegalArgumentException("Unsupported condition '" + name + ": " + value + "'");
        };
        requirements.add(new RequiredAssumptionTemplate(kind, expression(value, allowed)));
    }

    private static Set<String> placeholders(PatternExpr expression) {
        Set<String> names = new LinkedHashSet<>();
        switch (expression) {
            case PatternExpr.Placeholder placeholder -> names.add(placeholder.name());
            case PatternExpr.Operation operation -> {
                names.addAll(placeholders(operation.left()));
                names.addAll(placeholders(operation.right()));
            }
            case PatternExpr.Function function -> function.arguments().forEach(argument -> names.addAll(placeholders(argument)));
            case PatternExpr.LiteralNumber ignored -> { }
            case PatternExpr.LiteralVariable ignored -> { }
        }
        return names;
    }
}
