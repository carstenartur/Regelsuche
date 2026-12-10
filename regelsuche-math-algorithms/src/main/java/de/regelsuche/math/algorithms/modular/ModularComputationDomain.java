package de.regelsuche.math.algorithms.modular;

import de.regelsuche.ast.*;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.power.FixedPowerCostModel;
import de.regelsuche.math.algorithms.power.FixedPowerOptimizer;
import de.regelsuche.math.algorithms.power.FixedPowerPlan;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Bounded modular arithmetic and affine exponent laws with their independent semantic checker.
 * No search engine, desired target, variable-name convention or special exponent is built in.
 * Proofs use the existing exact Polynomial representation, on the integer affine fragment.
 */
public final class ModularComputationDomain {
    public static final String REVISION = "regelsuche.modular-affine-domain/v6-fixed-power-search";
    private static final int MAX_NODES = 2_048;
    private static final int MAX_DEPTH = 96;
    private static final IterationLimits DEFAULT_LIMITS = new IterationLimits(2_000_000, 16_384, 5_000);
    public record NormalizedInput(String value, String modulus) {
        public NormalizedInput {
            if (value == null || value.isBlank() || modulus == null || modulus.isBlank())
                throw new IllegalArgumentException("normalization names required");
        }
    }
    public record Rewrite(String rule, List<Expr> outputs) {
        public Rewrite { outputs = List.copyOf(outputs); }
    }
    public record Generation(List<Rewrite> rewrites, long work, boolean complete) {
        public Generation { rewrites = List.copyOf(rewrites); }
    }
    public record Verification(boolean accepted, long work) {}
    private record Power(Expr base, Polynomial exponent, Expr modulus) {}
    private record ArithmeticReduction(Expr value, boolean removed) {}
    private sealed interface ResidueAtom permits ExactAtom, AdditiveAtom {}
    private record ExactAtom(Expr value, Expr modulus) implements ResidueAtom {}
    private record AdditiveAtom(BinaryOperator operator, Map<Integer, Polynomial> left,
            Map<Integer, Polynomial> right, Expr modulus) implements ResidueAtom {
        AdditiveAtom { left = Map.copyOf(left); right = Map.copyOf(right); }
    }
    private final Set<String> nonnegative;
    private final Set<String> positive;
    private final Set<NormalizedInput> normalized;

    public ModularComputationDomain(Set<String> nonnegative, Set<String> positive, Set<NormalizedInput> normalized) {
        this.nonnegative = Set.copyOf(nonnegative);
        this.positive = Set.copyOf(positive);
        this.normalized = Set.copyOf(normalized);
    }

    /** Check these assumptions every run, even when every optimized output is an input reference. */
    public void validateInputs(Map<String, ?> inputs) {
        for (String name : nonnegative) if (integer(inputs, name).signum() < 0) throw new IllegalArgumentException("negative exponent input");
        for (String name : positive) if (integer(inputs, name).signum() <= 0) throw new IllegalArgumentException("nonpositive modulus input");
        for (var premise : normalized) {
            var value = integer(inputs, premise.value());
            var modulus = integer(inputs, premise.modulus());
            if (modulus.signum() <= 0 || value.signum() < 0 || value.compareTo(modulus) >= 0)
                throw new IllegalArgumentException("input is not normalized modulo positive modulus");
        }
    }

    /** Exact execution semantics. All local modpow/modmul premises are checked at use as well. */
    public BigInteger evaluate(String operation, List<BigInteger> arguments) {
        int arity = switch (operation) { case "modpow", "modmul" -> 3; case "add", "sub", "mul", "mod" -> 2;
            default -> throw new IllegalArgumentException("unsupported modular operator"); };
        if (arguments.size() != arity || arguments.stream().anyMatch(Objects::isNull)) throw new IllegalArgumentException("operator arity/value differs");
        BigInteger left = arguments.getFirst(), right = arguments.get(1);
        if (arity == 3 && arguments.get(2).signum() <= 0) throw new IllegalArgumentException("positive modulus required");
        return switch (operation) {
            case "add" -> left.add(right);
            case "sub" -> left.subtract(right);
            case "mul" -> left.multiply(right);
            case "mod" -> left.mod(right);
            case "modmul" -> left.multiply(right).mod(arguments.get(2));
            case "modpow" -> {
                if (right.signum() < 0) throw new IllegalArgumentException("nonnegative integer exponent required");
                yield left.modPow(right, arguments.get(2));
            }
            default -> throw new IllegalArgumentException("unsupported modular operator");
        };
    }

    /** Split E using an already available F with a common base/modulus and nonnegative affine E-F.
     * The new exponent is derived from current expressions, never a supplied optimization target.
     */
    public Generation generate(List<Expr> outputs, int maximumCandidates) {
        return generate(outputs, maximumCandidates, DEFAULT_LIMITS, () -> false);
    }

    /** The caller's remaining allowance covers collection, fixed-power synthesis, replay and transport. */
    public Generation generate(List<Expr> outputs, int maximumCandidates, IterationLimits limits,
            BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("positive candidate cap required");
        var candidates = new Candidates(outputs, maximumCandidates, new Work(limits, cancellation));
        var powers = new LinkedHashSet<FunctionExpr>();
        var products = new LinkedHashSet<FunctionExpr>();
        var reductions = new LinkedHashSet<FunctionExpr>();
        boolean complete;
        boolean inputCollected = false;
        try {
            for (Expr output : outputs) collect(output, powers, products, reductions, candidates.work, 0);
            inputCollected = true;
            complete = addReductions(reductions, candidates) && addReducingProducts(products, candidates)
                && addAvailablePowers(powers, candidates) && addProductPowerPlans(products, candidates)
                && addArithmeticReductions(reductions, products, candidates);
        } catch (StructuralBoundExceeded | WorkLimit exhausted) {
            // Reject structurally invalid input; only bounded exploration may be incomplete.
            if (!inputCollected && exhausted instanceof StructuralBoundExceeded) throw exhausted;
            complete = false;
        }
        return new Generation(List.copyOf(candidates.rewrites.values()), candidates.work.units, complete && candidates.complete);
    }

    private boolean addReductions(Set<FunctionExpr> reductions, Candidates candidates) {
        for (var reduction : reductions) {
            if (reduction.arguments().size() != 2) continue;
            Expr value = reduction.arguments().getFirst(), modulus = reduction.arguments().get(1);
            // Propose only an already normalized value; the checker proves the premises.
            if (modulus.equals(outputModulus(value, modulus))
                    && !candidates.add(reduction, value, "mod-already-reduced")) return false;
        }
        return true;
    }

    /** Erase congruent inner reductions only inside a retained positive reducing root.
     * This is a syntactic proposal; it does not call the independent residue checker.
     */
    private boolean addArithmeticReductions(Set<FunctionExpr> reductions, Set<FunctionExpr> products, Candidates candidates) {
        var roots = new LinkedHashSet<>(reductions);
        roots.addAll(products);
        for (var root : roots) {
            Expr modulus = outputModulus(root, null);
            if (modulus == null) continue;
            try { requirePositive(modulus); }
            catch (IllegalArgumentException unprovedModulus) { continue; }
            Expr value = root.name().equals("mod") ? root.arguments().getFirst()
                : new BinaryExpr(root.arguments().getFirst(), BinaryOperator.MUL, root.arguments().get(1));
            var reduced = eraseInnerArithmeticReductions(value, modulus, candidates.work, 0);
            // Do not introduce a fused-to-ordinary conversion unless an inner reduction was removed.
            // Replace this whole root: an inner value may also be a separately normalized output.
            if (reduced.removed() && !candidates.add(root,
                    new FunctionExpr("mod", List.of(reduced.value(), modulus)), "mod-arithmetic-inner-reductions")) return false;
        }
        return true;
    }

    private ArithmeticReduction eraseInnerArithmeticReductions(Expr value, Expr modulus, Work work, int depth) {
        work.visit(depth);
        if (value instanceof BinaryExpr binary && Set.of(BinaryOperator.ADD, BinaryOperator.SUB, BinaryOperator.MUL).contains(binary.operator())) {
            var left = eraseInnerArithmeticReductions(binary.left(), modulus, work, depth + 1);
            var right = eraseInnerArithmeticReductions(binary.right(), modulus, work, depth + 1);
            boolean removed = left.removed() || right.removed();
            return new ArithmeticReduction(removed ? new BinaryExpr(left.value(), binary.operator(), right.value()) : value, removed);
        }
        if (value instanceof FunctionExpr function && modulus.equals(outputModulus(function, modulus))) {
            if (function.name().equals("mod")) {
                var inner = eraseInnerArithmeticReductions(function.arguments().getFirst(), modulus, work, depth + 1);
                return new ArithmeticReduction(inner.value(), true);
            }
            if (function.name().equals("modmul")) {
                var left = eraseInnerArithmeticReductions(function.arguments().getFirst(), modulus, work, depth + 1);
                var right = eraseInnerArithmeticReductions(function.arguments().get(1), modulus, work, depth + 1);
                return new ArithmeticReduction(new BinaryExpr(left.value(), BinaryOperator.MUL, right.value()), true);
            }
        }
        // A different modulus stops the entire traversal. Exponents, modulus arguments,
        // modpow calls and all other operators are opaque to this proposal.
        return new ArithmeticReduction(value, false);
    }

    /** A residue may replace a unit power only at its matching reducing use. */
    private boolean addReducingProducts(Set<FunctionExpr> products, Candidates candidates) {
        for (var product : products) {
            if (product.arguments().size() != 3) continue;
            for (int index = 0; index < 2; index++) {
                Expr factor = product.arguments().get(index);
                if (!(factor instanceof FunctionExpr function)) continue;
                Power unit = supportedPower(function, candidates.work);
                if (unit == null || !unit.modulus().equals(product.arguments().get(2))
                        || !unit.exponent().equals(Polynomial.constant(Rational.ONE))) continue;
                var arguments = new ArrayList<>(product.arguments());
                arguments.set(index, unit.base());
                if (!candidates.add(product, new FunctionExpr("modmul", arguments), "modmul-unit-power-residue"))
                    return false;
            }
        }
        return true;
    }

    private static boolean multiplicationsOnly(Expr expression, Work work) {
        work.charge(1);
        if (expression instanceof VariableExpr || expression instanceof NumberExpr) return true;
        return expression instanceof FunctionExpr function && function.name().equals("modmul")
            && function.arguments().size() == 3 && multiplicationsOnly(function.arguments().getFirst(), work)
            && multiplicationsOnly(function.arguments().get(1), work);
    }

    private boolean addAvailablePowers(Set<FunctionExpr> powers, Candidates candidates) {
        for (var current : powers) {
            Power exponent = supportedPower(current, candidates.work);
            if (exponent == null) continue;
            if (exponent.exponent().equals(Polynomial.constant(Rational.ONE))
                    && normalized(exponent.base(), exponent.modulus())
                    && !candidates.add(current, exponent.base(), "modpow-unit-normalized")) return false;
            if (!addSmallConstantPower(current, candidates)) return false;
            if (!addExponentDifferences(current, exponent, powers, candidates)) return false;
        }
        return true;
    }

    /** Preserve the established small-power policy. Larger opaque BigInteger.modPow calls
     * are not expanded on the strength of an abstract multiplication counter. */
    private boolean addSmallConstantPower(FunctionExpr current, Candidates candidates) {
        if (!(current.arguments().get(1) instanceof NumberExpr number) || !number.value().isInteger()) return true;
        BigInteger integer = number.value().numerator();
        if (integer.compareTo(BigInteger.TWO) < 0 || integer.compareTo(BigInteger.valueOf(16)) > 0) return true;
        return addFixedPowerPlan(current, current.arguments().getFirst(), integer, current.arguments().get(2), candidates);
    }

    /** Recover the exponent of an existing multiplication DAG, never from a requested target. */
    private boolean addProductPowerPlans(Set<FunctionExpr> products, Candidates candidates) {
        for (var product : products) {
            if (!multiplicationsOnly(product, candidates.work)) continue;
            Power power;
            try { power = normalForm(product, null, candidates.work, 0, false); }
            catch (StructuralBoundExceeded | WorkLimit exhausted) { throw exhausted; }
            catch (IllegalArgumentException notOneBase) { continue; }
            if (power.exponent().totalDegree() != 0 || power.exponent().isZero()) continue;
            BigInteger exponent = power.exponent().terms().values().iterator().next().numerator();
            if (exponent.bitLength() > 10) continue; // the existing bounded AST transport is the limiting representation
            if (!addFixedPowerPlan(product, power.base(), exponent, power.modulus(), candidates)) return false;
        }
        return true;
    }

    private boolean addFixedPowerPlan(Expr source, Expr base, BigInteger exponent, Expr modulus, Candidates candidates) {
        requirePositive(modulus);
        var work = candidates.work;
        // Positive-modulus integer residues are a total associative monoid, including non-units.
        // These are costs of the actual modmul backend, not a BigInteger.modPow performance claim.
        var result = new FixedPowerOptimizer().searchBest(exponent, 3, new FixedPowerCostModel(10, 10, 0, 1),
            true, work.remaining(), work::stopped);
        work.chargeCompleted(result.work());
        candidates.complete &= result.complete();
        if (result.plan().isEmpty()) return true;
        Expr replacement = powerExpression(result.plan().orElseThrow(), base, modulus, work);
        return candidates.add(source, replacement, "modular-fixed-power-portfolio");
    }

    private static Expr powerExpression(FixedPowerPlan plan, Expr base, Expr modulus, Work work) {
        work.charge(plan.multiplications().size() + 2L);
        var nodes = new ArrayList<Expr>();
        nodes.add(new FunctionExpr("mod", List.of(new NumberExpr(1), modulus)));
        nodes.add(base);
        for (var multiplication : plan.multiplications()) {
            work.charge(1);
            nodes.add(new FunctionExpr("modmul", List.of(nodes.get(multiplication.left()), nodes.get(multiplication.right()), modulus)));
        }
        return nodes.get(plan.resultIndex());
    }

    private boolean addExponentDifferences(FunctionExpr current, Power exponent,
            Set<FunctionExpr> powers, Candidates candidates) {
        for (var available : powers) {
            candidates.work.charge(1);
            if (current.equals(available)) continue;
            Power known = supportedPower(available, candidates.work);
            if (known == null || !exponent.base().equals(known.base())
                    || !exponent.modulus().equals(known.modulus()) || known.exponent().isZero()) continue;
            Polynomial difference = exponent.exponent().subtract(known.exponent());
            candidates.work.charge(exponent.exponent().termCount() + known.exponent().termCount());
            if (difference.isZero() || !nonnegative(difference)) continue;
            Expr residual = new FunctionExpr("modpow", List.of(exponent.base(), expression(difference), exponent.modulus()));
            Expr product = new FunctionExpr("modmul", List.of(available, residual, exponent.modulus()));
            if (!candidates.add(current, product, "modpow-available-exponent-difference")) return false;
        }
        return true;
    }

    private Power supportedPower(FunctionExpr expression, Work work) {
        try { return power(expression, work); }
        catch (StructuralBoundExceeded | WorkLimit exhausted) { throw exhausted; }
        catch (IllegalArgumentException outsideFragment) { return null; }
    }

    /** Preserve insertion order, unique-output counting and one shared work ledger. */
    private static final class Candidates {
        private final List<Expr> outputs;
        private final int maximum;
        private final Work work;
        private final Map<List<Expr>, Rewrite> rewrites = new LinkedHashMap<>();
        private boolean complete = true;
        Candidates(List<Expr> outputs, int maximum, Work work) { this.outputs = outputs; this.maximum = maximum; this.work = work; }
        boolean add(Expr source, Expr replacement, String rule) {
            long originalVolume = treeSize(outputs, work), patternVolume = treeSize(List.of(source), work);
            // Replacement compares the pattern at each source occurrence. Expanded AST equality
            // and map hashing must not be hidden behind the small multiplication-DAG step count.
            work.charge(originalVolume * patternVolume);
            var changed = replace(outputs, source, replacement, work);
            long targetVolume = treeSize(changed, work);
            work.charge((rewrites.size() + 3L) * Math.max(originalVolume, targetVolume));
            if (!changed.equals(outputs)) rewrites.putIfAbsent(changed, new Rewrite(rule, changed));
            return rewrites.size() < maximum;
        }
    }

    private static long treeSize(List<Expr> outputs, Work work) {
        var pending = new ArrayDeque<>(outputs);
        long size = 0;
        while (!pending.isEmpty()) {
            work.charge(1);
            if (++size > MAX_NODES) throw new StructuralBoundExceeded();
            Expr expression = pending.removeLast();
            if (expression instanceof FunctionExpr function) {
                work.charge(function.name().length()); pending.addAll(function.arguments());
            } else if (expression instanceof BinaryExpr binary) {
                pending.add(binary.left()); pending.add(binary.right());
            } else if (expression instanceof VariableExpr variable) work.charge(variable.name().length());
            else if (expression instanceof NumberExpr number)
                work.charge(1L + (number.value().numerator().bitLength() + number.value().denominator().bitLength()) / 32);
        }
        return size;
    }

    /** Independently compare residue/exponent normal forms. Does not call generate or trust its rule labels. */
    public Verification verifyEquivalent(List<Expr> source, List<Expr> target) {
        return verifyEquivalent(source, target, DEFAULT_LIMITS, () -> false);
    }

    /** Independent replay shares the caller's remaining allowance and cancellation. */
    public Verification verifyEquivalent(List<Expr> source, List<Expr> target, IterationLimits limits,
            BooleanSupplier cancellation) {
        var work = new Work(limits, cancellation);
        try {
            if (source.size() != target.size() || source.isEmpty()) return new Verification(false, 1);
            for (int i = 0; i < source.size(); i++) {
                boolean equal = false;
                try {
                    Power left = normalForm(source.get(i), null, work, 0, false);
                    equal = left.equals(normalForm(target.get(i), left.modulus(), work, 0, false));
                } catch (IllegalArgumentException outsideSingleBase) { /* Try the product residue fragment. */ }
                if (!equal) {
                    Expr modulus = outputModulus(source.get(i), null);
                    if (modulus == null || !modulus.equals(outputModulus(target.get(i), modulus)))
                        return new Verification(false, work.units);
                    requirePositive(modulus);
                    equal = residue(source.get(i), modulus, work, 0).equals(residue(target.get(i), modulus, work, 0));
                }
                work.charge(1);
                if (!equal) return new Verification(false, work.units);
            }
            return new Verification(true, Math.max(1, work.units));
        } catch (IllegalArgumentException invalid) {
            return new Verification(false, Math.max(1, work.units));
        }
    }

    /** A bare output must be normalized, not merely congruent modulo the modulus. */
    private Expr outputModulus(Expr expression, Expr expected) {
        if (expression instanceof FunctionExpr f) {
            if (f.name().equals("mod") && f.arguments().size() == 2) return f.arguments().get(1);
            if ((f.name().equals("modpow") || f.name().equals("modmul")) && f.arguments().size() == 3)
                return f.arguments().get(2);
        }
        if (expression instanceof VariableExpr v) {
            var matches = normalized.stream().filter(p -> p.value().equals(v.name())
                    && (expected == null || expected.equals(new VariableExpr(p.modulus())))).toList();
            if (matches.size() == 1) return new VariableExpr(matches.getFirst().modulus());
        }
        return null;
    }

    /** Independent multiplicative residue normal form with ordered congruent additive atoms.
     * Additive operands are compared recursively without distribution or polynomial expansion.
     * Inner reductions are erased only under the same positive outer modulus.
     */
    private Map<Integer, Polynomial> residue(Expr expression, Expr modulus, Work work, int depth) {
        work.visit(depth);
        if (expression instanceof BinaryExpr binary) {
            if (binary.operator() == BinaryOperator.MUL)
                return product(residue(binary.left(), modulus, work, depth + 1), residue(binary.right(), modulus, work, depth + 1), work);
            if (binary.operator() == BinaryOperator.ADD || binary.operator() == BinaryOperator.SUB) {
                var left = residue(binary.left(), modulus, work, depth + 1);
                var right = residue(binary.right(), modulus, work, depth + 1);
                return Map.of(work.atom(new AdditiveAtom(binary.operator(), left, right, modulus)), Polynomial.constant(Rational.ONE));
            }
        }
        if (expression instanceof FunctionExpr f && modulus.equals(outputModulus(f, modulus))) {
            requirePositive(modulus);
            if (f.name().equals("mod")) return residue(f.arguments().getFirst(), modulus, work, depth + 1);
            if (f.name().equals("modmul")) return product(residue(f.arguments().getFirst(), modulus, work, depth + 1),
                    residue(f.arguments().get(1), modulus, work, depth + 1), work);
            if (f.name().equals("modpow")) {
                Polynomial exponent = affine(f.arguments().get(1), work, 0);
                if (!nonnegative(exponent)) throw new IllegalArgumentException("nonnegative exponent required");
                var result = new HashMap<Integer, Polynomial>();
                for (var entry : residue(f.arguments().getFirst(), modulus, work, depth + 1).entrySet()) {
                    // Keep the established affine proof bound, even for nested powers.
                    if (entry.getValue().totalDegree() + exponent.totalDegree() > 1)
                        throw new IllegalArgumentException("affine combined exponent required");
                    work.charge((long) Math.max(1, entry.getValue().termCount()) * Math.max(1, exponent.termCount()));
                    Polynomial power = entry.getValue().multiply(exponent);
                    if (!power.isZero()) result.put(entry.getKey(), boundedExponent(power));
                }
                return result;
            }
        }
        validateValue(expression, work, depth + 1);
        return Map.of(work.atom(new ExactAtom(expression, modulus)), Polynomial.constant(Rational.ONE));
    }

    private static Map<Integer, Polynomial> product(Map<Integer, Polynomial> left, Map<Integer, Polynomial> right, Work work) {
        var result = new HashMap<>(left);
        for (var entry : right.entrySet()) {
            Polynomial previous = result.getOrDefault(entry.getKey(), Polynomial.zero());
            work.charge(previous.termCount() + entry.getValue().termCount());
            result.put(entry.getKey(), boundedExponent(previous.add(entry.getValue())));
        }
        if (result.size() > 128) throw new IllegalArgumentException("residue atom bound exceeded");
        return result;
    }

    private static Polynomial boundedExponent(Polynomial exponent) {
        if (exponent.termCount() > 128 || exponent.terms().values().stream().anyMatch(c -> c.numerator().bitLength() > 4096))
            throw new IllegalArgumentException("residue exponent bound exceeded");
        return exponent;
    }

    private void validateValue(Expr expression, Work work, int depth) {
        work.visit(depth);
        if (expression instanceof VariableExpr || expression instanceof NumberExpr n && n.value().isInteger()) return;
        if (expression instanceof BinaryExpr b && Set.of(BinaryOperator.ADD, BinaryOperator.SUB, BinaryOperator.MUL).contains(b.operator())) {
            validateValue(b.left(), work, depth + 1); validateValue(b.right(), work, depth + 1); return;
        }
        if (expression instanceof FunctionExpr f && outputModulus(f, null) != null) {
            requirePositive(outputModulus(f, null));
            validateValue(f.arguments().getFirst(), work, depth + 1);
            if (f.name().equals("modmul")) validateValue(f.arguments().get(1), work, depth + 1);
            if (f.name().equals("modpow") && !nonnegative(affine(f.arguments().get(1), work, 0)))
                throw new IllegalArgumentException("nonnegative exponent required");
            return;
        }
        throw new IllegalArgumentException("unsupported integer value");
    }

    private Power normalForm(Expr expression, Expr expectedModulus, Work work, int depth, boolean reducedByParent) {
        work.visit(depth);
        if (expression instanceof FunctionExpr function && function.name().equals("modpow")) {
            Power result = power(function, work);
            if (expectedModulus != null && !expectedModulus.equals(result.modulus())) throw new IllegalArgumentException("modulus differs");
            return result;
        }
        if (expression instanceof FunctionExpr function && function.name().equals("modmul") && function.arguments().size() == 3) {
            Expr modulus = function.arguments().get(2);
            requirePositive(modulus);
            if (expectedModulus != null && !expectedModulus.equals(modulus)) throw new IllegalArgumentException("modulus differs");
            Power left = normalForm(function.arguments().getFirst(), modulus, work, depth + 1, true);
            Power right = normalForm(function.arguments().get(1), modulus, work, depth + 1, true);
            if (!left.base().equals(right.base())) throw new IllegalArgumentException("product bases differ");
            work.charge(left.exponent().termCount() + right.exponent().termCount());
            return new Power(left.base(), left.exponent().add(right.exponent()), modulus);
        }
        // Congruent factors need not already be normalized: the parent modmul
        // reduces their product. This permission must never reach a bare output.
        if (reducedByParent && expectedModulus != null
                && (expression instanceof VariableExpr || expression instanceof NumberExpr n && n.value().isInteger())) {
            requirePositive(expectedModulus);
            return new Power(expression, Polynomial.constant(Rational.ONE), expectedModulus);
        }
        if (expression instanceof VariableExpr variable) {
            var matches = normalized.stream().filter(p -> p.value().equals(variable.name())
                && (expectedModulus == null || expectedModulus.equals(new VariableExpr(p.modulus())))).toList();
            if (matches.size() == 1) {
                Expr modulus = new VariableExpr(matches.getFirst().modulus());
                requirePositive(modulus);
                return new Power(variable, Polynomial.constant(Rational.ONE), modulus);
            }
        }
        throw new IllegalArgumentException("unsupported modular normal form");
    }
    private Power power(FunctionExpr expression, Work work) {
        if (!expression.name().equals("modpow") || expression.arguments().size() != 3) throw new IllegalArgumentException("modpow arity differs");
        Expr base = expression.arguments().getFirst(), modulus = expression.arguments().get(2);
        validateValue(base, work, 0);
        requirePositive(modulus);
        Polynomial exponent = affine(expression.arguments().get(1), work, 0);
        if (!nonnegative(exponent)) throw new IllegalArgumentException("nonnegative affine exponent not proved");
        return new Power(base, exponent, modulus);
    }
    private Polynomial affine(Expr expression, Work work, int depth) {
        work.visit(depth);
        Polynomial result;
        if (expression instanceof NumberExpr number) {
            if (!number.value().isInteger()) throw new IllegalArgumentException("integer coefficient required");
            result = Polynomial.constant(Rational.fromExact(number.value()));
        } else if (expression instanceof VariableExpr variable) result = Polynomial.variable(variable.name());
        else if (expression instanceof BinaryExpr binary) {
            Polynomial left = affine(binary.left(), work, depth + 1), right = affine(binary.right(), work, depth + 1);
            work.charge((long) Math.max(1, left.termCount()) * Math.max(1, right.termCount()));
            result = switch (binary.operator()) {
                case ADD -> left.add(right);
                case SUB -> left.subtract(right);
                case MUL -> {
                    if (left.totalDegree() + right.totalDegree() > 1) throw new IllegalArgumentException("affine exponent required");
                    yield left.multiply(right);
                }
                default -> throw new IllegalArgumentException("unsupported affine operator");
            };
        } else throw new IllegalArgumentException("unsupported affine expression");
        if (result.termCount() > 128 || result.terms().values().stream().anyMatch(c -> c.numerator().bitLength() > 4096))
            throw new IllegalArgumentException("affine proof bound exceeded");
        return result;
    }
    private boolean nonnegative(Polynomial polynomial) {
        return polynomial.totalDegree() <= 1 && polynomial.terms().entrySet().stream().allMatch(term ->
            term.getValue().numerator().signum() >= 0 && term.getValue().denominator().equals(BigInteger.ONE)
                && term.getKey().powers().keySet().stream().allMatch(name -> nonnegative.contains(name) || positive.contains(name)));
    }
    private void requirePositive(Expr modulus) {
        if (modulus instanceof VariableExpr v && positive.contains(v.name())) return;
        if (modulus instanceof NumberExpr n && n.value().isInteger() && n.value().signum() > 0) return;
        throw new IllegalArgumentException("positive modulus not proved");
    }
    private boolean normalized(Expr base, Expr modulus) {
        return base instanceof VariableExpr b && modulus instanceof VariableExpr m && normalized.contains(new NormalizedInput(b.name(), m.name()));
    }
    private static BigInteger integer(Map<String, ?> inputs, String name) {
        if (!(inputs.get(name) instanceof BigInteger value)) throw new IllegalArgumentException("integer input required: " + name);
        return value;
    }
    private static Expr expression(Polynomial polynomial) {
        Expr result = null;
        var terms = polynomial.terms().entrySet().stream().sorted(Comparator.comparing(e -> e.getKey().key())).toList();
        for (var term : terms) {
            Expr coefficient = new NumberExpr(ExactRational.integer(term.getValue().numerator()));
            Expr value = coefficient;
            if (!term.getKey().powers().isEmpty()) {
                Expr variable = new VariableExpr(term.getKey().powers().keySet().iterator().next());
                value = term.getValue().isOne() ? variable : new BinaryExpr(coefficient, BinaryOperator.MUL, variable);
            }
            result = result == null ? value : new BinaryExpr(result, BinaryOperator.ADD, value);
        }
        return result == null ? new NumberExpr(0) : result;
    }
    private static void collect(Expr expression, Set<FunctionExpr> powers, Set<FunctionExpr> products, Set<FunctionExpr> reductions, Work work, int depth) {
        work.visit(depth);
        if (expression instanceof FunctionExpr f) {
            for (var argument : f.arguments()) collect(argument, powers, products, reductions, work, depth + 1);
            if (f.name().equals("modpow")) powers.add(f);
            if (f.name().equals("modmul")) products.add(f);
            if (f.name().equals("mod")) reductions.add(f);
        } else if (expression instanceof BinaryExpr b) {
            collect(b.left(), powers, products, reductions, work, depth + 1); collect(b.right(), powers, products, reductions, work, depth + 1);
        }
    }
    private static List<Expr> replace(List<Expr> outputs, Expr source, Expr target, Work work) {
        return outputs.stream().map(output -> replace(output, source, target, work)).toList();
    }
    private static Expr replace(Expr expression, Expr source, Expr target, Work work) {
        work.charge(1);
        if (expression.equals(source)) return target;
        if (expression instanceof FunctionExpr f) return new FunctionExpr(f.name(), f.arguments().stream().map(a -> replace(a, source, target, work)).toList());
        if (expression instanceof BinaryExpr b) return new BinaryExpr(replace(b.left(), source, target, work), b.operator(), replace(b.right(), source, target, work));
        return expression;
    }
    private static final class StructuralBoundExceeded extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        StructuralBoundExceeded() { super("modular proof structural bound exceeded"); }
    }
    private static final class WorkLimit extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        WorkLimit() { super("modular work, time or cancellation limit"); }
    }
    private static final class Work {
        private long units;
        private int visits;
        private final Map<ResidueAtom, Integer> atoms = new HashMap<>();
        private final IterationLimits limits;
        private final BooleanSupplier cancellation;
        private final long started = System.nanoTime();
        Work(IterationLimits limits, BooleanSupplier cancellation) {
            this.limits = Objects.requireNonNull(limits); this.cancellation = Objects.requireNonNull(cancellation);
            charge(1);
        }
        void charge(long amount) {
            long timeout = limits.timeoutMillis() > Long.MAX_VALUE / 1_000_000 ? Long.MAX_VALUE : limits.timeoutMillis() * 1_000_000;
            if (stopped() || amount < 0
                    || amount > limits.maximumWork() - units || System.nanoTime() - started >= timeout) throw new WorkLimit();
            units += amount;
        }
        boolean cancelled() { return cancellation.getAsBoolean() || Thread.currentThread().isInterrupted(); }
        boolean stopped() {
            long timeout = limits.timeoutMillis() > Long.MAX_VALUE / 1_000_000 ? Long.MAX_VALUE : limits.timeoutMillis() * 1_000_000;
            return cancelled() || System.nanoTime() - started >= timeout;
        }
        void chargeCompleted(long amount) {
            if (amount < 0) throw new IllegalArgumentException("negative completed work");
            units = amount > Long.MAX_VALUE - units ? Long.MAX_VALUE : units + amount;
            charge(0);
        }
        IterationLimits remaining() {
            charge(0);
            if (units == limits.maximumWork()) throw new WorkLimit();
            long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
            return new IterationLimits(limits.maximumWork() - units, limits.maximumTerms(),
                Math.max(1, limits.timeoutMillis() - elapsedMillis));
        }
        /** Shared only by this verification. Child identifiers make additive-key hashing
         * and equality shallow; the modulus is part of every key's congruence context.
         */
        int atom(ResidueAtom atom) {
            charge(1);
            if (atom instanceof AdditiveAtom additive) {
                charge(additive.left().values().stream().mapToLong(p -> Math.max(1, p.termCount())).sum());
                charge(additive.right().values().stream().mapToLong(p -> Math.max(1, p.termCount())).sum());
            }
            return atoms.computeIfAbsent(atom, ignored -> atoms.size());
        }
        void visit(int depth) {
            charge(1);
            if (++visits > MAX_NODES || depth > MAX_DEPTH) throw new StructuralBoundExceeded();
        }
    }
}
