package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Index- and parameter-polynomial homogeneous recurrences inferred over the rationals from integer observations. */
public final class PolynomialRecurrences {
    private PolynomialRecurrences() {}

    /** Consecutive observations; each series retains its own parameter, starting index and initial conditions. */
    public record Sample(BigInteger parameter, int firstIndex, List<BigInteger> terms) {
        public Sample {
            Objects.requireNonNull(parameter, "parameter");
            Objects.requireNonNull(terms, "terms");
            if ((long) firstIndex + terms.size() - 1 > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("last observed index exceeds the integer index range");
            }
            terms = List.copyOf(terms);
        }
    }

    static final int MAX_COEFFICIENT_COLUMNS = 1024;

    /** At most 1024 coefficient columns; the same work and magnitude limits apply to a fresh prediction. */
    public record Limits(int maximumOrder, int maximumIndexDegree, int maximumParameterDegree,
                         long maximumWork, int maximumBits) {
        public Limits {
            if (maximumOrder < 1 || maximumOrder > 511 || maximumIndexDegree < 0 || maximumIndexDegree > 255
                    || maximumParameterDegree < 0 || maximumParameterDegree > 255
                    || ((long) maximumOrder + 1) * (maximumIndexDegree + 1) * (maximumParameterDegree + 1) > MAX_COEFFICIENT_COLUMNS) {
                throw new IllegalArgumentException("requested bounds must fit a recurrence of at most " + MAX_COEFFICIENT_COLUMNS + " coefficient columns");
            }
            if (maximumWork < 0 || maximumBits < 1 || maximumBits > 1_048_576) {
                throw new IllegalArgumentException("expected nonnegative work and 1 to 1048576 magnitude bits");
            }
        }
    }

    public enum Status { FOUND, NO_MATCH, LIMIT_REACHED }
    public enum PredictionStatus { VALUE, SINGULAR, NON_INTEGRAL, LIMIT_REACHED }

    public record Result(Status status, Optional<Model> model, long work) {
        public Result {
            Objects.requireNonNull(status);
            Objects.requireNonNull(model);
            if ((status == Status.FOUND) != model.isPresent() || work < 0) throw new IllegalArgumentException("invalid result");
        }
    }

    public record Prediction(PredictionStatus status, Optional<BigInteger> value) {
        public Prediction {
            Objects.requireNonNull(status);
            Objects.requireNonNull(value);
            if ((status == PredictionStatus.VALUE) != value.isPresent()) throw new IllegalArgumentException("invalid prediction");
        }
    }

    public static Result discover(List<Sample> samples, Limits limits) {
        Objects.requireNonNull(samples, "samples");
        var work = new RecurrenceWork(Objects.requireNonNull(limits, "limits"));
        try {
            work.charge(samples.size());
            var snapshot = List.copyOf(samples);
            var rows = new ArrayList<PolynomialRecurrenceSearch.Series>(snapshot.size());
            for (Sample sample : snapshot) {
                work.charge(1L + sample.terms().size());
                work.check(sample.parameter());
                for (BigInteger term : sample.terms()) work.check(term);
                rows.add(new PolynomialRecurrenceSearch.Series(sample.parameter(), sample.firstIndex(),
                        sample.terms().size(), (start, width, ignored) -> sample.terms().subList(start, start + width)));
            }
            var model = PolynomialRecurrenceSearch.search(rows, limits, work);
            return new Result(model.isPresent() ? Status.FOUND : Status.NO_MATCH, model, work.used());
        } catch (RecurrenceWork.LimitReached exhausted) {
            return new Result(Status.LIMIT_REACHED, Optional.empty(), work.used());
        }
    }

    /** A primitive integer relation; index and parameter exponents ascend within each successive lag. */
    public static final class Model {
        private final int order;
        private final int indexDegree;
        private final int parameterDegree;
        private final List<BigInteger> coefficients;
        private final long maximumPredictionWork;
        private final int maximumPredictionBits;

        Model(int order, int indexDegree, int parameterDegree, BigInteger[] coefficients, Limits limits) {
            this(order, indexDegree, parameterDegree, coefficients, limits.maximumWork(), limits.maximumBits());
        }

        Model(int order, int indexDegree, int parameterDegree, BigInteger[] coefficients, long maximumPredictionWork,
              int maximumPredictionBits) {
            this.order = order;
            this.indexDegree = indexDegree;
            this.parameterDegree = parameterDegree;
            this.coefficients = List.copyOf(Arrays.asList(coefficients));
            this.maximumPredictionWork = maximumPredictionWork;
            this.maximumPredictionBits = maximumPredictionBits;
        }

        RecurrenceWork predictionWork() {
            return new RecurrenceWork(maximumPredictionWork, maximumPredictionBits);
        }

        public int order() { return order; }
        public int indexDegree() { return indexDegree; }
        public int parameterDegree() { return parameterDegree; }
        public List<BigInteger> coefficients() { return coefficients; }

        /** Coefficients outside the nonnegative support are zero. Negative lags or exponents are invalid. */
        public BigInteger coefficient(int lag, int indexPower, int parameterPower) {
            if (lag < 0 || indexPower < 0 || parameterPower < 0) throw new IllegalArgumentException("negative monomial index");
            if (lag > order || indexPower > indexDegree || parameterPower > parameterDegree) return BigInteger.ZERO;
            return coefficients.get((lag * (indexDegree + 1) + indexPower) * (parameterDegree + 1) + parameterPower);
        }

        BigInteger polynomial(int lag, int index, BigInteger parameter, RecurrenceWork work) {
            BigInteger value = BigInteger.ZERO;
            var n = BigInteger.valueOf(index);
            for (int i = indexDegree; i >= 0; i--) {
                BigInteger inner = BigInteger.ZERO;
                for (int j = parameterDegree; j >= 0; j--) {
                    inner = work.add(work.multiply(inner, parameter), coefficient(lag, i, j));
                }
                value = work.add(work.multiply(value, n), inner);
            }
            return value;
        }

        /** Solves for a[index+order] without division at singular points or rounding a fractional result. */
        public Prediction predict(int index, BigInteger parameter, List<BigInteger> window) {
            Objects.requireNonNull(parameter);
            Objects.requireNonNull(window);
            if (window.size() != order) throw new IllegalArgumentException("expected one integer per preceding lag");
            if ((long) index + order > Integer.MAX_VALUE) throw new IllegalArgumentException("predicted index is outside the integer index range");
            var work = predictionWork();
            try {
                work.check(parameter);
                work.charge(order);
                var terms = List.copyOf(window);
                for (BigInteger term : terms) work.check(term);
                var leading = polynomial(order, index, parameter, work);
                if (leading.signum() == 0) return new Prediction(PredictionStatus.SINGULAR, Optional.empty());
                BigInteger total = BigInteger.ZERO;
                for (int j = 0; j < order; j++) {
                    total = work.add(total, work.multiply(polynomial(j, index, parameter, work), terms.get(j)));
                }
                BigInteger[] division = work.divideWithRemainder(total.negate(), leading);
                if (division[1].signum() != 0) return new Prediction(PredictionStatus.NON_INTEGRAL, Optional.empty());
                return new Prediction(PredictionStatus.VALUE, Optional.of(division[0]));
            } catch (RecurrenceWork.LimitReached exhausted) {
                return new Prediction(PredictionStatus.LIMIT_REACHED, Optional.empty());
            }
        }

        /** Check a complete observed row as an equation. Future singular windows still have no unique prediction. */
        public boolean satisfiesObservedWindow(int index, BigInteger parameter, List<ExactRational> row) {
            return RationalRecurrences.satisfies(this, index, parameter, row);
        }

        /** Solves the same operator on exact fractions, including nonintegral continuations. */
        public RationalRecurrences.Prediction predictRational(int index, BigInteger parameter, List<ExactRational> window) {
            return RationalRecurrences.predict(this, index, parameter, window);
        }

        public Optional<BigInteger> next(int index, BigInteger parameter, List<BigInteger> window) {
            return predict(index, parameter, window).value();
        }
    }
}
