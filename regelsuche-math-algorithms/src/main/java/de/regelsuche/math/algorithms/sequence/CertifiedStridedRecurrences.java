package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Certifies a monic linear recurrence against a quadratic lag equation by induction. */
public final class CertifiedStridedRecurrences {
    private CertifiedStridedRecurrences() {}

    public record Certificate(int stride, List<BigInteger> weights, List<BigInteger> initial,
                              int stateDimension, int residualsChecked, List<BigInteger> lastDifferenceRow) {
        public Certificate {
            weights = List.copyOf(weights);
            initial = List.copyOf(initial);
            lastDifferenceRow = List.copyOf(lastDifferenceRow);
        }
        public String lodaProgram(int firstIndex) { return StridedRecurrenceExport.export(this, firstIndex); }
    }

    static Optional<Certificate> discover(SparseLagRecurrences.Relation implicit, List<BigInteger> observations,
                                           SequenceGenerators.Limits limits) {
        if (!positiveDivisor(implicit)) return Optional.empty();
        var budget = new GeneratorBudget(limits);
        var work = new RecurrenceWork(budget, limits.maximumBits());
        try {
            for (int stride = 2; stride <= 6; stride++) {
                for (int order = 2; order <= 4; order++) {
                    if (observations.size() < stride * order + order + 5) continue;
                    var weights = fit(observations, stride, order, work);
                    if (weights.isEmpty()) continue;
                    var proof = prove(implicit, observations, stride, weights, budget, work);
                    if (proof.isPresent()) return proof;
                }
            }
        } catch (GeneratorBudget.LimitReached | RecurrenceWork.LimitReached exhausted) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static List<BigInteger> fit(List<BigInteger> observed, int stride, int order, RecurrenceWork work) {
        var kernel = new IntegerRowKernel(order + 1, work);
        for (int n = stride * order; n < observed.size() && !kernel.fullRank(); n++) {
            var row = new BigInteger[order + 1];
            for (int j = 0; j <= order; j++) row[j] = observed.get(n - (order - j)*stride);
            kernel.append(row);
        }
        var direction = kernel.uniqueDirection();
        if (direction == null || !direction[order].abs().equals(BigInteger.ONE) || direction[0].signum() == 0) return List.of();
        var weights = new ArrayList<BigInteger>(order);
        for (int i = 0; i < order; i++) weights.add(work.multiply(direction[i], direction[order].negate()));
        return List.copyOf(weights);
    }

    // With all lags strictly positive, like-signed target coefficients give a nonzero divisor.
    private static boolean positiveDivisor(SparseLagRecurrences.Relation relation) {
        int sign = 0;
        for (int i = 0; i < relation.monomials().size(); i++) {
            var term = relation.monomials().get(i);
            if (term.left() == -1 || term.right() == -1 || term.degreeInUnknown() == 2) return false;
            if (term.degreeInUnknown() == 1) {
                int current = relation.coefficients().get(i).signum();
                if (current == 0 || sign != 0 && current != sign) return false;
                sign = current;
            }
        }
        return sign != 0;
    }

    private static Optional<Certificate> prove(SparseLagRecurrences.Relation relation, List<BigInteger> observed,
                                               int stride, List<BigInteger> weights, GeneratorBudget budget, RecurrenceWork work) {
        int order = weights.size();
        int width = stride * order;
        var seeds = observed.subList(0, width);
        var lastRow = differenceRow(weights, work);
        if (lastRow.stream().anyMatch(value -> value.signum() < 0)) return Optional.empty();
        for (int residue = 0; residue < stride; residue++) {
            var levels = new ArrayList<BigInteger>(order);
            for (int j = 0; j < order; j++) levels.add(seeds.get(residue + stride*j));
            if (levels.getFirst().signum() <= 0) return Optional.empty();
            while (levels.size() > 1) {
                levels = differences(levels, work);
                if (levels.getFirst().signum() < 0) return Optional.empty();
            }
        }
        // Products and linear terms evolve by a fixed linear map. Cayley-Hamilton bounds the zero test.
        int dimension = Math.max(width, relation.order() + 1);
        int lifted = 1 + dimension + dimension * (dimension + 1)/2;
        int end = dimension - 1 + lifted;
        var sequence = new ArrayList<>(seeds);
        for (int n = 0; n < Math.max(observed.size(), end); n++) {
            if (n >= width) {
                var next = BigInteger.ZERO;
                for (int i = 0; i < order; i++) next = work.add(next, work.multiply(weights.get(i), sequence.get(n - width + i*stride)));
                sequence.add(next);
            }
            if (n < observed.size() && !observed.get(n).equals(sequence.get(n))) return Optional.empty();
            if (n >= relation.order() && n < end) {
                var residual = BigInteger.ZERO;
                for (int i = 0; i < relation.monomials().size(); i++) {
                    var term = relation.monomials().get(i).value(n, sequence, n, budget);
                    residual = work.add(residual, work.multiply(relation.coefficients().get(i), term));
                }
                if (residual.signum() != 0) return Optional.empty();
            }
        }
        return Optional.of(new Certificate(stride, weights, seeds, dimension, end - relation.order(), lastRow));
    }

    // Each column is one Newton-basis unit vector after the update. Earlier rows equal e_j + e_(j+1).
    private static List<BigInteger> differenceRow(List<BigInteger> weights, RecurrenceWork work) {
        int order = weights.size();
        var last = new ArrayList<BigInteger>(order);
        for (int column = 0; column < order; column++) {
            var state = new BigInteger[order];
            Arrays.fill(state, BigInteger.ZERO);
            state[column] = BigInteger.ONE;
            var shifted = new ArrayList<BigInteger>(order);
            var next = BigInteger.ZERO;
            for (int i = 0; i < order; i++) {
                next = work.add(next, work.multiply(weights.get(i), state[0]));
                if (i != 0) shifted.add(state[0]);
                for (int j = 0; j + 1 < order; j++) state[j] = work.add(state[j], state[j+1]);
            }
            shifted.add(next);
            while (shifted.size() > 1) shifted = differences(shifted, work);
            last.add(shifted.getFirst());
        }
        return List.copyOf(last);
    }

    private static ArrayList<BigInteger> differences(List<BigInteger> values, RecurrenceWork work) {
        var result = new ArrayList<BigInteger>(values.size() - 1);
        for (int i = 1; i < values.size(); i++) result.add(work.add(values.get(i), values.get(i-1).negate()));
        return result;
    }
}
