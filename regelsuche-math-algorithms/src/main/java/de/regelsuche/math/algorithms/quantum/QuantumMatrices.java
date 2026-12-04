package de.regelsuche.math.algorithms.quantum;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;

/** Small exact tensor/transfer arithmetic. Callers reserve all simultaneously retained buffers. */
final class QuantumMatrices {
    private QuantumMatrices() {}
    static List<List<ExactRational>> copy(List<List<ExactRational>> matrix) {
        var rows = new ArrayList<List<ExactRational>>(matrix.size());
        for (var row : matrix) rows.add(List.copyOf(row));
        return List.copyOf(rows);
    }
    static long cells(int n) { return (long) n * (n + 1L); }
    static int dimension(int d, int sites, long retained, CertificateWork work) {
        int n = 1;
        for (int i = 0; i < sites; i++) {
            work.charge(1);
            if ((long) n * d > 1_000_000) throw new CertificateWork.Stop("TERM_LIMIT");
            n *= d;
            work.cells(retained + 32L * cells(n));
        }
        return n;
    }
    static ExactRational[][] zero(int n, CertificateWork work) {
        work.charge((long) n * n);
        var matrix = new ExactRational[n][n];
        for (var row : matrix) java.util.Arrays.fill(row, ZERO);
        return matrix;
    }
    static List<List<ExactRational>> freeze(ExactRational[][] matrix, CertificateWork work) {
        work.charge((long) matrix.length * matrix.length);
        var rows = new ArrayList<List<ExactRational>>(matrix.length);
        for (var row : matrix) rows.add(List.of(row));
        return List.copyOf(rows);
    }
    static ExactRational[][] multiply(ExactRational[][] a, ExactRational[][] b, CertificateWork work) {
        int n = a.length;
        var product = zero(n, work);
        for (int i = 0; i < n; i++) for (int k = 0; k < n; k++) for (int j = 0; j < n; j++) {
            work.charge(1);
            if (!a[i][k].isZero() && !b[k][j].isZero()) product[i][j] = work.add(product[i][j], work.mul(a[i][k], b[k][j]));
        }
        return product;
    }
    static ExactRational[][] power(ExactRational[][] a, int exponent, CertificateWork work) {
        var result = zero(a.length, work);
        for (int i = 0; i < a.length; i++) result[i][i] = ONE;
        while (exponent > 0) {
            work.charge(1);
            if ((exponent & 1) != 0) result = multiply(result, a, work);
            exponent >>>= 1;
            if (exponent > 0) a = multiply(a, a, work);
        }
        return result;
    }
    static ExactRational trace(ExactRational[][] matrix, CertificateWork work) {
        var result = ZERO;
        for (int i = 0; i < matrix.length; i++) result = work.add(result, matrix[i][i]);
        return result;
    }
    static ExactRational[][] array(List<List<ExactRational>> matrix, CertificateWork work) {
        work.charge((long) matrix.size() * matrix.size());
        var result = new ExactRational[matrix.size()][];
        for (int i = 0; i < matrix.size(); i++) result[i] = matrix.get(i).toArray(ExactRational[]::new);
        return result;
    }
    static void validateProjector(LocalProjectorChains.Source source, CertificateWork work) {
        int n = source.localProjector().size();
        work.cells(3L * cells(n) + 8);
        work.check(source.lowerCoupling()); work.check(source.upperCoupling());
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            var value = work.check(source.localProjector().get(i).get(j));
            if (!value.equals(work.check(source.localProjector().get(j).get(i)))) throw new CertificateWork.Stop("ASYMMETRIC_PROJECTOR");
            var square = ZERO;
            for (int k = 0; k < n; k++) square = work.add(square,
                work.mul(source.localProjector().get(i).get(k), source.localProjector().get(k).get(j)));
            if (!square.equals(value)) throw new CertificateWork.Stop("NOT_A_PROJECTOR");
        }
    }
}
