package de.regelsuche.math.algorithms.editmetric;

import static de.regelsuche.scalar.ExactRational.NEGATIVE_ONE;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Optimal;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates.Problem;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch;
import de.regelsuche.math.algorithms.linalg.LinearProgramVerifier.Status;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Minimum noncontractive Manhattan distortion on a finite ordered catalog of distinct strings. */
public final class EditMetricEmbedding {
    private EditMetricEmbedding() {}

    /**
     * Coordinate mask m has weight cutWeights[m-1], with the last catalog point outside every cut.
     * The lower and upper dual weights use lexicographic order of point-index pairs (i,j), i less than j.
     */
    public record Certificate(List<String> words, List<ExactRational> cutWeights, ExactRational distortion,
            List<ExactRational> lowerWeights, List<ExactRational> upperWeights) {
        public Certificate {
            words = List.copyOf(words);
            cutWeights = List.copyOf(cutWeights);
            Objects.requireNonNull(distortion);
            lowerWeights = List.copyOf(lowerWeights);
            upperWeights = List.copyOf(upperWeights);
        }
    }

    public record Result(Status status, String reason, long work, Optional<Certificate> certificate) {}

    public static Result search(List<String> words, IterationLimits limits, BooleanSupplier cancelled) {
        var work = new CertificateWork(limits, cancelled);
        try {
            var catalog = EditCatalog.read(words, work);
            var proof = solve(catalog, work, cancelled);
            String failure = EditMetricVerifier.inspect(catalog, proof, work);
            if (failure != null) throw new CertificateWork.Stop("OUTPUT_" + failure);
            work.charge(0);
            return new Result(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(proof));
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    private static Certificate solve(EditCatalog catalog, CertificateWork work, BooleanSupplier cancelled) {
        var problem = model(catalog, work);
        var result = LinearProgramSearch.search(problem, work.remainingLimits(catalog.words().size()), cancelled);
        work.chargeCompleted(result.work());
        work.charge(0);
        if (result.certificate().isEmpty()) throw new CertificateWork.Stop(result.reason());
        if (!(result.certificate().orElseThrow() instanceof Optimal optimum)) {
            throw new CertificateWork.Stop("EXPECTED_BOUNDED_FEASIBLE_MODEL");
        }
        int cuts = catalog.cuts();
        int pairs = catalog.pairs();
        work.charge(cuts + pairs * 2L + 1);
        return new Certificate(catalog.words(), optimum.x().subList(0, cuts), optimum.x().get(cuts),
            optimum.y().subList(0, pairs), optimum.y().subList(pairs, 2 * pairs));
    }

    private static Problem model(EditCatalog catalog, CertificateWork work) {
        int width = catalog.cuts() + 1;
        int pairs = catalog.pairs();
        int rows = 2 * pairs + catalog.cuts();
        long retained = 2L * (rows + 1) * (width + 4L) + catalog.words().size();
        work.cells(retained);
        work.charge(retained);
        var matrix = new ExactRational[rows][width];
        var bounds = new ExactRational[rows];
        int pair = 0;
        for (int i = 0; i < catalog.words().size(); i++) {
            for (int j = i + 1; j < catalog.words().size(); j++) {
                var d = ExactRational.integer(EditCatalog.distance(catalog.words().get(i),
                    catalog.words().get(j), retained, work));
                pairRows(matrix[pair], matrix[pairs + pair], i, j, d);
                bounds[pair] = d.negate();
                bounds[pairs + pair] = ZERO;
                pair++;
            }
        }
        // LP variables are unrestricted. Each cut coordinate represents a nonnegative length.
        for (int cut = 0; cut < catalog.cuts(); cut++) {
            var row = matrix[2 * pairs + cut];
            Arrays.fill(row, ZERO);
            row[cut] = NEGATIVE_ONE;
            bounds[2 * pairs + cut] = ZERO;
        }
        var objective = new ExactRational[width];
        Arrays.fill(objective, ZERO);
        objective[width - 1] = NEGATIVE_ONE;
        var coefficients = new ArrayList<List<ExactRational>>(rows);
        for (var row : matrix) coefficients.add(Arrays.asList(row));
        return new Problem(coefficients, Arrays.asList(bounds), Arrays.asList(objective));
    }

    private static void pairRows(ExactRational[] lower, ExactRational[] upper, int i, int j, ExactRational d) {
        int cuts = lower.length - 1;
        for (int mask = 1; mask <= cuts; mask++) {
            boolean separates = EditCatalog.separates(mask, i, j);
            lower[mask - 1] = separates ? NEGATIVE_ONE : ZERO;
            upper[mask - 1] = separates ? ONE : ZERO;
        }
        lower[cuts] = ZERO;
        upper[cuts] = d.negate();
    }
}
