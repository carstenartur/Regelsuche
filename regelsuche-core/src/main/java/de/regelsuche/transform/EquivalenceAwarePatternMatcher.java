package de.regelsuche.transform;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.retention.RetainedGraph;
import de.regelsuche.retention.RetainedOperation;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Matches expression patterns modulo a deliberately bounded set of
 * equivalences.
 *
 * <p>Associative/commutative matching and algebraic binding inference are
 * explicitly bounded. The detailed API distinguishes a proven non-match from
 * an inconclusive limit outcome. The legacy boolean API remains a compatibility
 * projection and therefore returns {@code false} for inconclusive attempts.</p>
 */
public final class EquivalenceAwarePatternMatcher {
    public static final int DEFAULT_MAX_COMMUTATIVE_OPERANDS = 8;
    public static final int DEFAULT_MAX_BACKTRACKING_BRANCHES = 10_000;

    private EquivalenceAwarePatternMatcher() {
    }

    public static boolean match(
        PatternExpr pattern,
        Expr expression,
        Map<String, Expr> bindings,
        RecognitionProfile profile
    ) {
        return matchDetailed(
            pattern,
            expression,
            bindings,
            profile,
            DEFAULT_MAX_BACKTRACKING_BRANCHES,
            true
        ).matched();
    }

    public static MatchAttempt matchDetailed(
        PatternExpr pattern,
        Expr expression,
        Map<String, Expr> bindings,
        RecognitionProfile profile
    ) {
        return matchDetailed(
            pattern,
            expression,
            bindings,
            profile,
            DEFAULT_MAX_BACKTRACKING_BRANCHES
        );
    }

    public static MatchAttempt matchDetailed(
        PatternExpr pattern,
        Expr expression,
        Map<String, Expr> bindings,
        RecognitionProfile profile,
        int maxBacktrackingBranches
    ) {
        return matchDetailed(pattern,expression,bindings,profile,maxBacktrackingBranches,false);
    }

    private static MatchAttempt matchDetailed(
        PatternExpr pattern,
        Expr expression,
        Map<String, Expr> bindings,
        RecognitionProfile profile,
        int maxBacktrackingBranches,
        boolean publishBindings
    ) {
        if (pattern == null || expression == null || bindings == null
                || profile == null) {
            throw new IllegalArgumentException(
                "pattern, expression, bindings and profile are required");
        }
        if (maxBacktrackingBranches < 1) {
            throw new IllegalArgumentException(
                "maxBacktrackingBranches must be positive");
        }
        Map<String, Expr> original = Map.copyOf(bindings);
        // Most rule/occurrence pairs have incompatible roots. Avoid allocating
        // a backtracking search for those definite failures. Algebraic inference
        // may cross root shapes; observed calls retain their existing accounting.
        if (!RetainedOperation.isObserved() && !profile.inferAlgebraicBindings()
                && incompatibleRoot(pattern, expression)) {
            return new MatchAttempt(AttemptStatus.NOT_MATCHED, original, 0, "");
        }
        Map<String, Expr> working = new HashMap<>(bindings);
        MatchBudget budget = new MatchBudget(
            maxBacktrackingBranches, profile.inferAlgebraicBindings());
        Object[] result = new Object[1];
        var search = new MatchSearch(pattern,expression,working,profile,budget);
        long setupWork = 7L + bindings.size() + (original == bindings ? 0 : bindings.size())
            + (profile.inferAlgebraicBindings() ? 1 : 0);
        boolean branchesSettled = false;
        try {
            var owned = RetainedOperation.retainCompleted(setupWork,
                pattern,expression,bindings,profile,original,working,budget,result,search);
            Throwable ownedFailure = null;
            try {
                AttemptStatus status;
                String detail = "";
                Map<String,Expr> selected = original;
                try {
                    var matched = search.match();
                    status = matched != null ? AttemptStatus.MATCHED : AttemptStatus.NOT_MATCHED;
                    if (matched != null) selected = matched;
                } catch (BoundedExactMonomial.LimitExceeded limit) {
                    status = AttemptStatus.INCONCLUSIVE; detail = limit.code;
                } catch (MatchLimitExceeded limit) {
                    status = AttemptStatus.INCONCLUSIVE; detail = limit.code;
                }
                var outcome = new MatchAttempt(status,selected,budget.usedBranches(),detail);
                result[0] = outcome;
                RetainedOperation.work(2L + (outcome.bindings() == selected ? 0 : selected.size()));
                if (publishBindings) {
                    // A boolean caller cannot receive the delegated branch counter.
                    // Mark this debit before calling a sink that can itself throw.
                    branchesSettled = true;
                    RetainedOperation.work(budget.usedBranches());
                    if (outcome.matched()) {
                        int previousSize = bindings.size();
                        bindings.clear();
                        bindings.putAll(outcome.bindings());
                        RetainedOperation.work(previousSize + outcome.bindings().size() + 1L);
                    }
                }
                RetainedOperation.checkpoint();
                return outcome;
            } catch (RuntimeException | Error failure) {
                ownedFailure = failure;
                observeFailure(failure);
                throw failure;
            } finally {
                closeFrame(owned, ownedFailure);
            }
        } catch (RuntimeException | Error failure) {
            // A returned outcome delegates these branches to its caller. This
            // includes failed frame closure: a staged result has not escaped yet.
            try { if (!branchesSettled) RetainedOperation.work(budget.usedBranches()); }
            catch (RuntimeException | Error accounting) {
                if (accounting != failure) failure.addSuppressed(accounting);
            }
            throw failure;
        }
    }

    private static boolean incompatibleRoot(PatternExpr pattern, Expr expression) {
        return switch (pattern) {
            case PatternExpr.Placeholder ignored -> false;
            case PatternExpr.LiteralNumber number -> !(expression instanceof NumberExpr literal)
                || !literal.value().equals(number.value());
            case PatternExpr.LiteralVariable variable -> !(expression instanceof VariableExpr literal)
                || !literal.name().equals(variable.name());
            case PatternExpr.Function function -> !(expression instanceof FunctionExpr concrete)
                || !concrete.name().equals(function.name())
                || concrete.arguments().size() != function.arguments().size();
            case PatternExpr.Operation operation -> !(expression instanceof BinaryExpr binary)
                || binary.operator() != operation.operator();
        };
    }

    /** A sink may repeat its primary error while settling a frame's already completed release. */
    private static void closeFrame(RetainedOperation.Frame frame, Throwable primary) {
        if (frame == null) return;
        try { frame.close(); }
        catch (RuntimeException | Error cleanup) {
            if (primary == null) throw cleanup;
            if (cleanup != primary) primary.addSuppressed(cleanup);
        }
    }

    private static void observeFailure(Throwable failure) {
        try { RetainedOperation.checkpoint(); }
        catch (RuntimeException | Error observation) {
            if (observation != failure) failure.addSuppressed(observation);
        }
    }

    private sealed interface MatchTask extends RetainedGraph.View permits PairTask, PermutationTask {}

    private record PairTask(PatternExpr pattern, Expr expression, MatchTask next) implements MatchTask {
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) {
            visitor.reference(pattern); visitor.reference(expression); visitor.reference(next);
        }
    }

    private record PermutationTask(List<PatternExpr> patterns, List<Expr> expressions,
            int patternIndex, int expressionIndex, MatchTask next) implements MatchTask {
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) {
            visitor.reference(patterns); visitor.reference(expressions); visitor.reference(next);
        }
    }

    private record Alternative(MatchTask pending, Map<String, Expr> bindings) implements RetainedGraph.View {
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) {
            visitor.reference(pending); visitor.reference(bindings);
        }
    }

    /**
     * Owns one bounded search. A later constraint can reopen an earlier choice;
     * node matching only schedules work or rejects the current alternative.
     * Bindings are published only after the whole continuation succeeds.
     */
    private static final class MatchSearch implements RetainedGraph.View {
        private final RecognitionProfile profile;
        private final MatchBudget budget;
        private final ArrayDeque<Alternative> alternatives = new ArrayDeque<>();
        private MatchTask pending;
        private MatchTask currentTask;
        private Map<String, Expr> current;
        private Map<String, Expr> inferred;
        private List<PatternExpr> patternOperands;
        private List<Expr> expressionOperands;
        private boolean ownershipGrew;

        @Override public void retainedReferences(RetainedGraph.Visitor visitor) {
            visitor.reference(profile); visitor.reference(budget); visitor.reference(alternatives);
            visitor.reference(pending); visitor.reference(currentTask); visitor.reference(current);
            visitor.reference(inferred); visitor.reference(patternOperands); visitor.reference(expressionOperands);
        }

        private MatchSearch(PatternExpr pattern, Expr expression, Map<String,Expr> bindings,
                RecognitionProfile profile, MatchBudget budget) {
            this.profile = profile;
            this.budget = budget;
            pending = new PairTask(pattern,expression,null);
            current = bindings;
        }

        private Map<String,Expr> match() {
            while (true) {
                if (matchContinuation()) return current;
                if (alternatives.isEmpty()) return null;
                var alternative = alternatives.pop();
                pending = alternative.pending();
                current = alternative.bindings();
                RetainedOperation.work(3);
            }
        }

        private boolean matchContinuation() {
            while (pending != null) {
                currentTask = pending;
                ownershipGrew = false;
                RetainedOperation.work(2);
                boolean matched = currentTask instanceof PermutationTask permutation
                    ? matchPermutation(permutation)
                    : matchPair((PairTask) currentTask);
                // Consuming an already observed task cannot increase this graph.
                // Every newly owned continuation, list or binding is observed.
                if (ownershipGrew) RetainedOperation.checkpoint();
                currentTask = null;
                RetainedOperation.work(1);
                if (!matched) {
                    return false;
                }
            }
            return true;
        }

        private boolean matchPermutation(PermutationTask permutation) {
            if (permutation.patternIndex() == permutation.patterns().size()) {
                if (!permutation.expressions().isEmpty()) {
                    return false;
                }
                pending = permutation.next();
                RetainedOperation.work(1);
                return true;
            }
            PatternExpr operand = permutation.patterns().get(permutation.patternIndex());
            int index = permutation.expressionIndex();
            while (index < permutation.expressions().size()
                    && !couldStructurallyMatch(operand, permutation.expressions().get(index), profile, budget)) {
                index++;
                RetainedOperation.work(1);
            }
            if (index == permutation.expressions().size()) {
                return false;
            }
            // Save only the next choice, before charging the current branch.
            if (index + 1 < permutation.expressions().size()) {
                alternatives.push(new Alternative(new PermutationTask(
                    permutation.patterns(), permutation.expressions(), permutation.patternIndex(),
                    index + 1, permutation.next()), new HashMap<>(current)));
                ownershipGrew = true;
                RetainedOperation.work(5L + current.size());
            }
            budget.consumeBranch();
            Expr candidate = permutation.expressions().get(index);
            var remaining = new ArrayList<>(permutation.expressions());
            remaining.remove(index);
            pending = new PairTask(operand, candidate, new PermutationTask(
                permutation.patterns(), remaining, permutation.patternIndex() + 1, 0, permutation.next()));
            ownershipGrew = true;
            RetainedOperation.work(5L + permutation.expressions().size()
                + permutation.expressions().size() - index);
            return true;
        }

        private boolean matchPair(PairTask pair) {
            PatternExpr node = pair.pattern();
            Expr candidate = pair.expression();
            pending = pair.next();
            RetainedOperation.work(1);
            if (node instanceof PatternExpr.Placeholder placeholder) {
                return matchPlaceholder(placeholder, candidate);
            }
            if (node instanceof PatternExpr.LiteralNumber number) {
                return matchNumber(number, candidate);
            }
            if (node instanceof PatternExpr.LiteralVariable variable) {
                return candidate instanceof VariableExpr literal && literal.name().equals(variable.name());
            }
            if (node instanceof PatternExpr.Function function) {
                return matchFunction(function, candidate);
            }
            return matchOperation((PatternExpr.Operation) node, candidate);
        }

        private boolean matchPlaceholder(PatternExpr.Placeholder placeholder, Expr candidate) {
            Expr bound = current.get(placeholder.name());
            RetainedOperation.work(1);
            if (bound == null) {
                current.put(placeholder.name(), candidate);
                ownershipGrew = true;
                RetainedOperation.work(2);
                return true;
            }
            return equivalent(bound, candidate, profile, budget);
        }

        private boolean matchNumber(PatternExpr.LiteralNumber number, Expr candidate) {
            if (candidate instanceof NumberExpr literal) return literal.value().equals(number.value());
            if (!profile.inferAlgebraicBindings()) return false;
            var monomial = BoundedExactMonomial.from(candidate, budget.algebraic);
            var value = RetainedOperation.retain(monomial);
            Throwable valueFailure = null;
            try {
                return monomial.isPresent() && monomial.get().isConstant(number.value());
            } catch (RuntimeException | Error failure) {
                valueFailure = failure;
                throw failure;
            } finally {
                closeFrame(value, valueFailure);
            }
        }

        private boolean matchFunction(PatternExpr.Function function, Expr candidate) {
            if (!(candidate instanceof FunctionExpr concrete)
                    || !concrete.name().equals(function.name())
                    || concrete.arguments().size() != function.arguments().size()) {
                return false;
            }
            prependPairs(function.arguments(), concrete.arguments());
            return true;
        }

        private boolean matchOperation(PatternExpr.Operation operation, Expr candidate) {
            if (profile.inferAlgebraicBindings() && matchAlgebraically(operation, candidate)) {
                return true;
            }
            if (!(candidate instanceof BinaryExpr binary) || binary.operator() != operation.operator()) {
                return false;
            }
            if (!profile.isAssociative(operation.operator())) {
                pending = new PairTask(operation.left(), binary.left(),
                    new PairTask(operation.right(), binary.right(), pending));
                ownershipGrew = true;
                RetainedOperation.work(4);
                return true;
            }
            return matchAssociative(operation, binary);
        }

        private boolean matchAlgebraically(PatternExpr.Operation operation, Expr candidate) {
            if (allPlaceholdersBound(operation, current)
                    && equivalent(operation.instantiate(current), candidate, profile, budget)) {
                return true;
            }
            inferred = new HashMap<>(current);
            ownershipGrew = true;
            RetainedOperation.work(current.size() + 2L);
            if (!tryInferPowerBinding(operation, candidate, inferred, profile, budget)) {
                return false;
            }
            current = inferred;
            RetainedOperation.work(1);
            return true;
        }

        private boolean matchAssociative(PatternExpr.Operation operation, BinaryExpr binary) {
            patternOperands = new ArrayList<>();
            expressionOperands = new ArrayList<>();
            ownershipGrew = true;
            RetainedOperation.work(3);
            flattenPattern(operation, operation.operator(), patternOperands);
            flattenExpression(binary, operation.operator(), expressionOperands);
            if (patternOperands.size() != expressionOperands.size()) {
                return false;
            }
            if (profile.isCommutative(operation.operator())) {
                if (patternOperands.size() > DEFAULT_MAX_COMMUTATIVE_OPERANDS) {
                    throw new MatchLimitExceeded("COMMUTATIVE_OPERAND_LIMIT");
                }
                patternOperands.sort((left,right) -> {
                    RetainedOperation.work(1);
                    return Integer.compare(bindingPriority(right),bindingPriority(left));
                });
                pending = new PermutationTask(patternOperands, expressionOperands, 0, 0, pending);
                RetainedOperation.work(2);
            } else {
                prependPairs(patternOperands, expressionOperands);
            }
            return true;
        }

        /** Reverse insertion preserves left-to-right matching without sibling recursion. */
        private void prependPairs(List<PatternExpr> patterns, List<Expr> expressions) {
            for (int index = patterns.size() - 1; index >= 0; index--) {
                pending = new PairTask(patterns.get(index), expressions.get(index), pending);
                ownershipGrew = true;
                RetainedOperation.work(3);
            }
        }
    }

    private static boolean tryInferPowerBinding(
        PatternExpr.Operation operation,
        Expr expression,
        Map<String, Expr> bindings,
        RecognitionProfile profile,
        MatchBudget budget
    ) {
        if (operation.operator() != BinaryOperator.POW
                || !(operation.left()
                    instanceof PatternExpr.Placeholder placeholder)
                || !(operation.right()
                    instanceof PatternExpr.LiteralNumber exponentLiteral)) {
            return false;
        }
        int exponent = BoundedExactMonomial.positiveInteger(exponentLiteral.value());
        if (exponent < 1) {
            return false;
        }
        Expr existing = bindings.get(placeholder.name());
        if (existing != null) {
            return equivalent(
                operation.instantiate(bindings),
                expression,
                profile,
                budget
            );
        }
        var monomial = BoundedExactMonomial.from(expression, budget.algebraic);
        var value = RetainedOperation.retain(monomial);
        Throwable valueFailure = null;
        try {
            if (monomial.isEmpty()) {
                return false;
            }
            var root = monomial.get().exactRoot(exponent, budget.algebraic);
            var rooted = RetainedOperation.retain(root);
            Throwable rootedFailure = null;
            try {
                if (root.isEmpty()) {
                    return false;
                }
                bindings.put(placeholder.name(), root.get().toExpr());
                return equivalent(
                    operation.instantiate(bindings),
                    expression,
                    profile,
                    budget
                );
            } catch (RuntimeException | Error failure) {
                rootedFailure = failure;
                throw failure;
            } finally {
                closeFrame(rooted, rootedFailure);
            }
        } catch (RuntimeException | Error failure) {
            valueFailure = failure;
            throw failure;
        } finally {
            closeFrame(value, valueFailure);
        }
    }

    private static int bindingPriority(PatternExpr pattern) {
        if (pattern instanceof PatternExpr.Operation operation
                && operation.operator() == BinaryOperator.POW
                && operation.left() instanceof PatternExpr.Placeholder
                && operation.right()
                    instanceof PatternExpr.LiteralNumber) {
            return 30;
        }
        if (pattern instanceof PatternExpr.LiteralNumber
                || pattern instanceof PatternExpr.LiteralVariable) {
            return 20;
        }
        if (pattern instanceof PatternExpr.Placeholder) {
            return 5;
        }
        return 10;
    }

    private static boolean allPlaceholdersBound(
        PatternExpr pattern,
        Map<String, Expr> bindings
    ) {
        if (pattern instanceof PatternExpr.Placeholder placeholder) {
            return bindings.containsKey(placeholder.name());
        }
        if (pattern instanceof PatternExpr.Operation operation) {
            return allPlaceholdersBound(operation.left(), bindings)
                && allPlaceholdersBound(operation.right(), bindings);
        }
        if (pattern instanceof PatternExpr.Function function) {
            return function.arguments().stream().allMatch(
                argument -> allPlaceholdersBound(argument, bindings));
        }
        return true;
    }

    private static boolean equivalent(
        Expr left,
        Expr right,
        RecognitionProfile profile,
        MatchBudget budget
    ) {
        if (left.equals(right)) {
            return true;
        }
        if (!profile.inferAlgebraicBindings()) {
            return false;
        }
        var inputs = RetainedOperation.retain(left, right);
        Throwable inputsFailure = null;
        try {
            var leftMonomial = BoundedExactMonomial.from(left, budget.algebraic);
            var leftOwned = RetainedOperation.retain(leftMonomial);
            Throwable leftOwnedFailure = null;
            try {
                var rightMonomial = BoundedExactMonomial.from(right, budget.algebraic);
                var rightOwned = RetainedOperation.retain(rightMonomial);
                Throwable rightOwnedFailure = null;
                try {
                    return leftMonomial.isPresent()
                        && rightMonomial.isPresent()
                        && leftMonomial.get().equivalentTo(rightMonomial.get());
                } catch (RuntimeException | Error failure) {
                    rightOwnedFailure = failure;
                    throw failure;
                } finally {
                    closeFrame(rightOwned, rightOwnedFailure);
                }
            } catch (RuntimeException | Error failure) {
                leftOwnedFailure = failure;
                throw failure;
            } finally {
                closeFrame(leftOwned, leftOwnedFailure);
            }
        } catch (RuntimeException | Error failure) {
            inputsFailure = failure;
            throw failure;
        } finally {
            closeFrame(inputs, inputsFailure);
        }
    }

    private static boolean couldStructurallyMatch(
        PatternExpr pattern,
        Expr expression,
        RecognitionProfile profile,
        MatchBudget budget
    ) {
        if (pattern instanceof PatternExpr.Placeholder) {
            return true;
        }
        if (pattern instanceof PatternExpr.LiteralNumber) {
            return expression instanceof NumberExpr
                || profile.inferAlgebraicBindings()
                    && BoundedExactMonomial.from(expression, budget.algebraic).isPresent();
        }
        if (pattern instanceof PatternExpr.LiteralVariable) {
            return expression instanceof VariableExpr;
        }
        if (pattern instanceof PatternExpr.Function function) {
            return expression instanceof FunctionExpr candidate
                && function.name().equals(candidate.name())
                && function.arguments().size()
                    == candidate.arguments().size();
        }
        PatternExpr.Operation operation = (PatternExpr.Operation) pattern;
        if (profile.inferAlgebraicBindings()
                && operation.operator() == BinaryOperator.POW) {
            return BoundedExactMonomial.from(expression, budget.algebraic).isPresent()
                || expression instanceof BinaryExpr binary
                    && binary.operator() == BinaryOperator.POW;
        }
        return expression instanceof BinaryExpr binary
            && binary.operator() == operation.operator();
    }

    private static void flattenPattern(
        PatternExpr pattern,
        BinaryOperator operator,
        List<PatternExpr> result
    ) {
        RetainedOperation.work(1);
        if (pattern instanceof PatternExpr.Operation operation
                && operation.operator() == operator) {
            flattenPattern(operation.left(), operator, result);
            flattenPattern(operation.right(), operator, result);
        } else {
            result.add(pattern);
            RetainedOperation.work(1);
        }
    }

    private static void flattenExpression(
        Expr expression,
        BinaryOperator operator,
        List<Expr> result
    ) {
        RetainedOperation.work(1);
        if (expression instanceof BinaryExpr binaryExpr
                && binaryExpr.operator() == operator) {
            flattenExpression(binaryExpr.left(), operator, result);
            flattenExpression(binaryExpr.right(), operator, result);
        } else {
            result.add(expression);
            RetainedOperation.work(1);
        }
    }

    public enum AttemptStatus implements RetainedGraph.View {
        MATCHED,
        NOT_MATCHED,
        INCONCLUSIVE;
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) { }
    }

    public record MatchAttempt(
        AttemptStatus status,
        Map<String, Expr> bindings,
        int visitedBranches,
        String limitCode
    ) implements RetainedGraph.View {
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) {
            visitor.reference(status); visitor.reference(bindings); visitor.reference(limitCode);
        }
        public MatchAttempt {
            if (status == null || bindings == null || limitCode == null) {
                throw new IllegalArgumentException(
                    "status, bindings and limitCode are required");
            }
            bindings = Map.copyOf(bindings);
            if (visitedBranches < 0) {
                throw new IllegalArgumentException(
                    "visitedBranches must not be negative");
            }
            if (status == AttemptStatus.INCONCLUSIVE
                    && limitCode.isBlank()) {
                throw new IllegalArgumentException(
                    "inconclusive attempts require a limitCode");
            }
            if (status != AttemptStatus.INCONCLUSIVE
                    && !limitCode.isEmpty()) {
                throw new IllegalArgumentException(
                    "conclusive attempts must not carry a limitCode");
            }
        }

        public boolean matched() {
            return status == AttemptStatus.MATCHED;
        }

        public boolean inconclusive() {
            return status == AttemptStatus.INCONCLUSIVE;
        }
    }

    private static final class MatchBudget implements RetainedGraph.View {
        private final BoundedExactMonomial.Budget algebraic;
        private final int initialBranches;
        private int remainingBranches;
        @Override public void retainedReferences(RetainedGraph.Visitor visitor) { visitor.reference(algebraic); }

        private MatchBudget(int remainingBranches, boolean inferAlgebraicBindings) {
            this.algebraic = inferAlgebraicBindings ? new BoundedExactMonomial.Budget() : null;
            this.initialBranches = remainingBranches;
            this.remainingBranches = remainingBranches;
        }

        private void consumeBranch() {
            if (remainingBranches <= 0) {
                throw new MatchLimitExceeded(
                    "COMMUTATIVE_BACKTRACKING_LIMIT");
            }
            remainingBranches--;
        }

        private int usedBranches() {
            return initialBranches - remainingBranches;
        }
    }

    private static final class MatchLimitExceeded
        extends RuntimeException {
        private final String code;

        private MatchLimitExceeded(String code) {
            super(code, null, false, false);
            this.code = code;
        }
    }

}
