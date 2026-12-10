package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.DelayedLinearRecurrences;
import de.regelsuche.math.algorithms.sequence.LodaRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.List;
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
        private final de.regelsuche.discovery.scientific.SequenceDiscovery.Result delegate;

        private Result(de.regelsuche.discovery.scientific.SequenceDiscovery.Result delegate) { this.delegate = delegate; }

        public PolynomialRecurrences.Result recurrence() { return delegate.recurrence(); }
        public SequenceGenerators.Result generators() { return delegate.generators(); }
        public Optional<String> lodaProgram() { return delegate.lodaProgram(); }
        public Optional<String> lodaProgram(LodaRecurrences.PolynomialEncoding encoding) {
            return delegate.lodaProgram(encoding);
        }
        public Optional<String> lodaProgramForForecast(int count) { return delegate.lodaProgramForForecast(count); }
        public Optional<DelayedLinearRecurrences.Relation> delayedLinearRecurrence() {
            return delegate.delayedLinearRecurrence();
        }
        public Forecast forecast(int count) { return fromShared(delegate.forecast(count)); }

        static Forecast chooseGenerators(List<Alternative> all, int count) {
            return fromShared(de.regelsuche.discovery.scientific.SequenceDiscovery.Result.chooseGenerators(all.stream()
                    .map(a -> new de.regelsuche.discovery.scientific.SequenceDiscovery.Alternative(a.family(), a.model(), a.status(), a.values()))
                    .toList(), count));
        }
    }

    private static Alternative fromShared(de.regelsuche.discovery.scientific.SequenceDiscovery.Alternative a) {
        return new Alternative(a.family(), a.model(), a.status(), a.values());
    }

    private static Forecast fromShared(de.regelsuche.discovery.scientific.SequenceDiscovery.Forecast f) {
        return new Forecast(Decision.valueOf(f.decision().name()), f.values(), f.alternatives().stream()
                .map(SequenceDiscovery::fromShared).toList());
    }

    static Alternative recurrenceForecast(int firstIndex, List<BigInteger> prefix,
            PolynomialRecurrences.Result recurrence, int count) {
        return fromShared(de.regelsuche.discovery.scientific.SequenceDiscovery.recurrenceForecast(firstIndex, prefix, recurrence, count));
    }

    public static Result discover(int firstIndex, List<BigInteger> terms, PolynomialRecurrences.Limits recurrences,
                                  SequenceGenerators.Limits generators) {
        return new Result(de.regelsuche.discovery.scientific.SequenceDiscovery.discover(firstIndex, terms, recurrences, generators));
    }
}
