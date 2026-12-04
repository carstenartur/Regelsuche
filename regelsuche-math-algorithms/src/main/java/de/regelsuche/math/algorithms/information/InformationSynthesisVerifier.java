package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Certificate;
import de.regelsuche.math.algorithms.information.InformationSynthesis.Request;
import de.regelsuche.math.algorithms.information.FiniteInformation.Evidence;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.function.BooleanSupplier;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

/** Independently checks truth-table coverage, every information interval and the claimed optimum bounds. */
public final class InformationSynthesisVerifier {
    private InformationSynthesisVerifier() {}

    public enum Status { VERIFIED, INVALID, UNAVAILABLE }
    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == Status.VERIFIED; }
    }

    public static Verification verify(Request request, Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(0);
            if (certificate == null) return invalid("MISSING_CERTIFICATE", work);
            long retained = retainedCells(request, certificate, work);
            if (!InformationSynthesisSupport.sameRequest(request, certificate.source(), work)) {
                return invalid("SOURCE_OR_CLASS_MISMATCH", work);
            }
            if (certificate.candidates().isEmpty() || certificate.bestIndex() < 0
                    || certificate.bestIndex() >= certificate.candidates().size()) {
                return invalid("EMPTY_OR_INVALID_INCUMBENT", work);
            }
            work.check(certificate.optimum().lower());
            work.check(certificate.optimum().upper());
            var ranking = verifyCandidates(request, certificate, retained, work);
            if (!matchesSummary(request, certificate, ranking, work)) {
                return invalid("OPTIMUM_OR_COMPLETENESS_MISMATCH", work);
            }
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        } catch (IllegalArgumentException invalid) {
            return invalid(invalid.getMessage(), work);
        }
    }

    /** Count the actual supplied tables before reading their entries or classifying malformed shapes. */
    private static long retainedCells(Request request, Certificate certificate, CertificateWork work) {
        var source = request.source();
        long retained = source.cells() + 4L * source.probabilities().size() + 24;
        if (request != certificate.source()) retained += certificate.source().source().cells();
        work.cells(retained + certificate.candidates().size());
        for (int index = 0; index < certificate.candidates().size(); index++) {
            work.charge(1);
            var candidate = certificate.candidates().get(index);
            retained += candidate.observation().values().size() + 10L + candidate.joint().size();
            work.cells(retained);
            for (int rowIndex = 0; rowIndex < candidate.joint().size(); rowIndex++) {
                work.charge(1);
                var row = candidate.joint().get(rowIndex);
                retained += row.size();
                work.cells(retained);
            }
            if (candidate.source() != source) {
                retained += candidate.source().cells();
                work.cells(retained);
            }
        }
        return retained;
    }

    private record Ranking(int best, ExactRational lower, ExactRational upper) {}

    private static Ranking verifyCandidates(Request request, Certificate certificate,
            long retained, CertificateWork work) {
        int best = 0;
        var lower = ZERO;
        var upper = ZERO;
        for (int rank = 0; rank < certificate.candidates().size(); rank++) {
            var candidate = certificate.candidates().get(rank);
            checkCanonicalTable(request, candidate, rank, work);
            var checked = FiniteInformationVerifier.check(request.source(), candidate.observation(), candidate, retained, work);
            if (!checked.valid()) throw new IllegalArgumentException(checked.reason());
            if (work.sub(candidate.bits().lower(), lower).signum() > 0) {
                best = rank;
                lower = candidate.bits().lower();
            }
            if (work.sub(candidate.bits().upper(), upper).signum() > 0) upper = candidate.bits().upper();
        }
        return new Ranking(best, lower, upper);
    }

    private static void checkCanonicalTable(Request request, Evidence candidate, int rank, CertificateWork work) {
        int size = request.source().probabilities().size();
        if (candidate.terms() != request.logarithmTerms() || candidate.observation().values().size() != size) {
            throw new IllegalArgumentException("CANDIDATE_SHAPE_OR_PRECISION");
        }
        // Rank decoding is separate from the search's mutable Boolean counter.
        var code = BigInteger.valueOf(rank);
        for (int input = 0; input < size; input++) {
            work.charge(1);
            boolean expected = input > 0 && code.testBit(input - 1);
            if (candidate.observation().values().get(input) != expected) {
                throw new IllegalArgumentException("NONCANONICAL_OR_MISSING_TRUTH_TABLE");
            }
        }
    }

    private static boolean matchesSummary(Request request, Certificate certificate, Ranking ranking, CertificateWork work) {
        int size = request.source().probabilities().size();
        // A Java list has at most Integer.MAX_VALUE elements. Larger classes cannot be complete here.
        long total = size <= 31 ? 1L << (size - 1) : Long.MAX_VALUE;
        if (certificate.candidates().size() > total) throw new IllegalArgumentException("TOO_MANY_TRUTH_TABLES");
        boolean complete = certificate.candidates().size() == total;
        var globalUpper = complete && ranking.upper().compareTo(ONE) < 0 ? ranking.upper() : ONE;
        boolean epsilon = work.sub(globalUpper, ranking.lower()).compareTo(request.epsilon()) <= 0;
        boolean strict = strictlyGreater(certificate, ranking, complete, work);
        return certificate.bestIndex() == ranking.best() && certificate.optimum().lower().equals(ranking.lower())
            && certificate.optimum().upper().equals(globalUpper) && certificate.classComplete() == complete
            && certificate.epsilonOptimal() == epsilon && certificate.strictlyBestModuloComplement() == strict;
    }

    private static boolean strictlyGreater(Certificate certificate, Ranking ranking, boolean complete, CertificateWork work) {
        boolean strict = complete;
        for (int rank = 0; rank < certificate.candidates().size(); rank++) {
            if (rank != ranking.best() && work.sub(ranking.lower(), certificate.candidates().get(rank).bits().upper()).signum() <= 0) {
                strict = false;
            }
        }
        return strict;
    }

    private static Verification invalid(String reason, CertificateWork work) {
        return new Verification(Status.INVALID, reason, work.used());
    }
}
