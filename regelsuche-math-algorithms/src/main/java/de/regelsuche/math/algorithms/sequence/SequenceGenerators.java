package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Source-independent discovery of finite automata, formal Euler products and sorted arithmetic sets. */
public final class SequenceGenerators {
    private SequenceGenerators() {}

    public enum Family { DIGIT_AUTOMATON, EULER_PRODUCT, DIVISOR_FILTER, INTERLEAVED }
    public enum Status { FOUND, NO_MATCH, LIMIT_REACHED }

    /** Each family and each independent forecast receives its own deterministic budget. */
    public record Limits(long maximumWork, int maximumBits, int validationTerms) {
        public Limits {
            if (maximumWork < 1 || maximumBits < 1 || maximumBits > 65_536 || validationTerms < 1) {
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
        public Optional<String> lodaProgram() { return law.lodaProgram(observed); }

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
                return new Forecast(Status.FOUND, values, budget.used());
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
        if (terms.size() > GeneratorBudget.MAX_BUFFER || terms.size() > limits.maximumWork()) {
            return new Result(java.util.Arrays.stream(Family.values())
                    .map(f -> new Attempt(f, Status.LIMIT_REACHED, List.of(), 0)).toList());
        }
        var data = List.copyOf(terms);
        var attempts = new ArrayList<Attempt>();
        for (Family family : Family.values()) attempts.add(attempt(family, firstIndex, data, limits));
        return new Result(attempts);
    }

    private static Attempt attempt(Family family, int firstIndex, List<BigInteger> terms, Limits limits) {
        var budget = new GeneratorBudget(limits);
        try {
            budget.buffer(terms.size());
            for (BigInteger x : terms) budget.check(x);
            int cut = terms.size() - limits.validationTerms();
            if (cut < 3) return new Attempt(family, Status.NO_MATCH, List.of(), budget.used());
            var training = terms.subList(0, cut);
            List<Law> proposals = switch (family) {
                case DIGIT_AUTOMATON -> DigitSequenceAutomata.learn(firstIndex, training, budget);
                case EULER_PRODUCT -> EulerProductSequences.learn(firstIndex, training, budget);
                case DIVISOR_FILTER -> DivisorSequenceFilters.learn(training, budget);
                case INTERLEAVED -> InterleavedSequences.learn(firstIndex, training, limits.validationTerms(), budget);
            };
            var accepted = new ArrayList<Model>();
            for (Law law : proposals) {
                var predictions = law.generate((long) firstIndex + cut, limits.validationTerms(), training.getLast(), budget);
                if (predictions.equals(terms.subList(cut, terms.size()))) {
                    accepted.add(new Model(law, (long) firstIndex + terms.size(), terms, limits));
                }
            }
            return new Attempt(family, accepted.isEmpty() ? Status.NO_MATCH : Status.FOUND, accepted, budget.used());
        } catch (GeneratorBudget.LimitReached limit) {
            return new Attempt(family, Status.LIMIT_REACHED, List.of(), budget.used());
        }
    }
}
