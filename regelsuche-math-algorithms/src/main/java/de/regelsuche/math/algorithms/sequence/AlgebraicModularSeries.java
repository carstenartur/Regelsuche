package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.equivalence.Polynomial;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Exact prime-power Cartier automata for supplied algebraic generating functions.
 * The integer polynomial P(x,y) and integer initial branch c must satisfy P(0,c)=0
 * and P_y(0,c) != 0 mod p. Construction computes the modular coefficients of that
 * branch; agreement of a proposed P with a finite observed prefix is separate evidence.
 *
 * <p>Uses the Furstenberg diagonal and the prime-power Cartier identity described in
 * Rowland--Yassawi, arXiv:2408.00750v4, Section 2. States are expanded polynomials,
 * not the paper's more compact base-p/Q representations. No minimality is claimed.</p>
 */
public final class AlgebraicModularSeries {
    private AlgebraicModularSeries() {}

    public enum Status { CONSTRUCTED, INVALID_PREREQUISITE, BUDGET_EXHAUSTED }
    public enum EvaluationStatus { VALUE, BUDGET_EXHAUSTED }
    public enum ValidationStatus { AGREES, INCONSISTENT, BUDGET_EXHAUSTED }

    /** All counts bound live structures as well as deterministic modular arithmetic work. */
    public record Limits(int maximumPrimePower, int maximumStates, int maximumPolynomialTerms,
                         int maximumStoredEntries, int maximumDegree, long maximumWork, int maximumBits) {
        public Limits {
            if (maximumPrimePower < 2 || maximumStates < 1 || maximumStates > 1_000_000
                    || maximumPolynomialTerms < 1 || maximumPolynomialTerms > 1_000_000
                    || maximumStoredEntries < 1 || maximumStoredEntries > 10_000_000
                    || maximumDegree < 1 || maximumDegree > 1_000_000
                    || maximumWork < 1 || maximumBits < 8 || maximumBits > 65_536) {
                throw new IllegalArgumentException("invalid algebraic automaton limits");
            }
        }

        public static Limits standard() {
            return new Limits(65_536, 4096, 16_384, 1_000_000, 2048, 30_000_000, 4096);
        }

        public Limits withWork(long work) {
            return new Limits(maximumPrimePower, maximumStates, maximumPolynomialTerms,
                    maximumStoredEntries, maximumDegree, work, maximumBits);
        }

        public Limits withStates(int states) {
            return new Limits(maximumPrimePower, states, maximumPolynomialTerms,
                    maximumStoredEntries, maximumDegree, maximumWork, maximumBits);
        }
    }

    /** Powers of x and y in a canonical bivariate numerator. */
    public record Power(int x, int y) implements Comparable<Power> {
        public Power {
            if (x < 0 || y < 0) throw new IllegalArgumentException("nonnegative polynomial powers required");
        }

        @Override public int compareTo(Power other) {
            int order = Integer.compare(x, other.x);
            return order == 0 ? Integer.compare(y, other.y) : order;
        }
    }

    /** Transitions read digits from least significant to most significant. */
    public record State(Map<Power, Integer> numerator, List<Integer> transitions, int output) {
        public State {
            numerator = Collections.unmodifiableMap(new TreeMap<>(numerator));
            transitions = List.copyOf(transitions);
        }
    }

    public record Construction(Status status, Optional<Automaton> automaton, long work,
                                int reachedStates, String detail) {}
    public record Evaluation(EvaluationStatus status, Optional<BigInteger> residue, long work, String detail) {}
    public record Validation(ValidationStatus status, int matchedTerms, long work, String detail) {}

    /** Immutable complete automaton. State zero is initial; output is modulo {@link #modulus()}. */
    public static final class Automaton {
        private final Polynomial polynomial;
        private final BigInteger initial;
        private final int prime;
        private final int exponent;
        private final int modulus;
        private final List<State> states;

        private Automaton(Polynomial polynomial, BigInteger initial, int prime, int exponent,
                          int modulus, List<State> states) {
            this.polynomial = polynomial;
            this.initial = initial;
            this.prime = prime;
            this.exponent = exponent;
            this.modulus = modulus;
            this.states = List.copyOf(states);
        }

        public Polynomial polynomial() { return polynomial; }
        public BigInteger initial() { return initial; }
        public int prime() { return prime; }
        public int exponent() { return exponent; }
        public int modulus() { return modulus; }
        public List<State> states() { return states; }

        /** Arbitrarily large nonnegative indices; cost is bounded in base-p digit divisions. */
        public Evaluation evaluate(BigInteger index, long maximumWork) {
            Objects.requireNonNull(index);
            if (index.signum() < 0 || maximumWork < 1) throw new IllegalArgumentException("invalid index or work bound");
            long work = 0;
            int state = 0;
            var radix = BigInteger.valueOf(prime);
            do {
                long cost = 1L + (index.bitLength() >>> 6);
                if (Thread.currentThread().isInterrupted() || cost > maximumWork - work) {
                    return new Evaluation(EvaluationStatus.BUDGET_EXHAUSTED, Optional.empty(), work, "index evaluation work exhausted");
                }
                work += cost;
                var digit = index.divideAndRemainder(radix);
                state = states.get(state).transitions().get(digit[1].intValueExact());
                index = digit[0];
            } while (index.signum() > 0);
            return new Evaluation(EvaluationStatus.VALUE, Optional.of(BigInteger.valueOf(states.get(state).output())), work,
                    "residue of the supplied algebraic branch");
        }

        /** Up to 65,536 independent observations are checked modulo p^alpha; this does not prove P for their source. */
        public Validation validatePrefix(List<BigInteger> observed, long maximumWork) {
            if (maximumWork < 1) throw new IllegalArgumentException("positive work bound required");
            if (observed.size() > GeneratorBudget.MAX_BUFFER) {
                return new Validation(ValidationStatus.BUDGET_EXHAUSTED, 0, 0, "prefix buffer bound reached");
            }
            observed = List.copyOf(observed);
            long work = 0;
            var ring = BigInteger.valueOf(modulus);
            for (int i = 0; i < observed.size(); i++) {
                long reductionCost = 1L + (observed.get(i).bitLength() >>> 6);
                if (reductionCost >= maximumWork - work) {
                    return new Validation(ValidationStatus.BUDGET_EXHAUSTED, i, work, "prefix validation work exhausted");
                }
                work += reductionCost;
                var evaluated = evaluate(BigInteger.valueOf(i), maximumWork - work);
                work += evaluated.work();
                if (evaluated.status() == EvaluationStatus.BUDGET_EXHAUSTED) {
                    return new Validation(ValidationStatus.BUDGET_EXHAUSTED, i, work, evaluated.detail());
                }
                if (!observed.get(i).mod(ring).equals(evaluated.residue().orElseThrow())) {
                    return new Validation(ValidationStatus.INCONSISTENT, i, work, "modular mismatch at index " + i);
                }
            }
            return new Validation(ValidationStatus.AGREES, observed.size(), work, "finite modular prefix agreement only");
        }
    }

    /**
     * Construct the entire reachable Cartier closure, or return no automaton. Invalid polynomials,
     * nonprime bases, nonpositive exponents and singular branches have no supported construction.
     */
    public static Construction construct(Polynomial polynomial, BigInteger initial, int prime, int exponent,
                                          Limits limits) {
        Objects.requireNonNull(polynomial);
        Objects.requireNonNull(initial);
        var budget = new Budget(limits);
        var numerators = new ArrayList<Sparse>();
        try {
            int modulus = primePower(prime, exponent, budget);
            requireBranch(polynomial, initial, prime, budget);
            var data = prepareCartier(polynomial, initial, prime, modulus, budget);
            var automaton = closeStates(polynomial, initial, prime, exponent, modulus, data, numerators, budget);
            return new Construction(Status.CONSTRUCTED, Optional.of(automaton), budget.used(), numerators.size(),
                    "complete Cartier closure for the supplied nonsingular branch");
        } catch (InvalidPrerequisite invalid) {
            return invalid(budget, invalid.getMessage());
        } catch (Exhausted exhausted) {
            return new Construction(Status.BUDGET_EXHAUSTED, Optional.empty(), budget.used(), numerators.size(), exhausted.getMessage());
        } catch (GeneratorBudget.LimitReached | RecurrenceWork.LimitReached exhausted) {
            return new Construction(Status.BUDGET_EXHAUSTED, Optional.empty(), budget.used(), numerators.size(),
                    "exact prerequisite arithmetic work or bit bound reached");
        }
    }

    private static int primePower(int prime, int exponent, Budget budget) {
        if (prime < 2 || exponent < 1) throw new InvalidPrerequisite("a prime base and positive exponent are required");
        if (prime > budget.limits.maximumPrimePower()) throw new Exhausted("prime-power bound reached");
        for (int divisor = 2; (long) divisor * divisor <= prime; divisor++) {
            budget.spend(1);
            if (prime % divisor == 0) throw new InvalidPrerequisite("base is not prime");
        }
        int modulus = 1;
        for (int power = 0; power < exponent; power++) {
            budget.spend(1);
            if ((long) modulus * prime > budget.limits.maximumPrimePower()) throw new Exhausted("prime-power bound reached");
            modulus *= prime;
        }
        return modulus;
    }

    private static void requireBranch(Polynomial polynomial, BigInteger initial, int prime, Budget budget) {
        if (polynomial.isZero()) {
            throw new InvalidPrerequisite("a nonzero polynomial in x and y is required");
        }
        if (polynomial.termCount() > budget.limits.maximumPolynomialTerms()) throw new Exhausted("input polynomial term bound reached");
        budget.exact.check(initial);
        var origin = BigInteger.ZERO;
        var derivative = BigInteger.ZERO;
        for (var entry : polynomial.terms().entrySet()) {
            budget.spend(1);
            var powers = entry.getKey().powers();
            if (powers.size() > 2) throw new InvalidPrerequisite("a nonzero polynomial in x and y is required");
            for (var variable : powers.keySet()) {
                if (!variable.equals("x") && !variable.equals("y")) {
                    throw new InvalidPrerequisite("a nonzero polynomial in x and y is required");
                }
            }
            if (!entry.getValue().denominator().equals(BigInteger.ONE)) {
                throw new InvalidPrerequisite("integer polynomial coefficients required");
            }
            var coefficient = budget.exact.check(entry.getValue().numerator());
            int x = entry.getKey().exponentOf("x");
            int y = entry.getKey().exponentOf("y");
            budget.degree(x, y);
            if (x == 0) {
                origin = budget.exact.add(origin, budget.exact.multiply(coefficient, exactPower(initial, y, budget)));
                if (y > 0) derivative = budget.exact.add(derivative,
                        budget.exact.multiply(budget.exact.multiply(coefficient, BigInteger.valueOf(y)),
                                exactPower(initial, y - 1, budget)));
            }
        }
        if (origin.signum() != 0) throw new InvalidPrerequisite("P(0,initial) must vanish exactly");
        if (derivative.mod(BigInteger.valueOf(prime)).signum() == 0) {
            throw new InvalidPrerequisite("P_y(0,initial) is not a unit modulo the prime");
        }
    }

    private record CartierData(Sparse first, Sparse multiplier, int outputInverse) {}

    private static CartierData prepareCartier(Polynomial polynomial, BigInteger initial, int prime, int modulus, Budget budget) {
        var shifted = shift(polynomial, initial, modulus, budget);
        var denominatorTerms = new TreeMap<Power, Integer>();
        var numeratorTerms = new TreeMap<Power, Integer>();
        for (var entry : shifted.terms.entrySet()) {
            var power = entry.getKey();
            // P(xy,y)/y is a polynomial because the shifted P has zero constant.
            put(denominatorTerms, new Power(power.x(), power.x() + power.y() - 1), entry.getValue(), modulus, budget);
            if (power.y() > 0) put(numeratorTerms, new Power(power.x(), power.x() + power.y()),
                    (long) entry.getValue() * power.y(), modulus, budget);
        }
        var denominator = new Sparse(denominatorTerms);
        int constant = initial.mod(BigInteger.valueOf(modulus)).intValueExact();
        for (var entry : denominator.terms.entrySet()) {
            put(numeratorTerms, entry.getKey(), (long) constant * entry.getValue(), modulus, budget);
        }
        int k = modulus / prime;
        var first = multiply(new Sparse(numeratorTerms), power(denominator, k - 1, modulus, budget), modulus, budget);
        var multiplier = power(denominator, (prime - 1) * k, modulus, budget);
        int denominatorConstant = modularPower(denominator.terms.getOrDefault(new Power(0, 0), 0), k, modulus, budget);
        budget.spend(1L + (Integer.SIZE - Integer.numberOfLeadingZeros(modulus)));
        int inverse = BigInteger.valueOf(denominatorConstant).modInverse(BigInteger.valueOf(modulus)).intValueExact();
        return new CartierData(first, multiplier, inverse);
    }

    private static Automaton closeStates(Polynomial polynomial, BigInteger initial, int prime, int exponent,
                                          int modulus, CartierData data, List<Sparse> numerators, Budget budget) {
        var known = new HashMap<Sparse, Integer>();
        var transitions = new ArrayList<List<Integer>>();
        var outputs = new ArrayList<Integer>();
        addState(data.first(), prime, known, numerators, budget);
        for (int state = 0; state < numerators.size(); state++) {
            var product = multiply(numerators.get(state), data.multiplier(), modulus, budget);
            var successors = cartierSuccessors(product, prime, modulus, budget);
            var row = new ArrayList<Integer>(prime);
            for (var successor : successors) {
                var identifier = known.get(successor);
                if (identifier == null) identifier = addState(successor, prime, known, numerators, budget);
                row.add(identifier);
            }
            transitions.add(List.copyOf(row));
            outputs.add((int) ((long) numerators.get(state).terms.getOrDefault(new Power(0, 0), 0) * data.outputInverse() % modulus));
        }
        var states = new ArrayList<State>();
        for (int i = 0; i < numerators.size(); i++) {
            states.add(new State(numerators.get(i).terms, transitions.get(i), outputs.get(i)));
        }
        return new Automaton(polynomial, initial, prime, exponent, modulus, states);
    }

    private static List<Sparse> cartierSuccessors(Sparse product, int prime, int modulus, Budget budget) {
        var successors = new ArrayList<TreeMap<Power, Integer>>();
        budget.spend(prime);
        for (int digit = 0; digit < prime; digit++) successors.add(new TreeMap<>());
        for (var entry : product.terms.entrySet()) {
            budget.spend(1);
            int digit = entry.getKey().x() % prime;
            if (entry.getKey().y() % prime == digit) {
                put(successors.get(digit), new Power(entry.getKey().x() / prime, entry.getKey().y() / prime),
                        entry.getValue(), modulus, budget);
            }
        }
        return successors.stream().map(Sparse::new).toList();
    }

    /**
     * Reconstruct a signed integer only if the caller supplies an independently justified |a| <= bound
     * and modulus > 2*bound. The method checks uniqueness in that interval, not validity of the bound.
     */
    public static Optional<BigInteger> reconstructBounded(BigInteger residue, BigInteger modulus, BigInteger bound) {
        if (modulus.signum() <= 0 || bound.signum() < 0 || residue.signum() < 0 || residue.compareTo(modulus) >= 0) {
            throw new IllegalArgumentException("invalid residue, modulus or absolute bound");
        }
        if (modulus.compareTo(bound.shiftLeft(1)) <= 0) return Optional.empty();
        var candidate = residue.compareTo(bound) > 0 ? residue.subtract(modulus) : residue;
        return candidate.abs().compareTo(bound) <= 0 ? Optional.of(candidate) : Optional.empty();
    }

    private static Construction invalid(Budget budget, String detail) {
        return new Construction(Status.INVALID_PREREQUISITE, Optional.empty(), budget.used(), 0, detail);
    }

    private static BigInteger exactPower(BigInteger base, int exponent, Budget budget) {
        var result = BigInteger.ONE;
        for (int remaining = exponent; remaining > 0; remaining >>>= 1) {
            if ((remaining & 1) != 0) result = budget.exact.multiply(result, base);
            if (remaining > 1) base = budget.exact.multiply(base, base);
        }
        return result;
    }

    private static Sparse shift(Polynomial polynomial, BigInteger initial, int modulus, Budget budget) {
        var result = new TreeMap<Power, Integer>();
        int constant = initial.mod(BigInteger.valueOf(modulus)).intValueExact();
        var linear = new TreeMap<Power, Integer>();
        if (constant != 0) linear.put(new Power(0, 0), constant);
        linear.put(new Power(0, 1), 1);
        var shiftedY = new Sparse(linear);
        var ordered = polynomial.terms().entrySet().stream().sorted(Map.Entry.comparingByKey(
                java.util.Comparator.comparing(entry -> entry.key()))).toList();
        for (var entry : ordered) {
            budget.spend(1L + (entry.getValue().numerator().bitLength() >>> 6));
            int coefficient = entry.getValue().numerator().mod(BigInteger.valueOf(modulus)).intValueExact();
            var expansion = power(shiftedY, entry.getKey().exponentOf("y"), modulus, budget);
            for (var term : expansion.terms.entrySet()) {
                put(result, new Power(term.getKey().x() + entry.getKey().exponentOf("x"), term.getKey().y()),
                        (long) coefficient * term.getValue(), modulus, budget);
            }
        }
        return new Sparse(result);
    }

    private static int addState(Sparse state, int prime, Map<Sparse, Integer> known, List<Sparse> states, Budget budget) {
        if (states.size() == budget.limits.maximumStates()) throw new Exhausted("state bound reached");
        budget.store((long) state.terms.size() + prime + 1);
        int identifier = states.size();
        states.add(state);
        known.put(state, identifier);
        return identifier;
    }

    private static Sparse power(Sparse polynomial, int exponent, int modulus, Budget budget) {
        var result = new Sparse(Map.of(new Power(0, 0), 1));
        for (int remaining = exponent; remaining > 0; remaining >>>= 1) {
            if ((remaining & 1) != 0) result = multiply(result, polynomial, modulus, budget);
            if (remaining > 1) polynomial = multiply(polynomial, polynomial, modulus, budget);
        }
        return result;
    }

    private static int modularPower(int base, int exponent, int modulus, Budget budget) {
        long result = 1;
        long factor = base;
        for (int remaining = exponent; remaining > 0; remaining >>>= 1) {
            budget.spend(2);
            if ((remaining & 1) != 0) result = result * factor % modulus;
            factor = factor * factor % modulus;
        }
        return (int) result;
    }

    private static Sparse multiply(Sparse left, Sparse right, int modulus, Budget budget) {
        var result = new TreeMap<Power, Integer>();
        for (var a : left.terms.entrySet()) {
            for (var b : right.terms.entrySet()) {
                put(result, new Power(a.getKey().x() + b.getKey().x(), a.getKey().y() + b.getKey().y()),
                        (long) a.getValue() * b.getValue(), modulus, budget);
            }
        }
        return new Sparse(result);
    }

    private static void put(TreeMap<Power, Integer> destination, Power power, long coefficient, int modulus, Budget budget) {
        budget.spend(1);
        budget.degree(power.x(), power.y());
        int value = (int) ((destination.getOrDefault(power, 0) + coefficient) % modulus);
        if (value == 0) destination.remove(power);
        else destination.put(power, value);
        if (destination.size() > budget.limits.maximumPolynomialTerms()) throw new Exhausted("polynomial term bound reached");
    }

    private record Sparse(Map<Power, Integer> terms) {
        private Sparse { terms = Collections.unmodifiableMap(new TreeMap<>(terms)); }
    }

    private static final class Budget {
        final Limits limits;
        final RecurrenceWork exact;
        final GeneratorBudget shared;
        long stored;

        Budget(Limits limits) {
            this.limits = limits;
            shared = new GeneratorBudget(new SequenceGenerators.Limits(limits.maximumWork(), limits.maximumBits(), 4));
            exact = new RecurrenceWork(shared, limits.maximumBits());
        }

        long used() { return shared.used(); }

        void spend(long amount) {
            if (Thread.currentThread().isInterrupted() || amount < 0 || amount > limits.maximumWork() - used()) {
                throw new Exhausted("arithmetic work bound reached");
            }
            shared.spend(amount);
        }

        void store(long amount) {
            spend(amount);
            if (amount > limits.maximumStoredEntries() - stored) throw new Exhausted("stored-state entry bound reached");
            stored += amount;
        }

        void degree(int x, int y) {
            if ((long) x + y > limits.maximumDegree()) throw new Exhausted("polynomial degree bound reached");
        }
    }

    private static final class InvalidPrerequisite extends RuntimeException {
        private static final long serialVersionUID = 1L;
        InvalidPrerequisite(String message) { super(message, null, false, false); }
    }

    private static final class Exhausted extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Exhausted(String message) { super(message, null, false, false); }
    }
}
