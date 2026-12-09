package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.sequence.DelayedLinearRecurrences;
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

    public enum Decision { RECURRENCE, GENERATOR_AGREEMENT, AMBIGUOUS, NO_FORECAST, DELAYED_LINEAR_RECURRENCE, STEP_DIFFERENCE_PRODUCT, SPARSE_IMPLICIT_RECURRENCE, RADIX_VALUE, POLYNOMIAL_RELATION }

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
            return lodaProgram(LodaRecurrences.PolynomialEncoding.FEWEST_INSTRUCTIONS);
        }

        /** Select a certified polynomial encoding for a fitted recurrence. */
        public Optional<String> lodaProgram(LodaRecurrences.PolynomialEncoding encoding) {
            Objects.requireNonNull(encoding);
            return recurrence.model().filter(this::replaysPrefix).map(model ->
                    LodaRecurrences.export(model, firstIndex, BigInteger.ZERO, prefix.subList(0, model.order()), encoding));
        }

        /** Export an executable model that produced the portfolio's actual forecast, when that family has an encoder. */
        public Optional<String> lodaProgramForForecast(int count) {
            var chosen = forecast(count);
            if (chosen.decision() == Decision.RECURRENCE) return lodaProgram();
            var family = switch (chosen.decision()) {
                case GENERATOR_AGREEMENT -> SequenceGenerators.Family.INTERLEAVED;
                case SPARSE_IMPLICIT_RECURRENCE -> SequenceGenerators.Family.SPARSE_IMPLICIT;
                case RADIX_VALUE -> SequenceGenerators.Family.RADIX_VALUE;
                default -> null;
            };
            if (family == null) return Optional.empty();
            return generators.attempts().stream().filter(a -> a.family() == family)
                    .flatMap(a -> a.models().stream()).filter(m -> m.forecast(count).values().equals(chosen.values()))
                    .flatMap(m -> m.lodaProgram().stream()).findFirst();
        }

        private boolean replaysPrefix(PolynomialRecurrences.Model model) {
            for (int i = model.order(); i < prefix.size(); i++) {
                var prediction = model.next(firstIndex + i - model.order(), BigInteger.ZERO, prefix.subList(i - model.order(), i));
                if (!prediction.equals(Optional.of(prefix.get(i)))) return false;
            }
            return true;
        }

        public SequenceGenerators.Result generators() { return generators; }

        /** Hypothesis fitted and replayed on the reserved part of this prefix, with an absolute onset. */
        public Optional<DelayedLinearRecurrences.Relation> delayedLinearRecurrence() {
            return generators.attempts().stream().filter(a -> a.family() == SequenceGenerators.Family.DELAYED_LINEAR)
                    .flatMap(a -> a.models().stream()).flatMap(m -> m.delayedLinearRecurrence().stream()).findFirst();
        }

        /** Earlier predictors keep priority, including an explicit conflict; the eventual law fills an empty forecast. */
        public Forecast forecast(int count) {
            validateForecast(firstIndex, prefix.size(), count);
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
            return chooseGenerators(all, count);
        }

        public static Forecast chooseGenerators(List<Alternative> all, int count) {
            validateCount(count);
            String delayed = SequenceGenerators.Family.DELAYED_LINEAR.name();
            String product = SequenceGenerators.Family.STEP_DIFFERENCE_PRODUCT.name();
            String implicit = SequenceGenerators.Family.SPARSE_IMPLICIT.name();
            String radix = SequenceGenerators.Family.RADIX_VALUE.name();
            String polynomial = SequenceGenerators.Family.POLYNOMIAL_RELATION.name();
            var established = all.stream().filter(a -> !a.family().equals(delayed) && !a.family().equals(product)
                    && !a.family().equals(implicit) && !a.family().equals(radix) && !a.family().equals(polynomial)).toList();
            var preferred = agreement(Decision.GENERATOR_AGREEMENT, all, established, count);
            if (preferred.decision() != Decision.NO_FORECAST) return preferred;
            var linear = all.stream().filter(a -> a.family().equals(delayed) && a.values().size() == count).findFirst();
            if (linear.isPresent()) return new Forecast(Decision.DELAYED_LINEAR_RECURRENCE, linear.get().values(), all);
            var differences = agreement(Decision.STEP_DIFFERENCE_PRODUCT, all,
                    all.stream().filter(a -> a.family().equals(product)).toList(), count);
            if (differences.decision() != Decision.NO_FORECAST) return differences;
            var sparse = agreement(Decision.SPARSE_IMPLICIT_RECURRENCE, all,
                    all.stream().filter(a -> a.family().equals(implicit)).toList(), count);
            if (sparse.decision() != Decision.NO_FORECAST) return sparse;
            var digits = agreement(Decision.RADIX_VALUE, all,
                    all.stream().filter(a -> a.family().equals(radix)).toList(), count);
            if (digits.decision() != Decision.NO_FORECAST) return digits;
            return agreement(Decision.POLYNOMIAL_RELATION, all,
                    all.stream().filter(a -> a.family().equals(polynomial)).toList(), count);
        }

        private static Forecast agreement(Decision decision, List<Alternative> all, List<Alternative> candidates, int count) {
            var distinct = candidates.stream().map(Alternative::values).filter(v -> v.size() == count).distinct().toList();
            if (distinct.isEmpty()) return new Forecast(Decision.NO_FORECAST, List.of(), all);
            if (distinct.size() == 1) return new Forecast(decision, distinct.getFirst(), all);
            return new Forecast(Decision.AMBIGUOUS, List.of(), all);
        }

    }

    private static void validateCount(int count) {
        if (count < 1 || count > 4096) {
            throw new IllegalArgumentException("forecast requires 1 to 4096 representable indices");
        }
    }

    private static void validateForecast(int firstIndex, int prefixLength, int count) {
        validateCount(count);
        if ((long) firstIndex + prefixLength + count - 1 > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("forecast requires 1 to 4096 representable indices");
        }
    }

    public static Alternative recurrenceForecast(int firstIndex, List<BigInteger> prefix,
            PolynomialRecurrences.Result recurrence, int count) {
        validateForecast(firstIndex, prefix.size(), count);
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
