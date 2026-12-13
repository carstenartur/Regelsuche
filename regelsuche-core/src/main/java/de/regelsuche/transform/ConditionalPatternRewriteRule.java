package de.regelsuche.transform;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.knowledge.RuleDescriptor;
import de.regelsuche.retention.RetainedGraph;
import de.regelsuche.retention.RetainedOperation;
import de.regelsuche.scalar.ExactRational;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A pattern rewrite with operational, typed side conditions.
 *
 * <p>Every application checks the same complete match and condition preparation.
 * Conditions resolved to rational numbers by bounded exact normalization are
 * decided locally; undecided conditions remain attached to the application. Syntactic
 * denominators in the source, target, and explicit conditions add their
 * required nonzero conditions to the applicability schema.</p>
 *
 * <p>Concrete bindings, instantiated conditions, and results are rejected if they contain
 * a division whose denominator evaluates to exact zero, or a zero base raised
 * to a nonpositive integral power. Integral powers use the canonicalizer's
 * bounded positive-power folding, with an exact reciprocal for negative
 * exponents. This is a bounded numeric check, not a general domain prover:
 * symbolic predicates such as
 * {@code REAL(a / b)} remain intact, without inventing additional symbolic
 * requirements absent from the schema. Canonicalization uses no assumption
 * context, so conditional identities cannot discharge their own guards.</p>
 *
 * <p>This class deliberately composes {@link PatternRewriteRule}: consumers
 * must use the ordinary {@link RewriteRule} contract rather than a native
 * pattern-only path that has no channel for conditions.</p>
 */
public final class ConditionalPatternRewriteRule
        implements RewriteRule.RewriteApplicabilitySchemaProvider, RetainedGraph.View {
    private final PatternRewriteRule patternRule;
    private final List<RequiredAssumptionTemplate> requiredAssumptions;
    private final ExpressionCanonicalizer canonicalizer = new ExpressionCanonicalizer();
    private final ThreadLocal<WeakReference<PreparedApplication>> preparedApplication = new ThreadLocal<>();

    /**
     * Creates a normalization rule declared equivalence preserving under its
     * complete conditions. The caller is responsible for establishing that
     * equivalence; constructing a rule does not check or prove the equation.
     */
    public ConditionalPatternRewriteRule(String id, PatternExpr source, PatternExpr target,
            List<RequiredAssumptionTemplate> requiredAssumptions) {
        this(id, source, target, requiredAssumptions, RewriteKind.NORMALIZE, false, 0, true);
    }

    /**
     * Creates a rule with explicit execution metadata. All target and condition
     * placeholders must be bound by the source pattern in this direction.
     * Literal variables are fixed symbols, not placeholder bindings.
     */
    public ConditionalPatternRewriteRule(String id, PatternExpr source, PatternExpr target,
            List<RequiredAssumptionTemplate> requiredAssumptions, RewriteKind kind,
            boolean mayIncreaseComplexity, int estimatedCostDelta,
            boolean equivalencePreservingByConstruction) {
        patternRule = new PatternRewriteRule(id, source, target,
            Objects.requireNonNull(kind, "kind"), mayIncreaseComplexity,
            estimatedCostDelta, equivalencePreservingByConstruction);
        var declared = List.copyOf(Objects.requireNonNull(requiredAssumptions, "requiredAssumptions"));
        var merged = new LinkedHashSet<>(declared);
        merged.addAll(RewriteApplicabilitySchema.inferNonZeroDenominatorAssumptions(source, target));
        for (var condition : declared) {
            merged.addAll(RewriteApplicabilitySchema.inferNonZeroDenominatorAssumptions(
                condition.expressionPattern(), condition.expressionPattern()));
        }
        this.requiredAssumptions = List.copyOf(merged);

        var bound = new LinkedHashSet<String>();
        collectPlaceholders(source, bound);
        requireBound(target, bound, "target");
        for (var condition : this.requiredAssumptions) {
            requireBound(condition.expressionPattern(), bound, "condition");
        }
    }

    @Override
    public String id() {
        return patternRule.id();
    }

    public PatternExpr source() {
        return patternRule.source();
    }

    public PatternExpr target() {
        return patternRule.target();
    }

    /** Explicit conditions followed by inferred source, target, and guard denominator conditions. */
    public List<RequiredAssumptionTemplate> requiredAssumptions() {
        return requiredAssumptions;
    }

    public RecognitionProfile recognitionProfile() {
        return patternRule.recognitionProfile();
    }

    @Override
    public RewriteKind kind() {
        return patternRule.kind();
    }

    @Override
    public boolean mayIncreaseComplexity() {
        return patternRule.mayIncreaseComplexity();
    }

    @Override
    public int estimatedCostDelta() {
        return patternRule.estimatedCostDelta();
    }

    @Override
    public boolean isEquivalencePreservingByConstruction() {
        return patternRule.isEquivalencePreservingByConstruction();
    }

    @Override
    public RuleDescriptor descriptor() {
        return patternRule.descriptor();
    }

    @Override
    public boolean mayEmitAssumptions() {
        return !requiredAssumptions.isEmpty();
    }

    @Override
    public RewriteApplicabilitySchema applicabilitySchema() {
        return new RewriteApplicabilitySchema("conditional-pattern-source/v1:" + id(),
            this, source(), recognitionProfile(), requiredAssumptions);
    }

    @Override
    public boolean matches(Expr subtree) {
        return prepare(subtree) != null;
    }

    @Override
    public Expr apply(Expr subtree) {
        var prepared = prepare(subtree);
        if (prepared == null) {
            throw new IllegalArgumentException("Rule does not match subtree or a required condition is false");
        }
        return prepared.result();
    }

    @Override
    public List<Assumption> assumptions(Expr subtree) {
        var prepared = prepare(subtree);
        return prepared == null ? List.of() : prepared.assumptions();
    }

    private PreparedApplication prepare(Expr subtree) {
        Objects.requireNonNull(subtree, "subtree");
        var reference = preparedApplication.get();
        var previous = reference == null ? null : reference.get();
        if (previous != null && previous.subtree() == subtree) {
            return previous;
        }
        preparedApplication.remove();

        Map<String, Expr> bindings = new HashMap<>();
        List<Assumption> residual = new ArrayList<>();
        try (var retained = RetainedOperation.retain(this, subtree, bindings, residual)) {
            if (!EquivalenceAwarePatternMatcher.match(source(), subtree, bindings, recognitionProfile())) {
                return null;
            }
            if (hasUndefinedNumericOperation(subtree)) {
                return null;
            }
            for (var condition : requiredAssumptions) {
                Expr instantiated = condition.expressionPattern().instantiate(bindings);
                try (var guard = RetainedOperation.retain(instantiated)) {
                    if (hasUndefinedNumericOperation(instantiated)) {
                        return null;
                    }
                    Expr normalized = canonicalizer.canonicalize(instantiated);
                    ExactRational number = exactNumber(normalized);
                    if (number != null) {
                        if (!satisfied(condition.kind(), number)) {
                            return null;
                        }
                    } else {
                        residual.add(condition.instantiate(bindings));
                    }
                }
            }
            Expr result = target().instantiate(bindings);
            try (var target = RetainedOperation.retain(result)) {
                if (hasUndefinedNumericOperation(result)) {
                    return null;
                }
                var prepared = new PreparedApplication(subtree, result, List.copyOf(residual));
                preparedApplication.set(new WeakReference<>(prepared));
                return RetainedOperation.produced(prepared);
            }
        }
    }

    private boolean hasUndefinedNumericOperation(Expr expression) {
        if (expression instanceof BinaryExpr operation) {
            if (hasUndefinedNumericOperation(operation.left()) || hasUndefinedNumericOperation(operation.right())) {
                return true;
            }
            if (operation.operator() == BinaryOperator.DIV) {
                ExactRational denominator = exactNumber(canonicalizer.canonicalize(operation.right()));
                return denominator != null && denominator.isZero();
            }
            if (operation.operator() == BinaryOperator.POW) {
                ExactRational exponent = exactNumber(canonicalizer.canonicalize(operation.right()));
                if (exponent != null && exponent.isInteger() && exponent.signum() <= 0) {
                    ExactRational base = exactNumber(canonicalizer.canonicalize(operation.left()));
                    return base != null && base.isZero();
                }
            }
        } else if (expression instanceof FunctionExpr function) {
            for (Expr argument : function.arguments()) {
                if (hasUndefinedNumericOperation(argument)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The canonicalizer renders negative constants as {@code 0 - magnitude}.
     * Decode that representation before asking it to fold a containing numeric
     * operation, such as a fraction with a negative numerator or denominator.
     * All arithmetic folding remains the canonicalizer's bounded responsibility.
     */
    private ExactRational exactNumber(Expr normalized) {
        ExactRational literal = signedLiteral(normalized);
        if (literal != null || !(normalized instanceof BinaryExpr operation)) {
            return literal;
        }
        ExactRational left = exactNumber(operation.left());
        if (left == null) {
            return null;
        }
        ExactRational right = exactNumber(operation.right());
        if (right == null) {
            return null;
        }
        if (operation.operator() == BinaryOperator.POW && right.isInteger() && right.signum() < 0) {
            if (left.isZero()) {
                return null;
            }
            Expr reciprocalBase = new NumberExpr(left.reciprocal());
            try (var reciprocal = RetainedOperation.retain(reciprocalBase)) {
                Expr folded = canonicalizer.canonicalize(new BinaryExpr(reciprocalBase,
                    BinaryOperator.POW, new NumberExpr(right.negate())));
                return signedLiteral(folded);
            }
        }
        Expr folded = canonicalizer.canonicalize(new BinaryExpr(
            new NumberExpr(left), operation.operator(), new NumberExpr(right)));
        return signedLiteral(folded);
    }

    private static ExactRational signedLiteral(Expr expression) {
        if (expression instanceof NumberExpr number) {
            return number.value();
        }
        if (expression instanceof BinaryExpr operation
                && operation.operator() == BinaryOperator.SUB
                && operation.left() instanceof NumberExpr zero && zero.value().isZero()
                && operation.right() instanceof NumberExpr magnitude) {
            return magnitude.value().negate();
        }
        return null;
    }

    private static boolean satisfied(Assumption.Kind kind, ExactRational value) {
        return switch (kind) {
            case NON_ZERO, INVERTIBLE -> !value.isZero();
            case POSITIVE -> value.signum() > 0;
            case NON_NEGATIVE -> value.signum() >= 0;
            case INTEGER -> value.isInteger();
            case NATURAL -> value.isInteger() && value.signum() >= 0;
            case REAL, RATIONAL -> true;
            default -> throw new IllegalArgumentException("unsupported condition kind: " + kind);
        };
    }

    private static void requireBound(PatternExpr pattern, Set<String> bound, String location) {
        var names = new LinkedHashSet<String>();
        collectPlaceholders(pattern, names);
        names.removeAll(bound);
        if (!names.isEmpty()) {
            throw new IllegalArgumentException("unbound " + location + " placeholders: " + names);
        }
    }

    private static void collectPlaceholders(PatternExpr pattern, Set<String> names) {
        switch (pattern) {
            case PatternExpr.Placeholder placeholder -> names.add(placeholder.name());
            case PatternExpr.Operation operation -> {
                collectPlaceholders(operation.left(), names);
                collectPlaceholders(operation.right(), names);
            }
            case PatternExpr.Function function -> function.arguments().forEach(argument -> collectPlaceholders(argument, names));
            case PatternExpr.LiteralNumber ignored -> { }
            case PatternExpr.LiteralVariable ignored -> { }
        }
    }

    @Override
    public void retainedReferences(RetainedGraph.Visitor visitor) {
        visitor.reference(patternRule);
        visitor.reference(requiredAssumptions);
        visitor.reference(canonicalizer);
        visitor.reference(preparedApplication);
    }

    private record PreparedApplication(Expr subtree, Expr result, List<Assumption> assumptions)
            implements RetainedGraph.View {
        @Override
        public void retainedReferences(RetainedGraph.Visitor visitor) {
            visitor.reference(subtree);
            visitor.reference(result);
            visitor.reference(assumptions);
        }
    }
}
