package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGap;
import de.regelsuche.math.algorithms.positivity.FiniteSpectralGapVerifier;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Checks the local matrix, exact gap factors and the symbolic counting proof for all ring lengths. */
public final class LocalProjectorChainVerifier {
    private LocalProjectorChainVerifier() {}
    public record Verification(boolean valid, String reason, long work) {}

    public static Verification verify(LocalProjectorChains.Source source, LocalProjectorChains.Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(2L * QuantumMatrices.cells(source.localProjector().size()) + 32);
            QuantumMatrices.validateProjector(source, work);
            if (certificate == null || !source.equals(certificate.source())) return result(false, "SOURCE_MISMATCH", work);
            int sites = certificate.clusterSites();
            if (sites < 3 || certificate.minimumLength() < 2L * sites - 1) return result(false, "INVALID_LENGTH_QUANTIFIER", work);
            long retained = LocalProjectorChains.certificateCells(certificate) + QuantumMatrices.cells(source.localProjector().size()) + 32;
            int n = QuantumMatrices.dimension(source.onSiteDimension(), sites, retained, work);
            if (certificate.localGap().source().matrix().size() != n) return result(false, "CLUSTER_DIMENSION", work);
            var matrix = QuantumMatrices.zero(n, work);
            // Independent entry-wise reconstruction using equality of every untouched digit.
            for (int row = 0; row < n; row++) for (int column = 0; column < n; column++)
                matrix[row][column] = clusterEntry(source, sites, row, column, work);
            var finite = new FiniteSpectralGap.Problem(QuantumMatrices.freeze(matrix, work), certificate.localGap().source().gap());
            var checked = FiniteSpectralGapVerifier.verify(finite, certificate.localGap(),
                work.remainingLimits(retained + 3L * QuantumMatrices.cells(n)), cancellation);
            work.chargeCompleted(checked.work());
            if (!checked.valid()) return result(false, "LOCAL_" + checked.reason(), work);
            var numerator = work.sub(work.mul(integer(sites - 1L), finite.gap()), ONE);
            var gap = work.check(certificate.uniformGap());
            if (numerator.signum() <= 0 || gap.signum() <= 0
                    || work.mul(gap, integer(sites - 2L)).compareTo(work.mul(source.lowerCoupling(), numerator)) > 0)
                return result(false, "INVALID_UNIFORM_BOUND", work);
            /* With l=sites-1 and N>=2l+1, the sum A of squared length-l translated bond sums satisfies
             * l*gamma*H <= A <= (l-1)*H^2+H. Adjacent anticommutators cancel in the upper inequality;
             * all remaining terms are nonnegative products of disjoint projectors. Thus H^2>=Delta*H.
             * Positive edge couplings preserve ker(H) and H_weighted>=lowerCoupling*H. */
            return result(true, "VERIFIED_ALL_RING_LENGTHS_AND_COUPLINGS", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }
    private static de.regelsuche.scalar.ExactRational clusterEntry(LocalProjectorChains.Source source,
            int sites, int row, int column, CertificateWork work) {
        var result = ZERO;
        for (int bond = 0; bond < sites - 1; bond++) result = work.add(result, embeddedEntry(source, sites, bond, row, column, work));
        return result;
    }
    private static de.regelsuche.scalar.ExactRational embeddedEntry(LocalProjectorChains.Source source,
            int sites, int bond, int row, int column, CertificateWork work) {
        int d = source.onSiteDimension(); int a = 0; int b = 0; boolean same = true;
        for (int digit = 0; digit < sites; digit++) {
            work.charge(1);
            int x = row % d; int y = column % d; row /= d; column /= d;
            if (digit == bond) { a += x; b += y; }
            else if (digit == bond + 1) { a += d * x; b += d * y; }
            else if (x != y) same = false;
        }
        return same ? source.localProjector().get(a).get(b) : ZERO;
    }
    private static Verification result(boolean valid, String reason, CertificateWork work) {
        work.charge(0); return new Verification(valid, reason, work.used());
    }
}
