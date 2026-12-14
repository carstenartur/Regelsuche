package de.regelsuche.transform;

import de.regelsuche.ast.Expr;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;

/**
 * Presents an ordered Regelsuche derivation in a readable calculation format.
 *
 * <p>This adapter checks structural continuity and displays existing transformation
 * metadata. It neither executes rules nor proves their equivalence, and its output
 * is not Lean proof code. Residual assumptions remain conditions of the entire
 * derivation, including when later steps report no additional assumptions.</p>
 */
public final class CalcDerivationFormatter {
    private final ExpressionParser parser = new ExpressionParser();

    /** One actual transformation together with the expression supplied as its source. */
    public record Step(String sourceExpression, Transformation transformation) {
        public Step {
            Objects.requireNonNull(sourceExpression, "sourceExpression");
            Objects.requireNonNull(transformation, "transformation");
        }
    }

    /**
     * Formats terms using the existing parser and structure-preserving formatter.
     * Whitespace and redundant parentheses may differ between source boundaries;
     * algebraically equivalent but structurally different terms break the chain.
     * The final conditions are a sorted union of the supplied residual assumptions.
     *
     * @param initialExpression the starting term
     * @param steps transformations in execution order; an empty list is an identity
     * @return deterministic calculation text with LF line endings and a final LF
     * @throws NullPointerException if an argument or step is null
     * @throws IllegalArgumentException if a term is malformed, the chain is broken,
     *         or a step differs from a source already bound by its provenance
     */
    public String format(String initialExpression, List<Step> steps) {
        Expr current = parse(initialExpression, "Initial expression");
        List<Step> orderedSteps = List.copyOf(Objects.requireNonNull(steps, "steps"));
        Set<String> conditions = new TreeSet<>();
        StringBuilder output = new StringBuilder(
            "-- Regelsuche derivation (display only; not a Lean proof)\ncalc\n  ");
        output.append(ExpressionFormatter.formatStructure(current)).append('\n');

        for (int index = 0; index < orderedSteps.size(); index++) {
            Step step = orderedSteps.get(index);
            String location = "Step " + (index + 1);
            Expr source = parse(step.sourceExpression(), location + " source");
            if (!current.equals(source)) {
                throw new IllegalArgumentException(location
                    + " source does not structurally match the preceding expression");
            }
            Transformation transformation = step.transformation();
            requireProvenanceSource(transformation.provenance(), source, location);
            current = parse(transformation.transformedExpression(), location + " target");
            appendStep(output, current, transformation);
            conditions.addAll(transformation.assumptions());
        }

        if (orderedSteps.isEmpty()) {
            output.append("-- identity derivation (0 steps)\n");
        }
        return output.append("-- accumulated conditions: ").append(labels(conditions))
            .append('\n').toString();
    }

    private Expr parse(String expression, String location) {
        Objects.requireNonNull(expression, location);
        try {
            return parser.parseTerm(expression);
        } catch (IllegalArgumentException failure) {
            throw new IllegalArgumentException(location + " is not a valid expression", failure);
        }
    }

    private void requireProvenanceSource(TransformationProvenance provenance, Expr source, String location) {
        String boundSource = switch (provenance) {
            case TransformationProvenance.PrimitiveRewriteSequence ignored -> null;
            case TransformationProvenance.ExactTheoryStep step -> step.evidence().binding().sourceExpression();
            case TransformationProvenance.Sequence sequence -> sequence.sourceExpression();
        };
        if (boundSource != null && !source.equals(parse(boundSource, location + " provenance source"))) {
            throw new IllegalArgumentException(location
                + " source does not structurally match its bound provenance");
        }
    }

    private static void appendStep(StringBuilder output, Expr target, Transformation transformation) {
        output.append("    = ").append(ExpressionFormatter.formatStructure(target)).append('\n')
            .append("      -- rule: ").append(quote(transformation.rule()))
            .append("; primitives: ").append(labels(transformation.primitiveRuleIds())).append('\n')
            .append("      -- status: ").append(transformation.equivalencePreservingByConstruction()
                ? "equivalence-preserving by construction" : "declared/unverified").append('\n')
            .append("      -- residual assumptions: ")
            .append(labels(transformation.assumptions())).append('\n');
    }

    private static String labels(Iterable<String> values) {
        StringJoiner joined = new StringJoiner(", ", "[", "]");
        for (String value : values) {
            joined.add(quote(value));
        }
        return joined.toString();
    }

    /** Quoted labels cannot add lines, terminal controls or invisible direction changes. */
    private static String quote(String value) {
        StringBuilder quoted = new StringBuilder("\"");
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                case '\n' -> quoted.append("\\n");
                case '\r' -> quoted.append("\\r");
                case '\t' -> quoted.append("\\t");
                default -> {
                    if (unsafeCharacter(character)) {
                        quoted.append("\\u");
                        String hex = Integer.toHexString(character);
                        quoted.append("0".repeat(4 - hex.length())).append(hex);
                    } else {
                        quoted.append(character);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }

    private static boolean unsafeCharacter(char character) {
        return switch (Character.getType(character)) {
            case Character.CONTROL, Character.FORMAT, Character.LINE_SEPARATOR,
                Character.PARAGRAPH_SEPARATOR, Character.SURROGATE -> true;
            default -> false;
        };
    }
}
