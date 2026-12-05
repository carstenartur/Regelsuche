package de.regelsuche.math.algorithms.editmetric;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.editmetric.EditMetricEmbedding.Certificate;
import de.regelsuche.math.algorithms.editmetric.EditObstructionSearch.Evidence;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Checks global minimum cardinality by the hereditary upper bound, using only LP-free certificate checks. */
public final class EditObstructionVerifier {
    private EditObstructionVerifier() {}

    public record Verification(Status status, String reason, long work) {}

    public static Verification verify(List<String> words, ExactRational bound, Evidence evidence,
            IterationLimits limits, BooleanSupplier cancelled) {
        var work = new CertificateWork(limits, cancelled);
        try {
            var catalog = EditCatalog.read(words, work);
            if (work.check(bound).compareTo(ExactRational.ONE) < 0) throw new IllegalArgumentException("DISTORTION_BOUND_BELOW_ONE");
            String failure = inspect(catalog.words(), bound, evidence, work, cancelled);
            work.charge(0);
            return failure == null ? new Verification(Status.VERIFIED, "VERIFIED", work.used())
                : new Verification(Status.INVALID, failure, work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(Status.UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    private static String inspect(List<String> words, ExactRational bound, Evidence proof,
            CertificateWork work, BooleanSupplier cancelled) {
        if (proof == null) return "MISSING_CERTIFICATE";
        work.cells(proof.passing().size());
        long retained = 3L * words.size() + 8;
        for (var item : proof.passing()) {
            work.charge(1);
            retained += cells(item);
            work.cells(retained);
        }
        if (proof.obstruction().isEmpty()) {
            if (proof.passing().size() != 1) return "MISSING_FULL_CATALOG";
            return passing(words, bound, proof.passing().getFirst(), retained, work, cancelled);
        }
        var found = proof.obstruction().orElseThrow();
        retained += cells(found);
        work.cells(retained);
        int k = found.words().size();
        if (k < 2 || k > words.size()) return "INVALID_OBSTRUCTION_SIZE";
        int mask = 0;
        for (String word : found.words()) {
            work.charge((word.length() + 1L) * words.size());
            int index = words.indexOf(word);
            if (index < 0) return "UNKNOWN_WORD";
            mask |= 1 << index;
        }
        if (Integer.bitCount(mask) != k) return "DUPLICATE_OBSTRUCTION_WORD";
        String failure = replay(EditObstructionSearch.slice(words, mask, work), found, retained, work, cancelled);
        if (failure != null) return failure;
        if (found.distortion().compareTo(bound) <= 0) return "NOT_STRICTLY_ABOVE_BOUND";
        int index = 0;
        if (k > 2) {
            // This independent enumeration does not use the search's fixed-weight successor.
            for (int smaller = 1; smaller < (1 << words.size()); smaller++) {
                work.charge(1);
                if (Integer.bitCount(smaller) != k - 1) continue;
                if (index >= proof.passing().size()) return "MISSING_SMALLER_SUBSET";
                var source = EditObstructionSearch.slice(words, smaller, work);
                failure = passing(source, bound, proof.passing().get(index++), retained, work, cancelled);
                if (failure != null) return failure;
            }
        }
        return index == proof.passing().size() ? null : "EXTRA_SMALLER_SUBSET";
    }

    private static long cells(Certificate c) {
        return 2L * (8L + c.words().size() + c.cutWeights().size() + c.lowerWeights().size() + c.upperWeights().size());
    }

    private static String passing(List<String> words, ExactRational bound, Certificate proof, long retained,
            CertificateWork work, BooleanSupplier cancelled) {
        String failure = replay(words, proof, retained, work, cancelled);
        if (failure != null) return failure;
        return proof.distortion().compareTo(bound) <= 0 ? null : "SMALLER_SUBSET_FAILS_BOUND";
    }

    private static String replay(List<String> words, Certificate proof, long retained, CertificateWork work,
            BooleanSupplier cancelled) {
        var checked = EditMetricVerifier.verify(words, proof, work.remainingLimits(retained), cancelled);
        work.chargeCompleted(checked.work());
        work.charge(0);
        if (checked.status() == Status.UNAVAILABLE) throw new CertificateWork.Stop(checked.reason());
        return checked.status() == Status.VERIFIED ? null : checked.reason();
    }
}
