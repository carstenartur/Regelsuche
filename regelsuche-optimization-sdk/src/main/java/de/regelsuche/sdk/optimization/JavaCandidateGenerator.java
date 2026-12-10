package de.regelsuche.sdk.optimization;

import de.regelsuche.ast.*;
import de.regelsuche.search.program.*;
import java.math.BigInteger;
import java.util.*;

/** Bounded proposals only. SemanticChecker is the authority, not rule labels or this generator. */
final class JavaCandidateGenerator {
    // Signed-additive proposals now come exclusively from the shared core rule inventory.
    static final String REVISION = "java-core-algebra-proposals/v16-explicit-binary-fields";
    private final OptimizationRequest request;
    private final VerificationWork work;
    private final JavaNumericBackend backend;
    private final JavaAlgebraCandidates algebra;
    private boolean skippedConstantFold;
    boolean skippedConstantFold() { return skippedConstantFold; }
    JavaCandidateGenerator(OptimizationRequest request, VerificationWork work) {
        this(request, work, request.budget().maximumWork());
    }
    /** Replay keeps the recorded generation configuration, not a fresh work allowance. */
    JavaCandidateGenerator(OptimizationRequest request, VerificationWork work, long generationBudget) {
        if (generationBudget < 1) throw new IllegalArgumentException("POSITIVE_GENERATION_BUDGET_REQUIRED");
        this.request = request; this.work = work; backend = new JavaNumericBackend(request.plan().inputs());
        algebra = new JavaAlgebraCandidates(request, work, generationBudget);
    }
    JointPlanSearch.Generation generate(JointComputationPlan source, int maximum) {
        if (maximum < 1) throw new IllegalArgumentException("POSITIVE_CANDIDATE_LIMIT_REQUIRED");
        long start = work.used(); work.charge(1);
        var outputs = source.outputExpressions();
        var proposals = new ArrayList<JointPlanSearch.Proposal>();
        var seen = new HashSet<List<Expr>>();
        var simplifications = new IdentityHashMap<Expr, Expr>();
        var simplified = outputs.stream().map(expression -> simplify(expression, 0, simplifications)).toList();
        addProposal(source, outputs, simplified, "typed-local-algebra", proposals, seen);
        for (var changed : new BilinearCandidates(work).generate(outputs, maximum - proposals.size()))
            addProposal(source, outputs, changed, "joint-bilinear-three-products", proposals, seen);

        // Keep the fast combined candidate, but never make its admissibility a
        // prerequisite for independent changes. Only the checker admits a move.
        var nodes = new ArrayList<Expr>();
        Set<Expr> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean explicitField = false;
        for (Expr output : outputs) explicitField |= collect(output, nodes, visited, 0);
        boolean complete = true;
        for (Expr node : nodes) {
            Expr local = simplifyHere(node);
            if (node.equals(local)) local = ModularInverseCandidates.replacement(node,nodes,work);
            if (node.equals(local)) continue;
            Expr replacement = local;
            var memo = new IdentityHashMap<Expr, Expr>();
            var changed = outputs.stream().map(output -> replace(output, node, replacement, memo, 0)).toList();
            if (seen.contains(changed)) continue;
            if (proposals.size() == maximum) { complete = false; break; }
            addProposal(source, outputs, changed, "typed-local-algebra-at-subexpression", proposals, seen);
        }
        if (explicitField && proposals.size() < maximum) {
            var fields = new BinaryFieldCandidates(request, work).generate(outputs, nodes, maximum - proposals.size());
            complete &= fields.complete();
            for (var rewrite : fields.rewrites())
                addProposal(source, outputs, rewrite.outputs(), rewrite.rule(), proposals, seen);
        }
        if (proposals.size() < maximum) {
            try {
                var modular = new ModularBridge(request.assumptions()).generate(outputs, maximum - proposals.size(), work);
                complete &= modular.complete();
                for (var rewrite : modular.rewrites())
                    addProposal(source, outputs, rewrite.outputs(), rewrite.rule(), proposals, seen);
            } catch (IllegalArgumentException outsideModularFragment) { /* Java arithmetic proposals remain available. */ }
        } else complete = false;
        // Broad algebra can expose many cost-neutral intermediate forms. Give
        // it a bounded share after the existing domain proposals, rather than
        // letting its permutations crowd out those independently checked moves.
        if (proposals.size() < maximum) {
            var general = algebra.generate(source, Math.min(8, maximum - proposals.size()));
            complete &= general.complete();
            for (var proposal : general.proposals()) {
                var changed = source.withExpression(proposal.expression()).outputExpressions();
                addProposal(source, outputs, changed, proposal.rule(), proposals, seen);
            }
        }
        return new JointPlanSearch.Generation(proposals, Math.max(1, work.used() - start), complete);
    }
    private void addProposal(JointComputationPlan source, List<Expr> original, List<Expr> changed, String rule,
                             List<JointPlanSearch.Proposal> proposals, Set<List<Expr>> seen) {
        work.charge(1);
        if (!changed.equals(original) && seen.add(changed))
            proposals.add(new JointPlanSearch.Proposal(rule, source.withOutputs(changed).expression()));
    }
    private boolean collect(Expr expression, List<Expr> nodes, Set<Expr> visited, int depth) {
        work.charge(1);
        if (depth > 128) throw new IllegalArgumentException("GENERATION_STRUCTURAL_BOUND");
        if (!visited.add(expression) || JavaExpressions.isLiteral(expression) || expression instanceof VariableExpr) return false;
        boolean explicitField = BinaryFieldExpressions.isField(expression);
        for (Expr child : JavaExpressions.operands(expression)) explicitField |= collect(child, nodes, visited, depth + 1);
        nodes.add(expression);
        return explicitField;
    }
    private Expr replace(Expr expression, Expr original, Expr replacement, Map<Expr, Expr> memo, int depth) {
        work.charge(1);
        if (depth > 128) throw new IllegalArgumentException("GENERATION_STRUCTURAL_BOUND");
        Expr cached = memo.get(expression);
        if (cached != null) return cached;
        Expr result;
        if (expression.equals(original)) result = replacement;
        else if (JavaExpressions.isLiteral(expression) || expression instanceof VariableExpr) result = expression;
        else result = new FunctionExpr(((FunctionExpr) expression).name(), JavaExpressions.operands(expression).stream()
                .map(child -> replace(child, original, replacement, memo, depth + 1)).toList());
        memo.put(expression, result);
        return result;
    }
    private Expr simplify(Expr expression, int depth, Map<Expr, Expr> memo) {
        work.charge(1);
        if (depth > 128) throw new IllegalArgumentException("GENERATION_STRUCTURAL_BOUND");
        if (JavaExpressions.isLiteral(expression) || expression instanceof VariableExpr) return expression;
        Expr cached = memo.get(expression); if (cached != null) return cached;
        var arguments = JavaExpressions.operands(expression).stream().map(child -> simplify(child, depth + 1, memo)).toList();
        // Low-word rewrites are independently proposed below. Combining them with
        // an outer Boolean rewrite can hide the projection needed by its proof.
        Expr result = simplifyHere(new FunctionExpr(((FunctionExpr) expression).name(), arguments), false);
        memo.put(expression, result);
        return result;
    }
    private Expr simplifyHere(Expr result) {
        return simplifyHere(result, true);
    }
    private Expr simplifyHere(Expr result, boolean lowWordMasks) {
        work.charge(1);
        if (JavaExpressions.isLiteral(result) || result instanceof VariableExpr) return result;
        var arguments = JavaExpressions.operands(result);
        var optional = JavaExpressions.operationOf(result);
        if (optional.isEmpty()) return result;
        NumericOperation op = optional.get(); NumericKind kind = JavaExpressions.resultKind(result);
        if (op.name().endsWith("EXACT")) return result;
        if (kind.floatingPoint() && request.safetyProfile() == SafetyProfile.PRESERVE_JAVA) return floating(result, op, arguments);
        return simplifyAdditive(result, op, kind, arguments, lowWordMasks);
    }
    private Expr simplifyAdditive(Expr result, NumericOperation op, NumericKind kind, List<Expr> arguments, boolean lowWordMasks) {
        Expr left = arguments.getFirst(); Expr right = arguments.size() > 1 ? arguments.get(1) : null;
        if (op == NumericOperation.NEGATE && operation(left) == NumericOperation.NEGATE) return children(left).getFirst();
        if (op == NumericOperation.ADD) {
            if (number(right, 0)) return left; if (number(left, 0)) return right;
            if (operation(left) == NumericOperation.SUBTRACT && children(left).get(1).equals(right)) return children(left).getFirst();
            if (operation(right) == NumericOperation.SUBTRACT && children(right).get(1).equals(left)) return children(right).getFirst();
            Expr factored = factor(kind, left, right); if (factored != null) return factored;
        }
        if (op == NumericOperation.SUBTRACT) {
            if (number(right, 0)) return left; if (left.equals(right)) return constant(kind, 0);
            if (operation(left) == NumericOperation.ADD) {
                if (children(left).get(1).equals(right)) return children(left).getFirst();
                if (children(left).getFirst().equals(right)) return children(left).get(1);
            }
        }
        return simplifyProductsAndBitwise(result, op, kind, arguments, left, right, lowWordMasks);
    }
    private Expr simplifyProductsAndBitwise(Expr result, NumericOperation op, NumericKind kind,
                                           List<Expr> arguments, Expr left, Expr right, boolean lowWordMasks) {
        Expr product = simplifyProductOrQuotient(op, kind, left, right);
        if (product != null) return product;
        Expr remainder = simplifyNonnegativeRemainder(op, kind, left, right);
        if (remainder != null) return remainder;
        if ((op == NumericOperation.XOR || op == NumericOperation.OR) && number(right, 0)) return left;
        if (op == NumericOperation.XOR && left.equals(right)) return constant(kind, 0);
        if ((op == NumericOperation.OR || op == NumericOperation.AND) && left.equals(right)) return left;
        boolean bitwiseProposal = op == NumericOperation.OR || op == NumericOperation.XOR || op == NumericOperation.AND && lowWordMasks;
        if (op == NumericOperation.ADD) {
            work.charge(2);
            var leftOperation = operation(left); var rightOperation = operation(right);
            bitwiseProposal = leftOperation == NumericOperation.SHIFT_LEFT && rightOperation == NumericOperation.AND
                    || rightOperation == NumericOperation.SHIFT_LEFT && leftOperation == NumericOperation.AND;
        }
        if (bitwiseProposal) {
            work.charge(8);
            Expr bitwise = JavaBitwiseCandidates.simplify(result, op, kind, arguments, work);
            if (!bitwise.equals(result)) return bitwise;
        }
        return foldConstant(result, op, kind, arguments);
    }
    private Expr simplifyNonnegativeRemainder(NumericOperation op, NumericKind kind, Expr left, Expr right) {
        if (op == NumericOperation.REMAINDER && (kind == NumericKind.INT || kind == NumericKind.LONG)
                && JavaExpressions.isLiteral(right) && new EstablishedNumericFacts(request,work).nonnegative(left)) {
            BigInteger divisor = SemanticChecker.integer(JavaExpressions.literalValue(right));
            if (divisor.signum() > 0 && divisor.bitCount() == 1)
                return JavaExpressions.operation(kind, NumericOperation.AND, left,
                    kind == NumericKind.INT ? JavaExpressions.literal(divisor.intValue()-1) : JavaExpressions.literal(divisor.longValue()-1));
        }
        return null;
    }
    /** Null means that neither a product identity nor a quotient cancellation applies. */
    private static Expr simplifyProductOrQuotient(NumericOperation op, NumericKind kind, Expr left, Expr right) {
        if (op == NumericOperation.MULTIPLY) {
            if (number(right, 1)) return left; if (number(left, 1)) return right;
            if (number(right, 0) || number(left, 0)) return constant(kind, 0);
        }
        if (op == NumericOperation.DIVIDE) {
            if (number(right, 1)) return left;
            if (operation(left) == NumericOperation.MULTIPLY && JavaExpressions.isLiteral(right) && !number(right, 0)) {
                if (children(left).get(1).equals(right)) return children(left).getFirst();
                if (children(left).getFirst().equals(right)) return children(left).get(1);
            }
        }
        return null;
    }
    private Expr foldConstant(Expr result, NumericOperation op, NumericKind kind, List<Expr> arguments) {
        if (arguments.stream().allMatch(JavaExpressions::isLiteral)) {
            if (!boundedConstantFold(kind, op, arguments)) { skippedConstantFold = true; return result; }
            work.charge(Math.max(1, arguments.size()));
            try {
                var operation = backend.operation(result);
                if (BinaryFieldExpressions.accepts(op)) work.charge(operation.work());
                return literalValue(kind, backend.apply(operation, arguments.stream().map(JavaExpressions::literalValue).toList()));
            }
            catch (ArithmeticException | IllegalArgumentException unsupported) { return result; }
        }
        return result;
    }
    private static boolean boundedConstantFold(NumericKind kind, NumericOperation operation, List<Expr> arguments) {
        if (kind != NumericKind.BIG_INTEGER) return true;
        if (EnumSet.of(NumericOperation.POW, NumericOperation.MOD_POW, NumericOperation.MOD_MULTIPLY, NumericOperation.MOD_INVERSE,
                NumericOperation.SHIFT_LEFT, NumericOperation.SHIFT_RIGHT).contains(operation)) return false;
        return arguments.stream().map(JavaExpressions::literalValue)
            .allMatch(value -> value instanceof BigInteger integer && integer.abs().bitLength() <= 256);
    }
    private static Expr floating(Expr result, NumericOperation op, List<Expr> args) {
        Expr left = args.getFirst();
        if (op == NumericOperation.NEGATE && operation(left) == NumericOperation.NEGATE) return children(left).getFirst();
        if (op == NumericOperation.MULTIPLY || op == NumericOperation.DIVIDE) {
            if (StrictFloatingProof.isNumber(args.get(1), 1.0, false)) return left;
            if (op == NumericOperation.MULTIPLY && StrictFloatingProof.isNumber(left, 1.0, false)) return args.get(1);
        }
        if (op == NumericOperation.SUBTRACT && StrictFloatingProof.isNumber(args.get(1), 0.0, false)) return left;
        if (op == NumericOperation.ADD) {
            if (StrictFloatingProof.isNumber(args.get(1), 0.0, true)) return left;
            if (StrictFloatingProof.isNumber(left, 0.0, true)) return args.get(1);
        }
        return result;
    }
    private static Expr factor(NumericKind kind, Expr left, Expr right) {
        if (operation(left) != NumericOperation.MULTIPLY || operation(right) != NumericOperation.MULTIPLY) return null;
        var a = children(left); var b = children(right);
        // Match equal positions first, including when a product repeats the factor.
        for (int offset = 0; offset < 2; offset++) {
            for (int leftIndex = 0; leftIndex < 2; leftIndex++) {
                int rightIndex = offset == 0 ? leftIndex : 1 - leftIndex;
                Expr common = a.get(leftIndex);
                if (!common.equals(b.get(rightIndex))) continue;
                Expr sum = JavaExpressions.operation(kind, NumericOperation.ADD,
                        a.get(1 - leftIndex), b.get(1 - rightIndex));
                return leftIndex == 1 && rightIndex == 1
                        ? JavaExpressions.operation(kind, NumericOperation.MULTIPLY, sum, common)
                        : JavaExpressions.operation(kind, NumericOperation.MULTIPLY, common, sum);
            }
        }
        return null;
    }
    private static List<Expr> children(Expr expression) { return JavaExpressions.operands(expression); }
    private static NumericOperation operation(Expr expression) { return JavaExpressions.operationOf(expression).orElse(null); }
    private static boolean number(Expr expression, long value) {
        if (expression == null || !JavaExpressions.isLiteral(expression)) return false;
        Object literal = JavaExpressions.literalValue(expression);
        if (literal instanceof BigInteger b) return b.equals(BigInteger.valueOf(value));
        return literal instanceof Number n && n.doubleValue() == value;
    }
    private static Expr constant(NumericKind kind, long value) { return literalValue(kind, switch(kind) {
        case BIG_INTEGER -> BigInteger.valueOf(value); case FLOAT -> (float)value; case DOUBLE -> (double)value;
        case LONG -> value; default -> (int)value;
    }); }
    private static Expr literalValue(NumericKind kind, Object value) {
        return switch(kind) {
            case BIG_INTEGER -> JavaExpressions.literal((BigInteger)value); case INT -> JavaExpressions.literal(((Number)value).intValue());
            case LONG -> JavaExpressions.literal(((Number)value).longValue()); case FLOAT -> JavaExpressions.literal(((Number)value).floatValue());
            case DOUBLE -> JavaExpressions.literal(((Number)value).doubleValue());
            default -> throw new IllegalArgumentException("PROMOTED_LITERAL_REQUIRED");
        };
    }
}
