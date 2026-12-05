package de.regelsuche.math.algorithms.editmetric;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.editmetric.EditMetricEmbedding.Certificate;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.scalar.ExactRational;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Checks the cut metric and its lower bound against the requested source without an LP or simplex replay. */
public final class EditMetricVerifier {
    private EditMetricVerifier() {}

    public record Verification(Status status, String reason, long work, Optional<EditMetricIndex> index) {}

    public static Verification verify(List<String> words, Certificate proof, IterationLimits limits,
            BooleanSupplier cancelled) {
        var work = new CertificateWork(limits, cancelled);
        try {
            var catalog = EditCatalog.read(words, work);
            String failure = inspect(catalog, proof, work);
            if (failure != null) return new Verification(Status.INVALID, failure, work.used(), Optional.empty());
            var index = new EditMetricIndex(proof, work);
            work.charge(0);
            return new Verification(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(index));
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    static String inspect(EditCatalog catalog, Certificate proof, CertificateWork work) {
        if (proof == null) return "MISSING_CERTIFICATE";
        var words = catalog.words();
        if (words.size() != proof.words().size()) return "SOURCE_MISMATCH";
        for (int i = 0; i < words.size(); i++) {
            work.charge(words.get(i).length() + 1L);
            if (!words.get(i).equals(proof.words().get(i))) return "SOURCE_MISMATCH";
        }
        if (proof.cutWeights().size() != catalog.cuts() || proof.lowerWeights().size() != catalog.pairs()
                || proof.upperWeights().size() != catalog.pairs()) return "WRONG_DIMENSION";
        if (work.check(proof.distortion()).compareTo(ONE) < 0) return "INVALID_DISTORTION";
        long retained = 4L * catalog.cuts() + 2L * catalog.pairs() + 2L * words.size() + 6;
        work.cells(retained);
        for (var weight : proof.cutWeights()) if (work.check(weight).signum() < 0) return "NEGATIVE_CUT";
        return checkPairs(catalog, proof, retained, work);
    }

    private static String checkPairs(EditCatalog catalog, Certificate proof, long retained, CertificateWork work) {
        var cutLowerExcess = new ExactRational[catalog.cuts()];
        Arrays.fill(cutLowerExcess, ZERO);
        var objective = ZERO;
        var normalization = ZERO;
        int pair = 0;
        for (int i = 0; i < catalog.words().size(); i++) {
            for (int j = i + 1; j < catalog.words().size(); j++) {
                var d = ExactRational.integer(EditCatalog.distance(catalog.words().get(i),
                    catalog.words().get(j), retained, work));
                var lower = work.check(proof.lowerWeights().get(pair));
                var upper = work.check(proof.upperWeights().get(pair++));
                if (lower.signum() < 0 || upper.signum() < 0) return "NEGATIVE_DUAL";
                var embedded = accumulateCuts(i, j, proof, work.sub(lower, upper), cutLowerExcess, work);
                if (embedded.compareTo(d) < 0 || embedded.compareTo(work.mul(d, proof.distortion())) > 0) {
                    return "DISTANCE_BOUNDS";
                }
                objective = work.add(objective, work.mul(d, lower));
                normalization = work.add(normalization, work.mul(d, upper));
            }
        }
        if (!ONE.equals(normalization) || !objective.equals(proof.distortion())) return "DUAL_GAP";
        for (var excess : cutLowerExcess) if (work.check(excess).signum() > 0) return "DUAL_CUT";
        return null;
    }

    private static ExactRational accumulateCuts(int i, int j, Certificate proof, ExactRational excess,
            ExactRational[] cutLowerExcess, CertificateWork work) {
        var distance = ZERO;
        for (int mask = 1; mask <= cutLowerExcess.length; mask++) {
            work.charge(1);
            if (EditCatalog.separates(mask, i, j)) {
                distance = work.add(distance, proof.cutWeights().get(mask - 1));
                cutLowerExcess[mask - 1] = work.add(cutLowerExcess[mask - 1], excess);
            }
        }
        return distance;
    }
}
