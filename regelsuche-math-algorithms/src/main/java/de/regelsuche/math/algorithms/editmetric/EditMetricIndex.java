package de.regelsuche.math.algorithms.editmetric;

import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.editmetric.EditMetricEmbedding.Certificate;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** A verified finite index returning exact closed edit balls, with full edit scans for external queries. */
public final class EditMetricIndex {
    private record Cut(int mask, ExactRational weight) {}

    public record Matches(List<String> words, int acceptedByBound, int rejectedByBound, int exactComparisons) {
        public Matches { words = List.copyOf(words); }
    }

    public record Query(Status status, String reason, long work, Optional<Matches> matches) {}

    private final List<String> words;
    private final List<Cut> cuts;
    private final ExactRational distortion;

    EditMetricIndex(Certificate proof, CertificateWork work) {
        words = proof.words();
        distortion = proof.distortion();
        var nonzero = new ArrayList<Cut>();
        for (int i = 0; i < proof.cutWeights().size(); i++) {
            var weight = work.check(proof.cutWeights().get(i));
            if (!weight.isZero()) nonzero.add(new Cut(i + 1, weight));
        }
        cuts = List.copyOf(nonzero);
    }

    public Query within(String query, int radius, IterationLimits limits, BooleanSupplier cancelled) {
        Objects.requireNonNull(query);
        if (radius < 0) throw new IllegalArgumentException("NEGATIVE_RADIUS");
        var work = new CertificateWork(limits, cancelled);
        try {
            var matches = scan(query, radius, work);
            work.charge(0);
            return new Query(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(matches));
        } catch (CertificateWork.Stop stop) {
            return new Query(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    private Matches scan(String query, int radius, CertificateWork work) {
        long retained = 4L * cuts.size() + 3L * words.size() + 8;
        work.cells(retained);
        work.charge((query.length() + 1L) * words.size());
        int source = words.indexOf(query);
        var acceptBelow = ExactRational.integer(radius + 1L);
        var rejectAbove = work.mul(distortion, ExactRational.integer(radius));
        var hits = new ArrayList<String>();
        int accepted = 0;
        int rejected = 0;
        int exact = 0;
        for (int i = 0; i < words.size(); i++) {
            if (source >= 0) {
                var distance = cutDistance(source, i, work);
                // Edit distance is integral and lies in [distance / distortion, distance].
                if (distance.compareTo(acceptBelow) < 0) {
                    hits.add(words.get(i));
                    accepted++;
                    continue;
                }
                if (distance.compareTo(rejectAbove) > 0) {
                    rejected++;
                    continue;
                }
            }
            exact++;
            if (EditCatalog.distance(query, words.get(i), retained, work) <= radius) hits.add(words.get(i));
        }
        return new Matches(hits, accepted, rejected, exact);
    }

    private ExactRational cutDistance(int left, int right, CertificateWork work) {
        var distance = ZERO;
        for (Cut cut : cuts) {
            work.charge(1);
            if (EditCatalog.separates(cut.mask(), left, right)) distance = work.add(distance, cut.weight());
        }
        return distance;
    }
}
