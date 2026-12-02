package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.information.FiniteInformation.Evidence;
import de.regelsuche.math.algorithms.information.FiniteInformation.Interval;
import de.regelsuche.math.algorithms.information.FiniteInformation.Observation;
import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.function.BooleanSupplier;
import static de.regelsuche.scalar.ExactRational.ZERO;

/** Rebuilds each joint column and both marginals from the original law and truth table. */
public final class FiniteInformationVerifier {
    private FiniteInformationVerifier() {}

    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(Source source, Observation observation, Evidence evidence,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            return check(source, observation, evidence, 0, work);
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        } catch (IllegalArgumentException invalid) {
            return invalid(invalid.getMessage(), work);
        }
    }

    static Verification check(Source source, Observation observation, Evidence evidence,
            long retained, CertificateWork work) {
        work.charge(0);
        if (evidence == null) return invalid("MISSING_EVIDENCE", work);
        int width = source.channel().getFirst().size();
        if (evidence.joint().size() != 2 || evidence.joint().getFirst().size() != width
                || evidence.joint().getLast().size() != width) return invalid("JOINT_DIMENSION", work);
        long cells = retained + source.cells() + observation.values().size() + FiniteInformation.jointCells(source) + 2;
        if (source != evidence.source()) cells += evidence.source().cells();
        if (observation != evidence.observation()) cells += evidence.observation().values().size();
        // Both two-entry working arrays are live during the interval computation.
        work.cells(cells + 4 + RationalLogBounds.INTERVAL_CELLS);
        if (!sameSource(source, evidence.source(), work)) return invalid("SOURCE_MISMATCH", work);
        if (!sameObservation(observation, evidence.observation(), work)) return invalid("OBSERVATION_MISMATCH", work);
        FiniteInformation.validate(source, observation, work);
        work.check(evidence.bits().lower());
        work.check(evidence.bits().upper());

        ExactRational[] bitMass = {ZERO, ZERO};
        for (int x = 0; x < source.probabilities().size(); x++) {
            int b = observation.values().get(x) ? 1 : 0;
            bitMass[b] = work.add(bitMass[b], source.probabilities().get(x));
        }

        var log = new RationalLogBounds(evidence.terms(), work);
        var total = new Interval(ZERO, ZERO);
        for (int y = 0; y < width; y++) {
            ExactRational[] column = {ZERO, ZERO};
            var outputMass = ZERO;
            for (int x = 0; x < source.probabilities().size(); x++) {
                int b = observation.values().get(x) ? 1 : 0;
                var mass = work.mul(source.probabilities().get(x), source.channel().get(x).get(y));
                outputMass = work.add(outputMass, mass);
                column[b] = work.add(column[b], mass);
            }
            for (int b = 0; b < 2; b++) {
                if (!column[b].equals(work.check(evidence.joint().get(b).get(y))))
                    return invalid("JOINT_MISMATCH", work);
                total = log.addContribution(total, column[b], bitMass[b], outputMass);
            }
        }
        if (!total.equals(evidence.bits())) return invalid("INFORMATION_INTERVAL_MISMATCH", work);
        work.charge(0);
        return new Verification(Status.VERIFIED, "VERIFIED", work.used());
    }

    private static boolean sameSource(Source source, Source supplied, CertificateWork work) {
        if (source == supplied) return true;
        if (!sameRow(source.probabilities(), supplied.probabilities(), work)) return false;
        for (int x = 0; x < source.channel().size(); x++) {
            if (!sameRow(source.channel().get(x), supplied.channel().get(x), work)) return false;
        }
        return true;
    }

    private static boolean sameRow(List<ExactRational> a, List<ExactRational> b, CertificateWork work) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!work.check(a.get(i)).equals(work.check(b.get(i)))) return false;
        }
        return true;
    }

    private static boolean sameObservation(Observation a, Observation b, CertificateWork work) {
        if (a == b) return true;
        if (a.values().size() != b.values().size()) return false;
        for (int x = 0; x < a.values().size(); x++) {
            work.charge(1);
            if (!a.values().get(x).equals(b.values().get(x))) return false;
        }
        return true;
    }

    private static Verification invalid(String reason, CertificateWork work) {
        return new Verification(Status.INVALID, reason, work.used());
    }
}
