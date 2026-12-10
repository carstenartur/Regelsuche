package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.equivalence.BuchbergerAlgorithm;
import de.regelsuche.math.algorithms.equivalence.GradedReverseLexOrder;
import de.regelsuche.math.algorithms.equivalence.Monomial;
import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.TreeSet;

/**
 * Opt-in exact relation systems. A finite fitting prefix proposes equations; it never proves
 * their validity at every index. Specialization and univariate Groebner reduction do establish
 * whether the supplied equations have zero, one or several integer solutions at the next index.
 */
public final class JointPolynomialSequenceRelations {
    private static final int[] PRIMES = {1_000_000_007, 1_000_000_009};
    private static final Comparator<PolynomialSequenceRelations.Monomial> MONOMIAL_ORDER =
            Comparator.comparingInt((PolynomialSequenceRelations.Monomial m) -> m.factors().size())
                    .thenComparing(m -> m.factors().toString());

    private JointPolynomialSequenceRelations() {}

    /** The coefficient/support box is the existing eight-term, magnitude-256 exact relation contract. */
    public record Limits(int maximumOrder, int maximumDegree, int maximumMonomials,
                         int maximumRelations, long maximumWork, int maximumBits) {
        public Limits {
            if (maximumOrder < 1 || maximumOrder > 6 || maximumDegree < 1 || maximumDegree > 3
                    || maximumMonomials < 1 || maximumMonomials > 65_536
                    || maximumRelations < 1 || maximumRelations > 64
                    || maximumWork < 1 || maximumBits < 8 || maximumBits > 65_536) {
                throw new IllegalArgumentException("invalid exact relation search limits");
            }
        }

        public static Limits standard() { return new Limits(6, 3, 4096, 64, 20_000_000, 4096); }
        public Limits withWork(long work) {
            return new Limits(maximumOrder, maximumDegree, maximumMonomials, maximumRelations, work, maximumBits);
        }
    }

    public enum Status { UNIQUE, AMBIGUOUS, INCONSISTENT, BUDGET_EXHAUSTED }
    public enum FitStatus { FITTED, NO_RELATIONS, BUDGET_EXHAUSTED }

    /** All equations are simultaneous constraints, including individually ambiguous equations. */
    public record System(List<PolynomialSequenceRelations.Relation> relations) {
        public System {
            relations = List.copyOf(relations);
            if (relations.isEmpty() || relations.size() > 64) {
                throw new IllegalArgumentException("one to 64 relations required");
            }
        }

        public int order() { return relations.stream().mapToInt(PolynomialSequenceRelations.Relation::order).max().orElse(0); }
    }

    public record Fit(FitStatus status, Optional<System> system, long work, int exploredMonomials,
                      String detail) {}

    /** Values are returned only for a complete unique continuation. No partial forecast on exhaustion. */
    public record Result(Status status, List<BigInteger> values, long work, String detail) {
        public Result { values = List.copyOf(values); }
    }

    /** Separate fitting data and reserved observations make the information boundary explicit. */
    public record Discovery(Fit fit, Result continuation) {}

    /**
     * Expand only independent monomials in two prime fields. Dependencies are reconstructed,
     * normalized and independently evaluated over the integers, without demanding unique roots.
     * A modularly dependent frontier is a proposal heuristic, not an exhaustive ideal computation.
     */
    public static Fit fit(int firstIndex, List<BigInteger> fitting, Limits limits) {
        if (fitting.size() < 20) throw new IllegalArgumentException("at least 20 fitting terms required");
        var budget = budget(limits);
        var relations = new ArrayList<PolynomialSequenceRelations.Relation>();
        var explored = new int[1];
        try {
            budget.buffer(fitting.size());
            fitting = List.copyOf(fitting);
            for (var value : fitting) budget.check(value);
            for (int prime : PRIMES) {
                var residues = new int[fitting.size()];
                for (int i = 0; i < residues.length; i++) {
                    budget.spend(1L + (fitting.get(i).bitLength() >>> 6));
                    residues[i] = fitting.get(i).mod(BigInteger.valueOf(prime)).intValueExact();
                }
                for (int order = 1; order <= limits.maximumOrder(); order++) {
                    frontier(firstIndex, fitting, residues, order, false, prime, limits, budget, relations, explored);
                    frontier(firstIndex, fitting, residues, order, true, prime, limits, budget, relations, explored);
                }
            }
            if (relations.isEmpty()) return new Fit(FitStatus.NO_RELATIONS, Optional.empty(), budget.used(),
                    explored[0], "no exact relation in the bounded proposal frontier");
            return new Fit(FitStatus.FITTED, Optional.of(new System(relations)), budget.used(), explored[0],
                    "finite fitting agreement; no all-index claim");
        } catch (GeneratorBudget.LimitReached | RecurrenceWork.LimitReached exhausted) {
            return new Fit(FitStatus.BUDGET_EXHAUSTED, Optional.empty(), budget.used(), explored[0],
                    "work, monomial, relation, buffer or coefficient-bit bound reached");
        }
    }

    /** Fit once, then predict every reserved term and the requested continuation with one total work cap. */
    public static Discovery discover(int firstIndex, List<BigInteger> fitting, List<BigInteger> reserved,
                                      int count, Limits limits) {
        if (count < 0 || count > 65_536) throw new IllegalArgumentException("invalid forecast count");
        if (reserved.size() < 5) throw new IllegalArgumentException("at least five independent reserved terms required");
        if ((long) fitting.size() + reserved.size() + count > GeneratorBudget.MAX_BUFFER) {
            var detail = "combined observation and forecast buffer bound reached";
            return new Discovery(new Fit(FitStatus.BUDGET_EXHAUSTED, Optional.empty(), 0, 0, detail),
                    new Result(Status.BUDGET_EXHAUSTED, List.of(), 0, detail));
        }
        fitting = List.copyOf(fitting);
        reserved = List.copyOf(reserved);
        var fitted = fit(firstIndex, fitting, limits);
        if (fitted.system().isEmpty()) {
            var status = fitted.status() == FitStatus.BUDGET_EXHAUSTED ? Status.BUDGET_EXHAUSTED : Status.AMBIGUOUS;
            return new Discovery(fitted, new Result(status, List.of(), 0, fitted.detail()));
        }
        long remaining = limits.maximumWork() - fitted.work();
        if (remaining <= 0) return new Discovery(fitted,
                new Result(Status.BUDGET_EXHAUSTED, List.of(), 0, "no work remains for independent validation"));
        return new Discovery(fitted, validateAndForecast(fitted.system().orElseThrow(),
                (long) firstIndex + fitting.size(), fitting, reserved, count, limits.withWork(remaining)));
    }

    /** Check all observed constraints before attempting unique reserved-term predictions and continuation. */
    public static Result validateAndForecast(System system, long nextIndex, List<BigInteger> preceding,
                                             List<BigInteger> reserved, int count, Limits limits) {
        if (preceding.size() < system.order() || count < 0 || count > 65_536
                || nextIndex > Long.MAX_VALUE - (long) reserved.size() - count) {
            throw new IllegalArgumentException("invalid window, index or count");
        }
        var budget = budget(limits);
        try {
            if (system.relations().size() > limits.maximumRelations()) throw new GeneratorBudget.LimitReached();
            budget.buffer((long) preceding.size() + reserved.size() + count);
            preceding = List.copyOf(preceding);
            reserved = List.copyOf(reserved);
            for (var value : preceding) budget.check(value);
            for (var value : reserved) budget.check(value);
            var observed = new ArrayList<>(preceding);
            var work = new RecurrenceWork(budget, limits.maximumBits());
            // This independent exact pass reports contradictions even if an earlier root is ambiguous.
            for (int i = 0; i < reserved.size(); i++) {
                for (var relation : system.relations()) {
                    if (residual(relation, nextIndex + i, observed, reserved.get(i), work).signum() != 0) {
                        return new Result(Status.INCONSISTENT, List.of(), budget.used(),
                                "reserved term contradicts the fitted system at index " + (nextIndex + i));
                    }
                }
                observed.add(reserved.get(i));
            }
            var window = new ArrayList<>(preceding);
            var forecast = new ArrayList<BigInteger>();
            for (int i = 0; i < reserved.size() + count; i++) {
                var roots = jointRoots(system, nextIndex + i, window, limits, budget);
                if (roots.isEmpty()) return new Result(Status.AMBIGUOUS, List.of(), budget.used(),
                        "all specialized constraints vanish at index " + (nextIndex + i));
                if (roots.orElseThrow().isEmpty()) return new Result(Status.INCONSISTENT, List.of(), budget.used(),
                        "no common integer root at index " + (nextIndex + i));
                if (roots.orElseThrow().size() != 1) return new Result(Status.AMBIGUOUS, List.of(), budget.used(),
                        "multiple common integer roots at index " + (nextIndex + i));
                var value = roots.orElseThrow().getFirst();
                if (i < reserved.size() && !value.equals(reserved.get(i))) {
                    return new Result(Status.INCONSISTENT, List.of(), budget.used(), "reserved prediction disagrees");
                }
                window.add(value);
                if (i >= reserved.size()) forecast.add(value);
            }
            return new Result(Status.UNIQUE, forecast, budget.used(),
                    "unique integer continuation conditional on the supplied relations");
        } catch (GeneratorBudget.LimitReached | RecurrenceWork.LimitReached exhausted) {
            return new Result(Status.BUDGET_EXHAUSTED, List.of(), budget.used(),
                    "work, buffer, Groebner or coefficient-bit bound reached");
        }
    }

    public static Result forecast(System system, long nextIndex, List<BigInteger> preceding,
                                  int count, Limits limits) {
        return validateAndForecast(system, nextIndex, preceding, List.of(), count, limits);
    }

    private static GeneratorBudget budget(Limits limits) {
        return new GeneratorBudget(new SequenceGenerators.Limits(limits.maximumWork(), limits.maximumBits(), 4));
    }

    private static void frontier(int first, List<BigInteger> fitting, int[] residues, int order, boolean index,
                                 int prime, Limits limits, GeneratorBudget budget,
                                 List<PolynomialSequenceRelations.Relation> relations, int[] explored) {
        int rows = fitting.size() - order;
        budget.buffer((long) rows * (2 * rows + 1));
        var pivots = new long[rows][];
        var basis = new ArrayList<PolynomialSequenceRelations.Monomial>();
        var leading = new ArrayList<PolynomialSequenceRelations.Monomial>();
        var pending = new PriorityQueue<>(MONOMIAL_ORDER);
        var seen = new HashSet<PolynomialSequenceRelations.Monomial>();
        var one = new PolynomialSequenceRelations.Monomial(List.of());
        pending.add(one);
        seen.add(one);
        while (!pending.isEmpty()) {
            if (++explored[0] > limits.maximumMonomials()) throw new GeneratorBudget.LimitReached();
            var term = pending.remove();
            budget.spend(leading.size() + 1L);
            if (leading.stream().anyMatch(m -> m.divides(term))) continue;
            var vector = new long[2 * rows + 1];
            for (int row = 0; row < rows; row++) {
                vector[row] = term.value((long) first + order + row, residues, order + row, prime, budget);
            }
            vector[rows + basis.size()] = 1;
            int pivot = PolynomialSequenceRelations.reduce(vector, pivots, rows, prime, budget);
            if (pivot < 0) {
                leading.add(term);
                var support = new ArrayList<>(basis);
                support.add(term);
                retainExact(reconstruct(support, vector, rows, prime, budget), first, fitting, limits, budget, relations);
            } else {
                pivots[pivot] = vector;
                basis.add(term);
                extendFrontier(term, index, order, limits, budget, seen, pending);
            }
        }
    }

    private static void retainExact(Optional<PolynomialSequenceRelations.Relation> reconstructed, int first,
                                    List<BigInteger> fitting, Limits limits, GeneratorBudget budget,
                                    List<PolynomialSequenceRelations.Relation> relations) {
        if (reconstructed.isEmpty()) return;
        var relation = reconstructed.orElseThrow();
        var work = new RecurrenceWork(budget, limits.maximumBits());
        for (int position = relation.order(); position < fitting.size(); position++) {
            if (residual(relation, (long) first + position, fitting.subList(0, position), fitting.get(position), work).signum() != 0) return;
        }
        if (!relations.contains(relation)) {
            if (relations.size() == limits.maximumRelations()) throw new GeneratorBudget.LimitReached();
            relations.add(relation);
        }
    }

    private static void extendFrontier(PolynomialSequenceRelations.Monomial term, boolean index, int order,
                                       Limits limits, GeneratorBudget budget,
                                       HashSet<PolynomialSequenceRelations.Monomial> seen,
                                       PriorityQueue<PolynomialSequenceRelations.Monomial> pending) {
        if (term.factors().size() == limits.maximumDegree()) return;
        for (int variable = index ? -1 : 0; variable <= order; variable++) {
            if (variable == 0 && term.targetDegree() == 2) continue;
            var factors = new ArrayList<>(term.factors());
            factors.add(variable);
            factors.sort(Integer::compareTo);
            var child = new PolynomialSequenceRelations.Monomial(factors);
            budget.spend(1);
            if (seen.add(child)) pending.add(child);
            if (seen.size() > limits.maximumMonomials()) throw new GeneratorBudget.LimitReached();
        }
    }

    private static Optional<PolynomialSequenceRelations.Relation> reconstruct(
            List<PolynomialSequenceRelations.Monomial> support, long[] vector, int rows, int prime,
            GeneratorBudget budget) {
        var terms = new ArrayList<PolynomialSequenceRelations.Monomial>();
        var fractions = new ArrayList<long[]>();
        long denominator = 1;
        for (int i = 0; i < support.size(); i++) {
            budget.spend(1);
            if (vector[rows + i] == 0) continue;
            if (terms.size() == 8) return Optional.empty();
            var fraction = PolynomialSequenceRelations.reconstruct(vector[rows + i], prime, budget);
            if (fraction == null) return Optional.empty();
            terms.add(support.get(i));
            fractions.add(fraction);
            denominator = denominator / BigInteger.valueOf(denominator).gcd(BigInteger.valueOf(fraction[1])).longValueExact()
                    * fraction[1];
            if (denominator > 256) return Optional.empty();
        }
        if (terms.size() < 2 || terms.stream().noneMatch(m -> m.targetDegree() > 0)) return Optional.empty();
        var coefficients = new ArrayList<BigInteger>();
        for (var fraction : fractions) {
            long coefficient = fraction[0] * (denominator / fraction[1]);
            if (Math.abs(coefficient) > 256) return Optional.empty();
            coefficients.add(budget.check(BigInteger.valueOf(coefficient)));
        }
        var permutation = new ArrayList<Integer>();
        for (int i = 0; i < terms.size(); i++) permutation.add(i);
        permutation.sort(Comparator.comparing(terms::get, MONOMIAL_ORDER));
        var normalizedTerms = permutation.stream().map(terms::get).toList();
        var gcd = coefficients.stream().reduce(BigInteger.ZERO, BigInteger::gcd);
        var divisor = coefficients.get(permutation.getFirst()).signum() < 0 ? gcd.negate() : gcd;
        var normalizedCoefficients = permutation.stream().map(i -> coefficients.get(i).divide(divisor)).toList();
        return Optional.of(new PolynomialSequenceRelations.Relation(normalizedTerms, normalizedCoefficients));
    }

    private static BigInteger[] specialize(PolynomialSequenceRelations.Relation relation, long index,
                                            List<BigInteger> preceding, RecurrenceWork work) {
        var coefficients = new BigInteger[]{BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO};
        for (int i = 0; i < relation.monomials().size(); i++) {
            var monomial = relation.monomials().get(i);
            var coefficient = relation.coefficients().get(i);
            for (int variable : monomial.factors()) {
                if (variable != 0) coefficient = work.multiply(coefficient,
                        variable < 0 ? BigInteger.valueOf(index) : preceding.get(preceding.size() - variable));
            }
            int degree = monomial.targetDegree();
            coefficients[degree] = work.add(coefficients[degree], coefficient);
        }
        return coefficients;
    }

    private static BigInteger residual(PolynomialSequenceRelations.Relation relation, long index,
                                        List<BigInteger> preceding, BigInteger target, RecurrenceWork work) {
        var c = specialize(relation, index, preceding, work);
        return work.add(work.multiply(work.add(work.multiply(c[2], target), c[1]), target), c[0]);
    }

    private static Optional<List<BigInteger>> jointRoots(System system, long index, List<BigInteger> preceding,
                                                         Limits limits, GeneratorBudget budget) {
        var work = new RecurrenceWork(budget, limits.maximumBits());
        var polynomials = new ArrayList<Polynomial>();
        var specialized = new ArrayList<BigInteger[]>();
        BigInteger[] linear = null;
        int bits = 1;
        for (var relation : system.relations()) {
            var coefficients = specialize(relation, index, preceding, work);
            specialized.add(coefficients);
            if (coefficients[2].signum() == 0) {
                if (coefficients[1].signum() != 0) linear = coefficients;
                else if (coefficients[0].signum() != 0) return Optional.of(List.of());
            }
            var polynomial = Polynomial.zero();
            for (int degree = 0; degree <= 2; degree++) {
                bits = Math.max(bits, coefficients[degree].abs().bitLength());
                polynomial = polynomial.add(Polynomial.term(new Monomial(degree == 0 ? java.util.Map.of()
                        : java.util.Map.of("a0", degree)), new Rational(coefficients[degree], BigInteger.ONE)));
            }
            if (!polynomial.isZero()) polynomials.add(polynomial);
        }
        if (polynomials.isEmpty()) return Optional.empty();
        // A linear constraint already has at most one integer root. Verify it against every
        // other equation directly, avoiding generic rational elimination and its conservative cap.
        if (linear != null) {
            var roots = integerRoots(linear, work);
            if (roots.isEmpty()) return Optional.of(roots);
            var root = roots.getFirst();
            for (var coefficients : specialized) {
                if (work.add(work.multiply(work.add(work.multiply(coefficients[2], root), coefficients[1]), root),
                        coefficients[0]).signum() != 0) return Optional.of(List.of());
            }
            return Optional.of(roots);
        }
        // All polynomials are univariate quadratics. This conservative transient bound and debit
        // enclose their rational Euclidean reductions; the generic engine also enforces step/pair caps.
        long transientBits = 32L * bits + 64;
        if (transientBits > limits.maximumBits()) throw new GeneratorBudget.LimitReached();
        int steps = 8 * polynomials.size() + 8;
        budget.spend((long) steps * 64 * (1 + (transientBits >>> 6)));
        var reduction = new BuchbergerAlgorithm().computeBasis(polynomials, new GradedReverseLexOrder(), steps, 64);
        if (reduction.budgetExhausted()) throw new GeneratorBudget.LimitReached();
        var reduced = reduction.basis().stream().min(Comparator.comparingInt(Polynomial::totalDegree)).orElseThrow();
        var denominator = BigInteger.ONE;
        for (var value : reduced.terms().values()) {
            work.check(value.numerator());
            work.check(value.denominator());
            denominator = work.multiply(work.divide(denominator, work.gcd(denominator, value.denominator())), value.denominator());
        }
        var coefficients = new BigInteger[]{BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO};
        for (var entry : reduced.terms().entrySet()) {
            coefficients[entry.getKey().exponentOf("a0")] = work.multiply(entry.getValue().numerator(),
                    work.divide(denominator, entry.getValue().denominator()));
        }
        return Optional.of(integerRoots(coefficients, work));
    }

    private static List<BigInteger> integerRoots(BigInteger[] c, RecurrenceWork work) {
        var roots = new TreeSet<BigInteger>();
        if (c[2].signum() == 0) {
            if (c[1].signum() != 0) addIntegralQuotient(c[0].negate(), c[1], work, roots);
            return List.copyOf(roots);
        }
        var discriminant = work.add(work.multiply(c[1], c[1]), work.multiply(BigInteger.valueOf(-4), work.multiply(c[2], c[0])));
        if (discriminant.signum() < 0) return List.of();
        long limbs = 1L + (discriminant.bitLength() >>> 6);
        work.charge(limbs * limbs);
        var squareRoot = discriminant.sqrtAndRemainder();
        if (squareRoot[1].signum() != 0) return List.of();
        var divisor = work.multiply(BigInteger.TWO, c[2]);
        addIntegralQuotient(work.add(c[1].negate(), squareRoot[0]), divisor, work, roots);
        addIntegralQuotient(work.add(c[1].negate(), squareRoot[0].negate()), divisor, work, roots);
        return List.copyOf(roots);
    }

    private static void addIntegralQuotient(BigInteger numerator, BigInteger denominator, RecurrenceWork work,
                                             TreeSet<BigInteger> roots) {
        var parts = work.divideWithRemainder(numerator, denominator);
        if (parts[1].signum() == 0) roots.add(work.check(parts[0]));
    }
}
