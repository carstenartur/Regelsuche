package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.scalar.ExactRational;
import java.util.Arrays;
import java.util.List;

/** Fixed-size exact inverse of four irradiance rows, with a separate source-times-inverse residual check. */
final class FourLightBasis {
    private final int[] indices = new int[4];
    final ExactRational[][] inverse;
    FourLightBasis(List<PhotometricDesign.Light> lights, long mask, CertificateWork work) {
        var source = new ExactRational[4][4];
        for (int i = 0; i < 4; i++) {
            indices[i] = Long.numberOfTrailingZeros(mask);
            source[i] = lights.get(indices[i]).row();
            mask &= mask-1;
        }
        inverse = invert(source, work);
        if (inverse != null) verify(source, inverse, work);
    }

    private static ExactRational[][] invert(ExactRational[][] source, CertificateWork work) {
        var a = new ExactRational[4][8];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(source[i], 0, a[i], 0, 4);
            Arrays.fill(a[i], 4, 8, ExactRational.ZERO);
            a[i][4+i] = ExactRational.ONE;
        }
        for (int k = 0; k < 4; k++) {
            int pivot = k;
            while (pivot < 4 && a[pivot][k].isZero()) pivot++;
            if (pivot == 4) return null;
            var temp = a[k]; a[k] = a[pivot]; a[pivot] = temp;
            var diagonal = a[k][k];
            for (int j = k; j < 8; j++) a[k][j] = work.div(a[k][j], diagonal);
            for (int i = 0; i < 4; i++) if (i != k) {
                var factor = a[i][k];
                for (int j = k; !factor.isZero() && j < 8; j++) a[i][j] = work.sub(a[i][j], work.mul(factor, a[k][j]));
            }
        }
        var inverse = new ExactRational[4][4];
        for (int i = 0; i < 4; i++) System.arraycopy(a[i], 4, inverse[i], 0, 4);
        return inverse;
    }

    private static void verify(ExactRational[][] source, ExactRational[][] inverse, CertificateWork work) {
        for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
            var value = ExactRational.ZERO;
            for (int k = 0; k < 4; k++) value = work.add(value, work.mul(source[i][k], inverse[k][j]));
            if (!value.equalsInteger(i == j ? 1 : 0)) throw new IllegalStateException("INVALID_LIGHT_INVERSE");
        }
    }

    ExactRational norm(CertificateWork work) {
        var norm = ExactRational.ZERO;
        for (var row : inverse) {
            var sum = ExactRational.ZERO;
            for (var v : row) sum = work.add(sum, v.abs());
            if (sum.compareTo(norm) > 0) norm = sum;
        }
        return norm;
    }

    ExactRational[] vertex(int signs, List<ExactRational> readings, ExactRational error, CertificateWork work) {
        var values = new ExactRational[4];
        for (int i = 0; i < 4; i++) values[i] = work.add(readings.get(indices[i]),
            (signs & 1 << i) == 0 ? error : error.negate());
        var point = new ExactRational[4];
        for (int i = 0; i < 4; i++) point[i] = dot(inverse[i], values, work);
        return point;
    }

    static ExactRational dot(ExactRational[] a, ExactRational[] b, CertificateWork work) {
        var value = ExactRational.ZERO;
        for (int i = 0; i < 4; i++) value = work.add(value, work.mul(a[i], b[i]));
        return value;
    }
}
