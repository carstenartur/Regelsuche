package de.regelsuche.math.algorithms.sequence;

/** Sums the third distinct row of a three-row winding by partial fractions. */
final class TripleWinding {
    private final SmallPrimeFactorials field;
    private final int[] plus;
    private final int[] minus;
    private final int[] near;
    private final int[] far;
    private final int weightSum;
    private final int inverseThree;

    TripleWinding(int[] rows, int[] weights, int width, SmallPrimeFactorials field) {
        this.field = field;
        inverseThree = field.inverse(3);
        int shift = 2 * width;
        plus = new int[rows.length];
        minus = new int[rows.length];
        int total = 0;
        for (int i = 0; i < rows.length; i++) {
            total = field.add(total, weights[i]);
            for (int k = 0; k < rows.length; k++) {
                int gap = rows[k] - rows[i];
                plus[i] = field.add(plus[i], field.times(weights[k], field.inverse(gap - shift)));
                minus[i] = field.add(minus[i], field.times(weights[k], field.inverse(gap + shift)));
            }
        }
        weightSum = total;
        // Residues at the four poles of E(x-i)E(x-j), E(x)=x²/(x²-shift²).
        // All row gaps are strictly smaller than shift, so those poles are distinct.
        near = new int[shift];
        far = new int[shift];
        for (int gap = 1; gap < shift; gap++) {
            near[gap] = field.times(width, equalCorrection(shift - gap, shift));
            far[gap] = field.times(width, equalCorrection(shift + gap, shift));
        }
    }

    private int equalCorrection(int x, int shift) {
        return field.times(field.times(x, x), field.times(field.inverse(x - shift), field.inverse(x + shift)));
    }

    int thirdWeight(int i, int j, int gap) {
        int nearPoles = field.times(near[gap], field.subtract(plus[i], minus[j]));
        int farPoles = field.times(far[gap], field.subtract(plus[j], minus[i]));
        // Coincident indices have E(0)=0. Each unordered triple is counted by three pairs.
        return field.times(field.add(weightSum, field.add(nearPoles, farPoles)), inverseThree);
    }
}
