package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Limits;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Model;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Result;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Status;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Polynomial recurrence discovery over exact rational observations and integer parameter settings. */
public final class RationalRecurrences {
    private RationalRecurrences() {}

    public record Sample(BigInteger parameter, int firstIndex, List<ExactRational> terms) {
        public Sample {
            Objects.requireNonNull(parameter, "parameter");
            Objects.requireNonNull(terms, "terms");
            if ((long) firstIndex + terms.size() - 1 > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("last observed index exceeds the integer index range");
            }
            terms = List.copyOf(terms);
        }
    }

    public enum PredictionStatus { VALUE, SINGULAR, LIMIT_REACHED }

    public record Prediction(PredictionStatus status, Optional<ExactRational> value) {
        public Prediction {
            Objects.requireNonNull(status);
            Objects.requireNonNull(value);
            if ((status == PredictionStatus.VALUE) != value.isPresent()) {
                throw new IllegalArgumentException("invalid rational prediction");
            }
        }
    }

    public static Result discover(List<Sample> samples, Limits limits) {
        Objects.requireNonNull(samples);
        var work = new RecurrenceWork(Objects.requireNonNull(limits));
        try {
            var rows = prepare(samples, work);
            var model = PolynomialRecurrenceSearch.search(rows, limits, work);
            return new Result(model.isPresent() ? Status.FOUND : Status.NO_MATCH, model, work.used());
        } catch (RecurrenceWork.LimitReached exhausted) {
            return new Result(Status.LIMIT_REACHED, Optional.empty(), work.used());
        }
    }

    public enum Completion { COMPLETE, MODEL_LIMIT, LIMIT_REACHED }
    public record Alternatives(Completion completion, List<Model> models, long work) {
        public Alternatives {
            Objects.requireNonNull(completion);
            models = List.copyOf(models);
        }
    }

    /** Continue past the first validated model in the same deterministic ordering and shared fitting budget. */
    public static Alternatives alternatives(List<Sample> samples, Limits limits, int maximumModels) {
        Objects.requireNonNull(samples);
        if (maximumModels < 1 || maximumModels > 256) throw new IllegalArgumentException("expected 1 to 256 models");
        var work = new RecurrenceWork(Objects.requireNonNull(limits));
        var models = new ArrayList<Model>();
        try {
            var series = prepare(samples, work);
            var completion = PolynomialRecurrenceSearch.alternatives(series, limits, work, maximumModels, models);
            return new Alternatives(completion, models, work.used());
        } catch (RecurrenceWork.LimitReached exhausted) {
            return new Alternatives(Completion.LIMIT_REACHED, models, work.used());
        }
    }

    private static List<PolynomialRecurrenceSearch.Series> prepare(List<Sample> samples, RecurrenceWork work) {
        work.charge(samples.size());
        var snapshot = List.copyOf(samples);
        var rows = new ArrayList<PolynomialRecurrenceSearch.Series>(snapshot.size());
        for (var sample : snapshot) {
            work.charge(1L + sample.terms().size());
            work.check(sample.parameter());
            checkTerms(sample.terms(), work);
            rows.add(new PolynomialRecurrenceSearch.Series(sample.parameter(), sample.firstIndex(), sample.terms().size(),
                    (start, width, budget) -> clear(sample.terms().subList(start, start + width), budget).integers()));
        }
        return rows;
    }

    private static void checkTerms(List<ExactRational> terms, RecurrenceWork work) {
        for (var value : terms) {
            work.check(value.numerator());
            work.check(value.denominator());
        }
    }

    private record Scaled(BigInteger denominator, List<BigInteger> integers) {}

    private static Scaled clear(List<ExactRational> terms, RecurrenceWork work) {
        BigInteger denominator = BigInteger.ONE;
        for (var value : terms) {
            var divisor = value.denominator();
            var common = work.gcd(denominator, divisor);
            denominator = work.multiply(denominator, work.divide(divisor, common));
        }
        var integers = new ArrayList<BigInteger>(terms.size());
        for (var value : terms) {
            var factor = work.divide(denominator, value.denominator());
            integers.add(work.multiply(value.numerator(), factor));
        }
        return new Scaled(denominator, integers);
    }

    /** Verify a complete observed equation, including zero leading coefficients. */
    static boolean satisfies(Model model, int index, BigInteger parameter, List<ExactRational> row, Limits limits) {
        if (row.size() != model.order() + 1 || (long) index + model.order() > Integer.MAX_VALUE)
            throw new IllegalArgumentException("invalid observed recurrence window");
        var work = new RecurrenceWork(limits);
        try {
            work.check(parameter);
            checkTerms(row, work);
            var scaled = clear(row, work);
            var residual = BigInteger.ZERO;
            for (int lag = 0; lag < row.size(); lag++) {
                residual = work.add(residual, work.multiply(model.polynomial(lag, index, parameter, work),
                        scaled.integers().get(lag)));
            }
            return residual.signum() == 0;
        } catch (RecurrenceWork.LimitReached exhausted) {
            return false;
        }
    }

    static Prediction predict(Model model, int index, BigInteger parameter, List<ExactRational> window, Limits limits) {
        Objects.requireNonNull(parameter);
        Objects.requireNonNull(window);
        if (window.size() != model.order()) throw new IllegalArgumentException("expected one value per preceding lag");
        if ((long) index + model.order() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("predicted index exceeds the integer index range");
        }
        var work = new RecurrenceWork(limits);
        try {
            work.check(parameter);
            work.charge(model.order());
            var terms = List.copyOf(window);
            checkTerms(terms, work);
            var leading = model.polynomial(model.order(), index, parameter, work);
            if (leading.signum() == 0) return new Prediction(PredictionStatus.SINGULAR, Optional.empty());
            var scaled = clear(terms, work);
            BigInteger sum = BigInteger.ZERO;
            for (int j = 0; j < model.order(); j++) {
                var coefficient = model.polynomial(j, index, parameter, work);
                sum = work.add(sum, work.multiply(coefficient, scaled.integers().get(j)));
            }
            var value = quotient(sum.negate(), scaled.denominator(), leading, work);
            return new Prediction(PredictionStatus.VALUE, Optional.of(value));
        } catch (RecurrenceWork.LimitReached exhausted) {
            return new Prediction(PredictionStatus.LIMIT_REACHED, Optional.empty());
        }
    }

    /** Cancel separately before multiplying denominator factors; the canonical result can be much smaller. */
    private static ExactRational quotient(BigInteger top, BigInteger denominator, BigInteger leading, RecurrenceWork work) {
        var first = work.gcd(top, denominator);
        var reduced = work.divide(top, first);
        var second = work.gcd(reduced, leading);
        var numerator = work.divide(reduced, second);
        var bottom = work.multiply(work.divide(denominator, first), work.divide(leading, second));
        work.operation(numerator, bottom); // Account for the canonical ExactRational constructor's gcd.
        return new ExactRational(numerator, bottom);
    }
}
