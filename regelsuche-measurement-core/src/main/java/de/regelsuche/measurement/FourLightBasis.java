package de.regelsuche.measurement;

import java.util.Arrays;
import java.util.List;

/** Fixed-size exact inverse of four irradiance rows, with a separate source-times-inverse residual check. */
final class FourLightBasis {
    private final int[] indices = new int[4];
    final Fraction[][] inverse;
    FourLightBasis(List<CalibratedLightPlans.Light> lights, long mask, PhotometryWork work) {
        var source = new Fraction[4][4];
        for (int i = 0; i < 4; i++) {
            indices[i] = Long.numberOfTrailingZeros(mask);
            source[i] = lights.get(indices[i]).row();
            mask &= mask-1;
        }
        inverse = invert(source, work);
        if (inverse != null) verify(source, inverse, work);
    }

    private static Fraction[][] invert(Fraction[][] source, PhotometryWork work) {
        var a = new Fraction[4][8];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(source[i], 0, a[i], 0, 4);
            Arrays.fill(a[i], 4, 8, Fraction.ZERO);
            a[i][4+i] = Fraction.ONE;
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
        var inverse = new Fraction[4][4];
        for (int i = 0; i < 4; i++) System.arraycopy(a[i], 4, inverse[i], 0, 4);
        return inverse;
    }

    private static void verify(Fraction[][] source, Fraction[][] inverse, PhotometryWork work) {
        for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) {
            var value = Fraction.ZERO;
            for (int k = 0; k < 4; k++) value = work.add(value, work.mul(source[i][k], inverse[k][j]));
            if (!value.equals(i == j ? Fraction.ONE : Fraction.ZERO)) throw new IllegalStateException("INVALID_LIGHT_INVERSE");
        }
    }

    Fraction norm(PhotometryWork work) {
        var norm = Fraction.ZERO;
        for (var row : inverse) {
            var sum = Fraction.ZERO;
            for (var v : row) sum = work.add(sum, v.abs());
            if (sum.compareTo(norm) > 0) norm = sum;
        }
        return norm;
    }

    Fraction[] vertex(int signs, List<Fraction> readings, Fraction error, PhotometryWork work) {
        var values = new Fraction[4];
        for (int i = 0; i < 4; i++) values[i] = work.add(readings.get(indices[i]),
            (signs & 1 << i) == 0 ? error : error.negate());
        var point = new Fraction[4];
        for (int i = 0; i < 4; i++) point[i] = dot(inverse[i], values, work);
        return point;
    }

    static Fraction dot(Fraction[] a, Fraction[] b, PhotometryWork work) {
        var value = Fraction.ZERO;
        for (int i = 0; i < 4; i++) value = work.add(value, work.mul(a[i], b[i]));
        return value;
    }
}
