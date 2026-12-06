package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.LodaRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Bounded comparison of polynomial recurrences and executable integer sequence generators. */
public final class SequenceDiscovery {
    private SequenceDiscovery() {}

    public enum Decision { RECURRENCE, GENERATOR_AGREEMENT, AMBIGUOUS, NO_FORECAST }

    /** A failed rollout keeps its reason and never supplies an incomplete prefix as a forecast. */
    public record Alternative(String family, String model, String status, List<BigInteger> values) {
        public Alternative { values = List.copyOf(values); }
    }

    public record Forecast(Decision decision, List<BigInteger> values, List<Alternative> alternatives) {
        public Forecast {
            values = List.copyOf(values);
            alternatives = List.copyOf(alternatives);
        }
    }

    public static final class Result {
        private final int firstIndex;
        private final List<BigInteger> prefix;
        private final PolynomialRecurrences.Result recurrence;
        private final SequenceGenerators.Result generators;

        private Result(int firstIndex, List<BigInteger> prefix, PolynomialRecurrences.Result recurrence,
                       SequenceGenerators.Result generators) {
            this.firstIndex = firstIndex;
            this.prefix = prefix;
            this.recurrence = recurrence;
            this.generators = generators;
        }

        public PolynomialRecurrences.Result recurrence() { return recurrence; }
        /** Standalone integer program from the fitted recurrence and its minimal observed initial window. */
        public Optional<String> lodaProgram() {
            return recurrence.model().filter(this::replaysPrefix).map(model ->
                    LodaRecurrences.export(model, firstIndex, BigInteger.ZERO, prefix.subList(0, model.order())));
        }

        private boolean replaysPrefix(PolynomialRecurrences.Model model) {
            for (int i = model.order(); i < prefix.size(); i++) {
                var prediction = model.next(firstIndex + i - model.order(), BigInteger.ZERO, prefix.subList(i - model.order(), i));
                if (!prediction.equals(Optional.of(prefix.get(i)))) return false;
            }
            return true;
        }

        public SequenceGenerators.Result generators() { return generators; }

        /** Independent rollouts. A complete recurrence forecast has priority, then unanimous successful generators. */
        public Forecast forecast(int count) {
            if (count < 1 || count > 4096 || (long) firstIndex + prefix.size() + count - 1 > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("forecast requires 1 to 4096 representable indices");
            }
            var all = new ArrayList<Alternative>();
            var baseline = recurrenceForecast(firstIndex, prefix, recurrence, count);
            all.add(baseline);
            for (var attempt : generators.attempts()) {
                if (attempt.models().isEmpty()) {
                    all.add(new Alternative(attempt.family().name(), "", attempt.status().name(), List.of()));
                }
                for (var model : attempt.models()) {
                    var predicted = model.forecast(count);
                    all.add(new Alternative(model.family().name(), model.description(), predicted.status().name(),
                            predicted.values()));
                }
            }
            if (baseline.values().size() == count) return new Forecast(Decision.RECURRENCE, baseline.values(), all);
            var distinct = all.stream().map(Alternative::values).filter(values -> values.size() == count)
                    .distinct().toList();
            if (distinct.size() == 1) return new Forecast(Decision.GENERATOR_AGREEMENT, distinct.getFirst(), all);
            return new Forecast(distinct.isEmpty() ? Decision.NO_FORECAST : Decision.AMBIGUOUS, List.of(), all);
        }

    }

    static Alternative recurrenceForecast(int firstIndex, List<BigInteger> prefix,
            PolynomialRecurrences.Result recurrence, int count) {
        if (recurrence.model().isEmpty()) {
            return new Alternative("POLYNOMIAL", "", recurrence.status().name(), List.of());
        }
        var model = recurrence.model().orElseThrow();
        var window = new ArrayList<>(prefix.subList(prefix.size() - model.order(), prefix.size()));
        var values = new ArrayList<BigInteger>();
        for (int step = 0; step < count; step++) {
            int index = (int) ((long) firstIndex + prefix.size() - model.order() + step);
            var next = model.predict(index, BigInteger.ZERO, window);
            if (next.value().isEmpty()) {
                return new Alternative("POLYNOMIAL", model.coefficients().toString(), next.status().name(), List.of());
            }
            var term = next.value().orElseThrow();
            values.add(term);
            window.removeFirst();
            window.add(term);
        }
        return new Alternative("POLYNOMIAL", model.coefficients().toString(), "VALUE", values);
    }

    public static Result discover(int firstIndex, List<BigInteger> terms, PolynomialRecurrences.Limits recurrences,
                                  SequenceGenerators.Limits generators) {
        Objects.requireNonNull(generators);
        var sample = new PolynomialRecurrences.Sample(BigInteger.ZERO, firstIndex, terms);
        return new Result(firstIndex, sample.terms(), PolynomialRecurrences.discover(List.of(sample), recurrences),
                SequenceGenerators.discover(firstIndex, sample.terms(), generators));
    }
}
