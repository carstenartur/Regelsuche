package de.regelsuche.math.algorithms.sequence;

import java.util.ArrayList;
import java.util.List;

/** Pfaffian source for fixed height six. Partial fractions eliminate the shortest matched edge's power. */
final class ShiftedStripMoments {
    private record Matching(int sign, int[] cuts, int eliminated, int first, int second) {}
    private static final List<Matching> MATCHINGS = matchings();

    private ShiftedStripMoments() {}

    static int residue(int width, int prime) {
        var f = new SmallPrimeFactorials(width, prime);
        int[] coefficients = new int[width];
        coefficients[0] = 1;
        int m = width - 1;
        for (int r = 1; r <= m; r++) {
            int ratio = f.times(m + 1 - r, f.inverse(m + r));
            coefficients[r] = f.subtract(0, f.times(coefficients[r - 1], r == 1 ? f.add(ratio, ratio) : ratio));
        }
        int[] moment = new int[7 * width + 1];
        moment[width] = f.times(f.inverse(width), f.inverse(2 * width - 1));
        for (int t = width; t < moment.length - 1; t++) {
            int forcing = f.times(m, f.times(f.inverse(t), f.inverse(t + 1)));
            moment[t + 1] = f.times(f.add(forcing, f.times(t - m, moment[t])), f.inverse(t + m + 1));
        }
        int total = 0;
        for (Matching matching : MATCHINGS) {
            int value = sum(matching, width, f, coefficients, moment);
            total = matching.sign() > 0 ? f.add(total, value) : f.subtract(total, value);
        }
        int scale = f.times(f.factorial(6 * width), f.inverseFactorial(6));
        for (int k = 1; k <= 6; k++) {
            scale = f.times(scale, f.inverseFactorial(width));
            if (k < 6) scale = f.times(scale, k * width);
        }
        return f.times(total, scale);
    }

    private static int sum(Matching matching, int width, SmallPrimeFactorials f, int[] weights, int[] moment) {
        int sum = 0;
        int[] poles = new int[5];
        for (int first = 0; first < width; first++) {
            for (int second = 0; second < width; second++) {
                int multiplier = f.times(weights[first], weights[second]);
                int count = 0;
                for (int k = 0; k < 5; k++) {
                    int mask = matching.cuts()[k];
                    int pole = (k + 1) * width;
                    if ((mask & matching.first()) != 0) pole += first;
                    if ((mask & matching.second()) != 0) pole += second;
                    if ((mask & matching.eliminated()) == 0) multiplier = f.times(multiplier, f.inverse(pole));
                    else poles[count++] = pole;
                }
                int partial = 0;
                for (int j = 0; j < count; j++) {
                    int term = moment[poles[j]];
                    for (int i = 0; i < count; i++) {
                        if (i != j) term = f.times(term, f.inverse(poles[i] - poles[j]));
                    }
                    partial = f.add(partial, term);
                }
                sum = f.add(sum, f.times(multiplier, partial));
            }
        }
        return sum;
    }

    private static List<Matching> matchings() {
        var result = new ArrayList<Matching>();
        enumerate(result, new int[6], 0, 0, 1);
        return List.copyOf(result);
    }

    private static void enumerate(List<Matching> result, int[] endpoints, int level, int used, int sign) {
        if (level == 3) {
            int[] cuts = new int[5];
            int shortest = 0;
            for (int e = 0; e < 3; e++) {
                for (int k = endpoints[2 * e]; k < endpoints[2 * e + 1]; k++) cuts[k] |= 1 << e;
                if (endpoints[2 * e + 1] - endpoints[2 * e] < endpoints[2 * shortest + 1] - endpoints[2 * shortest]) shortest = e;
            }
            result.add(new Matching(sign, cuts, 1 << shortest, 1 << ((shortest + 1) % 3), 1 << ((shortest + 2) % 3)));
            return;
        }
        int first = Integer.numberOfTrailingZeros(~used);
        endpoints[2 * level] = first;
        int orientation = sign;
        for (int j = first + 1; j < 6; j++) {
            if ((used & (1 << j)) == 0) {
                endpoints[2 * level + 1] = j;
                enumerate(result, endpoints, level + 1, used | (1 << first) | (1 << j), orientation);
                orientation = -orientation;
            }
        }
    }
}
