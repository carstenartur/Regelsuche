package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

/** Encloses I(f(X);Y) in bits for a finite joint law P(X)P(Y|X). */
public final class FiniteInformation {
    private FiniteInformation() {}

    /** Row x of the channel gives the conditional distribution of Y for X=x. */
    public record Source(List<ExactRational> probabilities, List<List<ExactRational>> channel) {
        public Source {
            probabilities = List.copyOf(probabilities);
            channel = copyRows(channel);
            if (probabilities.isEmpty() || probabilities.size() != channel.size())
                throw new IllegalArgumentException("SOURCE_DIMENSION");
            int width = channel.getFirst().size();
            if (width == 0 || channel.stream().anyMatch(row -> row.size() != width))
                throw new IllegalArgumentException("CHANNEL_DIMENSION");
        }

        long cells() {
            return (long) probabilities.size() * (2L + channel.getFirst().size());
        }
    }

    /** values[x] is f(x). */
    public record Observation(List<Boolean> values) {
        public Observation { values = List.copyOf(values); }
    }

    public record Interval(ExactRational lower, ExactRational upper) {
        public Interval {
            if (lower.compareTo(upper) > 0) throw new IllegalArgumentException("REVERSED_INTERVAL");
        }
    }

    /** Rows of the joint table are indexed by false and true, in that order. */
    public record Evidence(Source source, Observation observation, int terms,
            List<List<ExactRational>> joint, Interval bits) {
        public Evidence {
            Objects.requireNonNull(source);
            Objects.requireNonNull(observation);
            Objects.requireNonNull(bits);
            requireTerms(terms);
            joint = copyRows(joint);
        }
    }

    public record Result(Optional<Evidence> evidence, String reason, long work) {}
    public enum Order { LEFT_GREATER, RIGHT_GREATER, UNDECIDED, UNAVAILABLE }
    public record Comparison(Order order, Optional<Evidence> left, Optional<Evidence> right,
            String reason, long work) {}

    /** terms controls the number of terms in each rational logarithm enclosure. */
    public static Result analyze(Source source, Observation observation, int terms,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var evidence = analyzeChecked(source, observation, terms, 0, work);
            return new Result(Optional.of(evidence), "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    /** Both analyses and independent checks share one ledger and deadline. */
    public static Comparison compare(Source source, Observation left, Observation right, int terms,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            long otherObservationCells = left == right ? 0 : right.values().size();
            var a = analyzeChecked(source, left, terms, otherObservationCells, work);
            long retained = (left == right ? 0 : left.values().size()) + jointCells(source) + 2;
            var b = analyzeChecked(source, right, terms, retained, work);
            Order order = Order.UNDECIDED;
            if (work.sub(a.bits().lower(), b.bits().upper()).signum() > 0) order = Order.LEFT_GREATER;
            else if (work.sub(b.bits().lower(), a.bits().upper()).signum() > 0) order = Order.RIGHT_GREATER;
            work.charge(0);
            String reason = order == Order.UNDECIDED ? "OVERLAPPING_INTERVALS" : "DISJOINT_INTERVALS";
            return new Comparison(order, Optional.of(a), Optional.of(b), reason, work.used());
        } catch (CertificateWork.Stop stop) {
            return new Comparison(Order.UNAVAILABLE, Optional.empty(), Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static Evidence analyzeChecked(Source source, Observation observation, int terms,
            long retained, CertificateWork work) {
        requireTerms(terms);
        long sourceCells = source.cells() + observation.values().size();
        // Both dense accumulation and the snapshotted evidence table can coexist.
        // Also reserve the Boolean marginal, certificate endpoints and working intervals.
        work.cells(retained + sourceCells + 2 * jointCells(source) + 4 + RationalLogBounds.INTERVAL_CELLS);
        validate(source, observation, work);
        var evidence = build(source, observation, terms, work);
        var check = FiniteInformationVerifier.check(source, observation, evidence, retained, work);
        if (!check.valid()) throw new IllegalStateException("INFORMATION_CERTIFICATE_REJECTED: " + check.reason());
        return evidence;
    }

    private static Evidence build(Source source, Observation observation, int terms, CertificateWork work) {
        int width = source.channel().getFirst().size();
        var joint = new ExactRational[2][width];
        for (var row : joint) Arrays.fill(row, ZERO);
        for (int x = 0; x < source.probabilities().size(); x++) {
            var row = joint[observation.values().get(x) ? 1 : 0];
            for (int y = 0; y < width; y++) {
                var mass = work.mul(source.probabilities().get(x), source.channel().get(x).get(y));
                row[y] = work.add(row[y], mass);
            }
        }
        ExactRational[] bitMass = {ZERO, ZERO};
        for (int b = 0; b < 2; b++) {
            for (var mass : joint[b]) bitMass[b] = work.add(bitMass[b], mass);
        }
        var log = new RationalLogBounds(terms, work);
        var total = new Interval(ZERO, ZERO);
        for (int y = 0; y < width; y++) {
            var outputMass = work.add(joint[0][y], joint[1][y]);
            for (int b = 0; b < 2; b++)
                total = log.addContribution(total, joint[b][y], bitMass[b], outputMass);
        }
        work.charge(jointCells(source));
        return new Evidence(source, observation, terms, List.of(List.of(joint[0]), List.of(joint[1])), total);
    }

    static void validate(Source source, Observation observation, CertificateWork work) {
        if (observation.values().size() != source.probabilities().size())
            throw new IllegalArgumentException("OBSERVATION_DIMENSION");
        validateProbabilityRow(source.probabilities(), work);
        for (var row : source.channel()) validateProbabilityRow(row, work);
    }

    private static void validateProbabilityRow(List<ExactRational> row, CertificateWork work) {
        var sum = ZERO;
        for (var mass : row) {
            if (work.check(mass).signum() < 0) throw new IllegalArgumentException("NEGATIVE_PROBABILITY");
            sum = work.add(sum, mass);
        }
        if (!sum.equals(ONE)) throw new IllegalArgumentException("PROBABILITIES_MUST_SUM_TO_ONE");
    }

    static long jointCells(Source source) {
        return 2L * source.channel().getFirst().size() + 2;
    }

    private static void requireTerms(int terms) {
        if (terms < 1) throw new IllegalArgumentException("NONPOSITIVE_LOG_TERMS");
    }

    private static List<List<ExactRational>> copyRows(List<List<ExactRational>> rows) {
        var copy = new ArrayList<List<ExactRational>>(rows.size());
        for (var row : rows) copy.add(List.copyOf(row));
        return List.copyOf(copy);
    }
}
