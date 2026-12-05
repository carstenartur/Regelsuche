package de.regelsuche.math.algorithms.editmetric;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.editmetric.EditMetricEmbedding.Certificate;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Searches the subsets of an ordered catalog for a smallest obstruction to a specified distortion bound. */
public final class EditObstructionSearch {
    private EditObstructionSearch() {}

    public enum Status { FOUND, ABSENT, UNAVAILABLE }

    /**
     * FOUND carries the strict obstruction and passing certificates for every subset one size smaller.
     * ABSENT carries one passing certificate for the complete catalog. Restriction preserves a distortion bound.
     */
    public record Evidence(Optional<Certificate> obstruction, List<Certificate> passing) {
        public Evidence {
            java.util.Objects.requireNonNull(obstruction);
            passing = List.copyOf(passing);
        }
    }

    public record Result(Status status, String reason, long subsetsSolved, long work, Optional<Evidence> evidence) {}

    public static Result smallest(List<String> words, ExactRational maximumDistortion, long maximumCandidates,
            IterationLimits limits, BooleanSupplier cancelled) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancelled);
        long solved = 0;
        try {
            var catalog = EditCatalog.read(words, work);
            if (work.check(maximumDistortion).compareTo(ExactRational.ONE) < 0) {
                throw new IllegalArgumentException("DISTORTION_BOUND_BELOW_ONE");
            }
            int n = catalog.words().size();
            List<Certificate> previous = List.of();
            long previousCells = 0;
            for (int size = 2; size <= n; size++) {
                var passing = new ArrayList<Certificate>();
                long currentCells = 0;
                int subset = (1 << size) - 1;
                while (subset < (1 << n)) {
                    long retained = previousCells + currentCells + 3L * n + 8;
                    if (solved == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                    var source = slice(catalog.words(), subset, work);
                    var search = EditMetricEmbedding.search(source, work.remainingLimits(retained), cancelled);
                    work.chargeCompleted(search.work());
                    work.charge(0);
                    if (search.certificate().isEmpty()) throw new CertificateWork.Stop(search.reason());
                    var proof = search.certificate().orElseThrow();
                    solved++;
                    long cells = 2L * (size + proof.cutWeights().size() + proof.lowerWeights().size()
                        + proof.upperWeights().size() + 8);
                    work.cells(retained + cells);
                    if (proof.distortion().compareTo(maximumDistortion) > 0) {
                        var evidence = new Evidence(Optional.of(proof), previous);
                        work.charge(0);
                        return new Result(Status.FOUND, "MINIMUM_CARDINALITY", solved, work.used(), Optional.of(evidence));
                    }
                    currentCells += cells;
                    passing.add(proof);
                    subset = nextMask(subset);
                }
                previous = passing;
                previousCells = currentCells;
            }
            var evidence = new Evidence(Optional.empty(), previous);
            work.charge(0);
            return new Result(Status.ABSENT, "CATALOG_WITHIN_BOUND", solved, work.used(), Optional.of(evidence));
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), solved, work.used(), Optional.empty());
        }
    }

    /** Next bit mask with the same number of set bits in increasing integer order. Catalogs have at most 20 points. */
    static int nextMask(int mask) {
        int lowest = Integer.lowestOneBit(mask);
        int carried = mask + lowest;
        return carried | ((carried ^ mask) >>> 2) / lowest;
    }

    static List<String> slice(List<String> words, int mask, CertificateWork work) {
        work.charge(words.size());
        var selected = new ArrayList<String>(Integer.bitCount(mask));
        for (int i = 0; i < words.size(); i++) if ((mask & (1 << i)) != 0) selected.add(words.get(i));
        return List.copyOf(selected);
    }
}
