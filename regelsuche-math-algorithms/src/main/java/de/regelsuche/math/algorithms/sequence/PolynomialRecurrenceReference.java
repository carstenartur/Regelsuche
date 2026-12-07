package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** An integral second-order operator with a constant first term and a parameter-linear second term. */
public record PolynomialRecurrenceReference(BigInteger initial, BigInteger secondMultiplier, List<Term> terms) {
    /** Coefficients are bilinear polynomials in the index and parameter. */
    public record Term(int lag, int indexPower, int parameterPower, int multiplier) {
        public Term {
            if (lag < 0 || lag > 2 || indexPower < 0 || indexPower > 1 || parameterPower < 0 || parameterPower > 1) {
                throw new IllegalArgumentException("invalid second-order monomial");
            }
        }
    }

    public PolynomialRecurrenceReference {
        Objects.requireNonNull(initial);
        Objects.requireNonNull(secondMultiplier);
        terms = List.copyOf(terms);
        record Monomial(int lag, int indexPower, int parameterPower) {}
        var seen = new HashSet<Monomial>();
        for (var term : terms) {
            if (term.multiplier() == 0 || !seen.add(new Monomial(term.lag(), term.indexPower(), term.parameterPower()))) {
                throw new IllegalArgumentException("each monomial requires one nonzero coefficient");
            }
        }
    }

    /** Evaluate from the initial conditions and check every available observation at the requested site. */
    public Optional<BigInteger> valueAt(int index, RationalRecurrences.Sample site, int maximumSteps, int maximumBits) {
        Objects.requireNonNull(site);
        if (maximumSteps < 1 || maximumSteps > 65536 || maximumBits < 1 || maximumBits > 65536) {
            throw new IllegalArgumentException("invalid reference limits");
        }
        if (index < 0 || site.firstIndex() < 0 || (long) site.firstIndex() + site.terms().size() > index
                || (long) index + 1 > maximumSteps || site.parameter().abs().bitLength() > maximumBits) {
            return Optional.empty();
        }
        BigInteger previous = BigInteger.ZERO;
        BigInteger current = initial;
        for (int n = 0; n < index; n++) {
            if (Thread.currentThread().isInterrupted() || current.abs().bitLength() > maximumBits) return Optional.empty();
            int offset = n - site.firstIndex();
            if (offset >= 0 && offset < site.terms().size()
                    && !ExactRational.integer(current).equals(site.terms().get(offset))) return Optional.empty();
            BigInteger next;
            try {
                next = successor(n, site.parameter(), previous, current);
            } catch (ArithmeticException undefined) {
                return Optional.empty();
            }
            previous = current;
            current = next;
        }
        return current.abs().bitLength() <= maximumBits ? Optional.of(current) : Optional.empty();
    }

    private BigInteger successor(long currentIndex, BigInteger parameter, BigInteger previous, BigInteger current) {
        return currentIndex == 0 ? parameter.multiply(secondMultiplier)
                : nextValue(currentIndex - 1, parameter, previous, current);
    }

    /** Apply the tabulated operator with the two preceding values, for a nonnegative first index. */
    private BigInteger nextValue(long firstIndex, BigInteger parameter, BigInteger first, BigInteger second) {
        BigInteger[] factors = {BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO};
        var index = BigInteger.valueOf(firstIndex);
        for (Term term : terms) {
            BigInteger coefficient = BigInteger.valueOf(term.multiplier())
                    .multiply(index.pow(term.indexPower())).multiply(parameter.pow(term.parameterPower()));
            factors[term.lag()] = factors[term.lag()].add(coefficient);
        }
        var division = factors[0].multiply(first).add(factors[1].multiply(second)).negate()
                .divideAndRemainder(factors[2]);
        if (division[1].signum() != 0) throw new ArithmeticException("nonintegral term");
        return division[0];
    }

    /** Match the normalized operator, independently of its initial conditions. */
    public boolean matches(PolynomialRecurrences.Model model) {
        Objects.requireNonNull(model, "model");
        if (model.order() != 2) return false;
        long nonzeroTerms = model.coefficients().stream().filter(value -> value.signum() != 0).count();
        if (nonzeroTerms != terms.size()) return false;
        return terms.stream().allMatch(term -> model.coefficient(term.lag(), term.indexPower(), term.parameterPower())
                .equals(BigInteger.valueOf(term.multiplier())));
    }

    public enum Status { CONSISTENT, CONTRADICTED, NO_OBSERVATIONS, OUTSIDE_DOMAIN, LIMIT_REACHED }

    public record Forecast(int samplePosition, long index, BigInteger value) {}
    public record Check(Status status, long compared, List<Forecast> forecasts) {
        public Check { forecasts = List.copyOf(forecasts); }
    }

    /** Replay each sample independently, sharing the work allowance across this operator's checks. */
    public Check check(List<PolynomialRecurrences.Sample> series, PolynomialRecurrences.Limits limits) {
        var predictions = new ArrayList<Forecast>();
        long compared = 0;
        long remaining = limits.maximumWork();
        for (int s = 0; s < series.size(); s++) {
            var sample = series.get(s);
            if (sample.terms().isEmpty()) continue;
            if (sample.firstIndex() < 0) return new Check(Status.OUTSIDE_DOMAIN, compared, List.of());
            long forecastIndex = (long) sample.firstIndex() + sample.terms().size();
            // Generate from index zero through the forecast, charging the shared work allowance once per sample.
            long steps = forecastIndex + 1;
            if (steps > remaining || sample.parameter().abs().bitLength() > limits.maximumBits()) {
                return new Check(Status.LIMIT_REACHED, compared, List.of());
            }
            remaining -= steps;
            Check replay = replay(sample, s, forecastIndex, limits.maximumBits());
            compared += replay.compared();
            if (replay.status() != Status.CONSISTENT) return new Check(replay.status(), compared, List.of());
            predictions.addAll(replay.forecasts());
        }
        return new Check(compared == 0 ? Status.NO_OBSERVATIONS : Status.CONSISTENT, compared, predictions);
    }

    private Check replay(PolynomialRecurrences.Sample sample, int position, long forecastIndex, int maximumBits) {
        long compared = 0;
        BigInteger previous = BigInteger.ZERO;
        BigInteger current = initial;
        for (long index = 0; ; index++) {
            if (current.abs().bitLength() > maximumBits) return new Check(Status.LIMIT_REACHED, compared, List.of());
            if (index == forecastIndex) {
                return new Check(Status.CONSISTENT, compared, List.of(new Forecast(position, index, current)));
            }
            if (index >= sample.firstIndex()) {
                compared++;
                if (!current.equals(sample.terms().get((int) (index - sample.firstIndex())))) {
                    return new Check(Status.CONTRADICTED, compared, List.of());
                }
            }
            BigInteger next;
            try {
                next = successor(index, sample.parameter(), previous, current);
            } catch (ArithmeticException undefined) {
                return new Check(Status.OUTSIDE_DOMAIN, compared, List.of());
            }
            previous = current;
            current = next;
        }
    }
}
