package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Reconstructs contractions entry by entry and checks local kernel and word-recurrence identities. */
public final class MatrixProductStateVerifier {
    private MatrixProductStateVerifier() {}
    public record Verification(boolean valid, String reason, long work) {}

    public static Verification verify(MatrixProductStates.Problem source, MatrixProductStates.Certificate certificate,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = 2L * MatrixProductStates.inputCells(source) + 8;
            MatrixProductStates.reserve(source.state(), retained, work);
            MatrixProductStates.validate(source, work, cancellation, retained);
            if (certificate == null || !source.equals(certificate.source())) return result(false, "SOURCE_MISMATCH", work);
            work.check(certificate.normSquared()); work.check(certificate.unweightedEnergy()); work.check(certificate.groundWeightLower());
            int b = source.state().bondDimension(); int n = b * b; int d = source.chain().onSiteDimension();
            var tensors = source.state().tensors();
            var transfer = QuantumMatrices.zero(n, work);
            var insertion = QuantumMatrices.zero(n, work);
            for (int row = 0; row < n; row++) for (int col = 0; col < n; col++) {
                for (int s = 0; s < d; s++) transfer[row][col] = work.add(transfer[row][col],
                    work.mul(tensors.get(s).get(row / b).get(col / b), tensors.get(s).get(row % b).get(col % b)));
                insertion[row][col] = insertionEntry(source, row, col, work);
            }
            var norm = QuantumMatrices.trace(QuantumMatrices.power(transfer, source.length(), work), work);
            var rest = QuantumMatrices.power(transfer, source.length() - 2, work);
            var energy = ZERO;
            // trace(insertion*rest), accumulated without materializing the matrix product.
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) energy = work.add(energy, work.mul(insertion[i][j], rest[j][i]));
            energy = work.mul(integer(source.length()), energy);
            if (norm.signum() <= 0 || !norm.equals(certificate.normSquared()) || !energy.equals(certificate.unweightedEnergy()))
                return result(false, "CONTRACTION_MISMATCH", work);
            var lower = certificate.groundWeightLower();
            if (lower.signum() < 0 || lower.compareTo(ONE) > 0 || energy.signum() < 0) return result(false, "INVALID_GROUND_WEIGHT", work);
            // A zero lower bound is always valid; positive bounds must satisfy the exact gap-energy inequality.
            if (lower.signum() > 0 && work.mul(work.sub(ONE, lower), work.mul(source.gap().uniformGap(), norm))
                    .compareTo(work.mul(source.chain().upperCoupling(), energy)) < 0)
                return result(false, "INVALID_GROUND_WEIGHT", work);
            return result(true, "VERIFIED_TRANSFER_AND_GROUND_WEIGHT", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }

    private static ExactRational insertionEntry(MatrixProductStates.Problem source, int row, int column, CertificateWork work) {
        int d = source.chain().onSiteDimension();
        var result = ZERO;
        for (int ket = 0; ket < d * d; ket++) for (int bra = 0; bra < d * d; bra++) {
            var h = work.check(source.chain().localProjector().get(ket).get(bra));
            if (!h.isZero()) result = work.add(result, work.mul(h, pairContraction(source.state(), ket, bra, row, column, work)));
        }
        return result;
    }

    private static ExactRational pairContraction(MatrixProductStates.State state, int ket, int bra, int row, int column, CertificateWork work) {
        int b = state.bondDimension(); int d = state.tensors().size(); var tensors = state.tensors();
        var result = ZERO;
        for (int x = 0; x < b; x++) for (int y = 0; y < b; y++) {
            var left = work.mul(tensors.get(ket / d).get(row / b).get(x), tensors.get(ket % d).get(x).get(column / b));
            var right = work.mul(tensors.get(bra / d).get(row % b).get(y), tensors.get(bra % d).get(y).get(column % b));
            result = work.add(result, work.mul(left, right));
        }
        return result;
    }

    public static Verification verifyGroundFamily(LocalProjectorChains.Source chain, MatrixProductStates.State state,
            MatrixProductStates.GroundFamily certificate, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(chain); Objects.requireNonNull(state);
        var work = new CertificateWork(limits, cancellation);
        try {
            long retained = 2L * MatrixProductStates.stateCells(state) + 2L * QuantumMatrices.cells(chain.localProjector().size())
                + (certificate == null ? 0 : certificate.prefix().size()) + 32;
            MatrixProductStates.reserve(state, retained, work);
            MatrixProductStates.validateState(chain, state, work);
            QuantumMatrices.validateProjector(chain, work);
            if (certificate == null || !chain.equals(certificate.chain()) || !state.equals(certificate.state())) return result(false, "SOURCE_MISMATCH", work);
            int d = chain.onSiteDimension(); int b = state.bondDimension();
            if (certificate.repeatedSymbol() < 0 || certificate.repeatedSymbol() >= d
                    || certificate.minimumLength() < Math.max(2, certificate.prefix().size())
                    || work.check(certificate.multiplier()).isZero()) return result(false, "INVALID_WORD_RECURRENCE", work);
            if (!locallyAnnihilated(chain, state, work)) return result(false, "LOCAL_ANNIHILATION_FAILED", work);
            var product = prefixProduct(state, certificate, work);
            if (product == null) return result(false, "INVALID_WORD_RECURRENCE", work);
            if (QuantumMatrices.trace(product, work).isZero()) return result(false, "INVALID_WORD_RECURRENCE", work);
            if (!validRecurrence(state, certificate, product, work)) return result(false, "INVALID_WORD_RECURRENCE", work);
            // trace(B A[s]^r)=lambda^r trace(B)!=0 for every r>=0; every local term annihilates this MPS.
            return result(true, "VERIFIED_NONZERO_GROUND_STATE_ALL_LENGTHS", work);
        } catch (CertificateWork.Stop stop) { return new Verification(false, stop.getMessage(), work.used()); }
    }

    private static boolean locallyAnnihilated(LocalProjectorChains.Source chain, MatrixProductStates.State state, CertificateWork work) {
        int d = chain.onSiteDimension(); int b = state.bondDimension(); var tensors = state.tensors();
        for (int row = 0; row < d * d; row++) for (int index = 0; index < b * b; index++) {
            var annihilated = ZERO;
            for (int col = 0; col < d * d; col++) for (int k = 0; k < b; k++) annihilated = work.add(annihilated,
                work.mul(chain.localProjector().get(row).get(col), work.mul(tensors.get(col / d).get(index / b).get(k), tensors.get(col % d).get(k).get(index % b))));
            if (!annihilated.isZero()) return false;
        }
        return true;
    }

    private static ExactRational[][] prefixProduct(MatrixProductStates.State state, MatrixProductStates.GroundFamily certificate, CertificateWork work) {
        var product = QuantumMatrices.zero(state.bondDimension(), work);
        for (int i = 0; i < product.length; i++) product[i][i] = ONE;
        for (int symbol : certificate.prefix()) {
            work.charge(1);
            if (symbol < 0 || symbol >= state.tensors().size()) return null;
            product = QuantumMatrices.multiply(product, QuantumMatrices.array(state.tensors().get(symbol), work), work);
        }
        return product;
    }

    private static boolean validRecurrence(MatrixProductStates.State state, MatrixProductStates.GroundFamily certificate,
            ExactRational[][] product, CertificateWork work) {
        int b = state.bondDimension();
        for (int i = 0; i < b; i++) for (int j = 0; j < b; j++) {
            var extended = ZERO;
            for (int k = 0; k < b; k++) extended = work.add(extended,
                work.mul(product[i][k], state.tensors().get(certificate.repeatedSymbol()).get(k).get(j)));
            if (!extended.equals(work.mul(certificate.multiplier(), product[i][j]))) return false;
        }
        return true;
    }
    private static Verification result(boolean valid, String reason, CertificateWork work) {
        work.charge(0); return new Verification(valid, reason, work.used());
    }
}
