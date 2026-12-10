package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Source-independent discovery of finite automata, formal Euler products and sorted arithmetic sets. */
public final class SequenceGenerators {
    private SequenceGenerators() {}

    public enum Family { DIGIT_AUTOMATON, EULER_PRODUCT, DIVISOR_FILTER, INTERLEAVED, DELAYED_LINEAR, STEP_DIFFERENCE_PRODUCT, SPARSE_IMPLICIT, RADIX_VALUE, POLYNOMIAL_RELATION }
    public enum Status { FOUND, NO_MATCH, LIMIT_REACHED }

    /** Each family and each independent forecast receives its own deterministic budget. */
    public record Limits(long maximumWork, int maximumBits, int validationTerms,
                         int maximumLinearComplexity, int maximumLinearCoefficient, int minimumLinearTrainingTerms,
                         boolean stepDifferenceProducts, boolean sparseImplicit, boolean radixValues,
                         boolean polynomialRelations) {
        public Limits(long maximumWork, int maximumBits, int validationTerms,
                int maximumLinearComplexity, int maximumLinearCoefficient, int minimumLinearTrainingTerms,
                boolean stepDifferenceProducts, boolean sparseImplicit, boolean radixValues) {
            this(maximumWork, maximumBits, validationTerms, maximumLinearComplexity, maximumLinearCoefficient,
                    minimumLinearTrainingTerms, stepDifferenceProducts, sparseImplicit, radixValues, false);
        }
        public Limits(long maximumWork, int maximumBits, int validationTerms, int maximumLinearComplexity,
                int maximumLinearCoefficient, int minimumLinearTrainingTerms, boolean stepDifferenceProducts,
                boolean sparseImplicit) {
            this(maximumWork, maximumBits, validationTerms, maximumLinearComplexity, maximumLinearCoefficient,
                    minimumLinearTrainingTerms, stepDifferenceProducts, sparseImplicit, false);
        }
        public Limits(long maximumWork, int maximumBits, int validationTerms, int maximumLinearComplexity,
                int maximumLinearCoefficient, int minimumLinearTrainingTerms, boolean stepDifferenceProducts) {
            this(maximumWork, maximumBits, validationTerms, maximumLinearComplexity, maximumLinearCoefficient,
                    minimumLinearTrainingTerms, stepDifferenceProducts, false);
        }

        public Limits(long maximumWork, int maximumBits, int validationTerms, int maximumLinearComplexity,
                int maximumLinearCoefficient, int minimumLinearTrainingTerms) {
            this(maximumWork, maximumBits, validationTerms, maximumLinearComplexity, maximumLinearCoefficient,
                    minimumLinearTrainingTerms, false);
        }
        /** Default envelope for a learned constant-coefficient law, including its transient. */
        public Limits(long maximumWork, int maximumBits, int validationTerms) {
            this(maximumWork, maximumBits, validationTerms, 8, 256, 20);
        }
        public Limits(long maximumWork, int maximumBits, int validationTerms,
                int maximumLinearComplexity, int maximumLinearCoefficient) {
            this(maximumWork, maximumBits, validationTerms, maximumLinearComplexity, maximumLinearCoefficient, 20);
        }

        /** Exploratory shorter prefixes can be enabled explicitly; the independent holdout still applies. */
        public Limits withMinimumLinearTrainingTerms(int count) {
            return new Limits(maximumWork, maximumBits, validationTerms, maximumLinearComplexity,
                    maximumLinearCoefficient, count, stepDifferenceProducts, sparseImplicit, radixValues, polynomialRelations);
        }

        /** Search bounded products of lag differences after all existing portfolio decisions. */
        public Limits withStepDifferenceProducts() {
            return new Limits(maximumWork, maximumBits, validationTerms, maximumLinearComplexity,
                    maximumLinearCoefficient, minimumLinearTrainingTerms, true, sparseImplicit, radixValues, polynomialRelations);
        }

        /** Fit sparse quadratic lag equations and admit only unique integer continuations. */
        public Limits withSparseImplicitRecurrences() {
            return new Limits(maximumWork, maximumBits, validationTerms, maximumLinearComplexity,
                    maximumLinearCoefficient, minimumLinearTrainingTerms, stepDifferenceProducts, true, radixValues, polynomialRelations);
        }

        /** Add value-producing digit laws after all existing predictors. */
        public Limits withRadixValues() {
            return new Limits(maximumWork, maximumBits, validationTerms, maximumLinearComplexity,
                    maximumLinearCoefficient, minimumLinearTrainingTerms, stepDifferenceProducts, sparseImplicit, true, polynomialRelations);
        }

        /** Search bounded vanishing relations with more terms and lags after all existing predictors. */
        public Limits withPolynomialRelations() {
            return new Limits(maximumWork, maximumBits, validationTerms, maximumLinearComplexity,
                    maximumLinearCoefficient, minimumLinearTrainingTerms, stepDifferenceProducts, sparseImplicit, radixValues, true);
        }

        public Limits {
            if (maximumWork < 1 || maximumBits < 1 || maximumBits > 65_536 || validationTerms < 1
                    || maximumLinearComplexity < 1 || maximumLinearComplexity > 256
                    || maximumLinearCoefficient < 0 || maximumLinearCoefficient > 500_000_003
                    || minimumLinearTrainingTerms < 3 || minimumLinearTrainingTerms > GeneratorBudget.MAX_BUFFER) {
                throw new IllegalArgumentException("invalid generator limits");
            }
        }
        public static Limits standard() { return new Limits(1_000_000, 4096, 4); }
    }

    public record Forecast(Status status, List<BigInteger> values, long work) {
        public Forecast { values = List.copyOf(values); }
    }

    public record Attempt(Family family, Status status, List<Model> models, long work) {
        public Attempt { models = List.copyOf(models); }
    }

    public record Result(List<Attempt> attempts) {
        public Result { attempts = List.copyOf(attempts); }
    }

    /** A law with the series position following the last verified observation. */
    public static final class Model {
        private final Law law;
        private final long nextIndex;
        private final List<BigInteger> observed;
        private final Limits limits;

        private Model(Law law, long nextIndex, List<BigInteger> observed, Limits limits) {
            this.law = law;
            this.nextIndex = nextIndex;
            this.observed = observed; // Immutable snapshot shared by the models fitted in this call.
            this.limits = limits;
        }

        /** Optional native export for generator families with a standalone LODA encoding. */
        public Optional<String> lodaProgram() {
            var generic = genericLodaProgram();
            if (generic.isEmpty()) return generic;
            var proof = certifiedStride();
            if (proof.isEmpty()) return generic;
            var certificate = proof.orElseThrow();
            var alternative = certificate.lodaProgram((int) (nextIndex - observed.size()));
            return StridedRecurrenceExport.cost(alternative, certificate.stride()) < StridedRecurrenceExport.cost(generic.orElseThrow(), 1)
                    ? Optional.of(alternative) : generic;
        }

        /** Keep the original exact-division interpreter program for a paired comparison. */
        public Optional<String> genericLodaProgram() { return law.lodaProgram(observed); }

        /** Fit a strided recurrence and prove its equivalence to the selected implicit equation. */
        public Optional<CertifiedStridedRecurrences.Certificate> certifiedStride() {
            return sparseImplicitRecurrence().flatMap(relation -> CertifiedStridedRecurrences.discover(relation, observed, limits));
        }

        /** Typed coefficients and the first predicted absolute index for an eventual linear law. */
        public Optional<DelayedLinearRecurrences.Relation> delayedLinearRecurrence() {
            return law instanceof DelayedLinearRecurrences.Candidate candidate
                    ? Optional.of(candidate.relation()) : Optional.empty();
        }

        /** Positive lag sizes, including multiplicities, of a fitted difference product. */
        public Optional<List<Integer>> stepDifferenceFactors() {
            return law instanceof StepDifferenceProducts.Product product ? Optional.of(product.steps()) : Optional.empty();
        }

        public Optional<SparseLagRecurrences.Relation> sparseImplicitRecurrence() {
            return law instanceof SparseLagRecurrences.Candidate candidate ? Optional.of(candidate.relation()) : Optional.empty();
        }

        /** Exact bounded relation behind an optional polynomial-relation forecast. */
        public Optional<PolynomialSequenceRelations.Relation> polynomialRelation() {
            return law instanceof PolynomialSequenceRelations.Candidate candidate
                    ? Optional.of(candidate.relation()) : Optional.empty();
        }

        /** Digit-law parameters used for native export, boundary queries and independent certificates. */
        public Optional<RadixValueLaws.Relation> radixRelation() {
            return law instanceof RadixValueLaws.Candidate candidate ? Optional.of(candidate.relation()) : Optional.empty();
        }

        public Family family() { return law.family(); }
        public String description() { return law.description(); }
        public long nextIndex() { return nextIndex; }
        public BigInteger lastObservedValue() { return observed.getLast(); }
        /** The immutable prefix for checking the scope of a fitted generator at a measurement site. */
        public List<BigInteger> observedTerms() { return observed; }

        /** Generate consecutive values in a fresh budget, without partial output on exhaustion. */
        public Forecast forecast(int count) {
            if (count < 0) throw new IllegalArgumentException("negative forecast length");
            var budget = new GeneratorBudget(limits);
            try {
                budget.buffer(count);
                var values = count == 0 ? List.<BigInteger>of() : law.generate(nextIndex, count, lastObservedValue(), budget);
                return new Forecast(values.size() == count ? Status.FOUND : Status.NO_MATCH, values, budget.used());
            } catch (GeneratorBudget.LimitReached limit) {
                return new Forecast(Status.LIMIT_REACHED, List.of(), budget.used());
            }
        }
    }

    interface Law {
        Family family();
        String description();
        default Optional<String> lodaProgram(List<BigInteger> observed) { return Optional.empty(); }
        List<BigInteger> generate(long start, int count, BigInteger previous, GeneratorBudget budget);
    }

    /** Reserve the trailing validationTerms observations before proposing any mechanism. */
    public static Result discover(int firstIndex, List<BigInteger> terms, Limits limits) {
        Objects.requireNonNull(terms);
        Objects.requireNonNull(limits);
        var families = java.util.Arrays.stream(Family.values())
                .filter(f -> f != Family.POLYNOMIAL_RELATION || limits.polynomialRelations())
                .filter(f -> f != Family.RADIX_VALUE || limits.radixValues())
                .filter(f -> f != Family.SPARSE_IMPLICIT || limits.sparseImplicit())
                .filter(f -> f != Family.STEP_DIFFERENCE_PRODUCT || limits.stepDifferenceProducts()).toList();
        if (terms.size() > GeneratorBudget.MAX_BUFFER || terms.size() > limits.maximumWork()) {
            return new Result(families.stream()
                    .map(f -> new Attempt(f, Status.LIMIT_REACHED, List.of(), 0)).toList());
        }
        var data = List.copyOf(terms);
        var attempts = new ArrayList<Attempt>();
        for (Family family : families) attempts.add(attempt(family, firstIndex, data, limits));
        return new Result(attempts);
    }

    private static boolean informative(Family family, List<BigInteger> predicted) {
        return family != Family.STEP_DIFFERENCE_PRODUCT || predicted.stream().anyMatch(n -> n.signum() != 0);
    }

    private static Attempt attempt(Family family, int firstIndex, List<BigInteger> terms, Limits limits) {
        var budget = new GeneratorBudget(limits);
        try {
            budget.buffer(terms.size());
            for (BigInteger x : terms) budget.check(x);
            int holdout = family == Family.DELAYED_LINEAR || family == Family.STEP_DIFFERENCE_PRODUCT || family == Family.SPARSE_IMPLICIT || family == Family.RADIX_VALUE || family == Family.POLYNOMIAL_RELATION ? Math.max(5, limits.validationTerms()) : limits.validationTerms();
            int cut = terms.size() - holdout;
            int minimumTraining = family == Family.DELAYED_LINEAR ? limits.minimumLinearTrainingTerms() : 3;
            if (cut < minimumTraining) return new Attempt(family, Status.NO_MATCH, List.of(), budget.used());
            var training = terms.subList(0, cut);
            List<Law> proposals = switch (family) {
                case POLYNOMIAL_RELATION -> PolynomialSequenceRelations.learn(firstIndex, training, limits, budget);
                case RADIX_VALUE -> RadixValueLaws.learn(firstIndex, training, budget);
                case DIGIT_AUTOMATON -> DigitSequenceAutomata.learn(firstIndex, training, budget);
                case EULER_PRODUCT -> EulerProductSequences.learn(firstIndex, training, budget);
                case DIVISOR_FILTER -> DivisorSequenceFilters.learn(training, budget);
                case STEP_DIFFERENCE_PRODUCT -> StepDifferenceProducts.learn(firstIndex, training, budget);
                case DELAYED_LINEAR -> DelayedLinearRecurrences.learn(firstIndex, training, limits, budget);
                case SPARSE_IMPLICIT -> SparseLagRecurrences.learn(firstIndex, training, limits, budget);
                case INTERLEAVED -> InterleavedSequences.learn(firstIndex, training, limits.validationTerms(), budget);
            };
            var accepted = new ArrayList<Model>();
            for (Law law : proposals) {
                var predictions = law.generate((long) firstIndex + cut, holdout, training.getLast(), budget);
                if (predictions.equals(terms.subList(cut, terms.size())) && informative(family, predictions)) {
                    accepted.add(new Model(law, (long) firstIndex + terms.size(), terms, limits));
                }
            }
            return new Attempt(family, accepted.isEmpty() ? Status.NO_MATCH : Status.FOUND, accepted, budget.used());
        } catch (GeneratorBudget.LimitReached limit) {
            return new Attempt(family, Status.LIMIT_REACHED, List.of(), budget.used());
        }
    }
}
