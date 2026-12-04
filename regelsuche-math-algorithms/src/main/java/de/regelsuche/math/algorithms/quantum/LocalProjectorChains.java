package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Searches exact finite-size projector criteria and derives positive-spectrum bounds for every large ring. */
public final class LocalProjectorChains {
    private LocalProjectorChains() {}
    /** Every edge coupling may vary independently in [lowerCoupling,upperCoupling]. */
    public record Source(int onSiteDimension, List<List<ExactRational>> localProjector,
                         ExactRational lowerCoupling, ExactRational upperCoupling) {
        public Source {
            Objects.requireNonNull(localProjector); Objects.requireNonNull(lowerCoupling); Objects.requireNonNull(upperCoupling);
            if (onSiteDimension < 2 || (long) onSiteDimension * onSiteDimension != localProjector.size()
                    || lowerCoupling.signum() <= 0 || lowerCoupling.compareTo(upperCoupling) > 0)
                throw new IllegalArgumentException("INVALID_CHAIN_SOURCE");
            for (var row : localProjector) if (row.size() != localProjector.size()) throw new IllegalArgumentException("LOCAL_MATRIX_SHAPE");
            localProjector = QuantumMatrices.copy(localProjector);
        }
    }
    /** Does not assert a nonzero ground space; that needs a separately checked state witness. */
    public record Certificate(Source source, int clusterSites, FiniteSpectralGap.Certificate localGap,
                              ExactRational uniformGap, int minimumLength) {
        public Certificate { Objects.requireNonNull(source); Objects.requireNonNull(localGap); Objects.requireNonNull(uniformGap); }
    }
    public record Result(Optional<Certificate> certificate, boolean complete, String reason, long work, int candidatesChecked) {}

    public static Result search(Source source, List<Integer> clusterSizes, List<ExactRational> candidateGaps,
            int maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source); Objects.requireNonNull(clusterSizes); Objects.requireNonNull(candidateGaps);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        int checked = 0;
        Certificate best = null;
        try {
            long sourceCells = QuantumMatrices.cells(source.localProjector().size()) + 8;
            long inputs = sourceCells + 3L * (clusterSizes.size() + candidateGaps.size());
            work.cells(inputs);
            work.charge(inputs);
            var sizes = List.copyOf(clusterSizes); var gaps = List.copyOf(candidateGaps);
            QuantumMatrices.validateProjector(source, work);
            for (int sites : sizes) {
                if (sites < 3) throw new IllegalArgumentException("CLUSTER_TOO_SHORT");
                for (var gap : gaps) {
                    work.charge(1); work.check(gap);
                    if (gap.signum() <= 0) throw new IllegalArgumentException("NONPOSITIVE_LOCAL_GAP");
                    if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                    checked++;
                    var numerator = work.sub(work.mul(integer(sites - 1L), gap), ONE);
                    if (numerator.signum() <= 0) continue;
                    long retained = inputs + (best == null ? 0 : certificateCells(best));
                    int n = QuantumMatrices.dimension(source.onSiteDimension(), sites, retained, work);
                    var matrix = cluster(source, sites, n, work);
                    var finite = FiniteSpectralGap.certify(new FiniteSpectralGap.Problem(matrix, gap),
                        work.remainingLimits(retained + 3L * QuantumMatrices.cells(n)), cancellation);
                    work.chargeCompleted(finite.work());
                    if (finite.status() == FiniteSpectralGap.Status.UNAVAILABLE) throw new CertificateWork.Stop(finite.reason());
                    if (finite.certificate().isEmpty()) continue;
                    var uniform = work.mul(source.lowerCoupling(), work.div(numerator, integer(sites - 2L)));
                    var certificate = new Certificate(source, sites, finite.certificate().orElseThrow(), uniform, 2 * sites - 1);
                    var verified = LocalProjectorChainVerifier.verify(source, certificate,
                        work.remainingLimits(retained + 6L * QuantumMatrices.cells(n)), cancellation);
                    work.chargeCompleted(verified.work());
                    if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
                    if (best == null || uniform.compareTo(best.uniformGap()) > 0) best = certificate;
                }
            }
            work.charge(0);
            return new Result(Optional.ofNullable(best), true, "COMPLETE_FINITE_CRITERION_SEARCH", work.used(), checked);
        } catch (CertificateWork.Stop stop) { return new Result(Optional.ofNullable(best), false, stop.getMessage(), work.used(), checked); }
    }
    static long certificateCells(Certificate certificate) {
        int n = certificate.localGap().source().matrix().size();
        return 3L * QuantumMatrices.cells(n) + 2L * n + QuantumMatrices.cells(certificate.source().localProjector().size()) + 16;
    }
    private static List<List<ExactRational>> cluster(Source source, int sites, int n, CertificateWork work) {
        var matrix = QuantumMatrices.zero(n, work);
        int d = source.onSiteDimension();
        int suffix = n / (d * d);
        for (int bond = 0; bond < sites - 1; bond++) {
            int prefixCount = n / (d * d * suffix);
            for (int prefix = 0; prefix < prefixCount; prefix++) for (int rest = 0; rest < suffix; rest++)
                for (int a = 0; a < d * d; a++) for (int b = 0; b < d * d; b++) {
                    int row = (prefix * d * d + a) * suffix + rest;
                    int col = (prefix * d * d + b) * suffix + rest;
                    matrix[row][col] = work.add(matrix[row][col], source.localProjector().get(a).get(b));
                }
            suffix /= d;
        }
        return QuantumMatrices.freeze(matrix, work);
    }
}
