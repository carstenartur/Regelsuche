package de.regelsuche.math.algorithms.scientific;

import java.util.SplittableRandom;

/**
 * Immutable, exchangeable priority for a pair of intermediate expressions.
 * Compares two real subterms of a synthetic program with a competing pair
 * sharing one of them. Only fitting rows are required when ranking proposals.
 * This preference is independent of the model acceptance check.
 */
public final class PairPrior {
    private static final int BINS = 6;
    private static final int TWO = BINS * BINS;
    private static final int THREE = TWO * BINS;
    private static final int FIVE = THREE * TWO;
    private static final PairPrior EMPTY = new PairPrior(0, new int[0][]);

    private final int trained;
    private final int[][] observations;

    private PairPrior(int trained, int[][] observations) {
        this.trained = trained;
        this.observations = observations;
    }

    /** Neutral ordering. */
    public static PairPrior empty() { return EMPTY; }

    /** Number of accepted training programs, two examples per program. */
    public int trained() { return trained; }

    /**
     * Train once from synthetic data, independently of any subsequent task.
     * Each accepted target uses both sampled operands. In the negative example
     * the second operand is replaced by another expression over the same inputs.
     * Training storage is independent of the number of examples.
     */
    public static PairPrior train(int programs, long seed) {
        if (programs < 0 || programs > 20_000_000) throw new IllegalArgumentException("programs");
        if (programs == 0) return empty();
        int[][] counts = new int[2][THREE + FIVE + FIVE * TWO];
        var generator = new Generator(seed);
        for (int i = 0; i < programs; i++) generator.observe(counts);
        return new PairPrior(programs, counts);
    }

    /** Score in [0,1]. Back off toward simpler features for sparse signatures. */
    double score(double[] y, double[] a, double[] b) {
        if (y.length == 0 || a.length != y.length || b.length != y.length)
            throw new IllegalArgumentException("inconsistent observation count");
        if (trained == 0) return .5;
        int key = signature(y, a, b);
        if (key < 0) return 0;
        double coarse = estimate(key % THREE, .5, 16);
        double intermediate = estimate(THREE + key % FIVE, coarse, 24);
        return estimate(THREE + FIVE + key, intermediate, 32);
    }

    private double estimate(int key, double parent, int weight) {
        int positives = observations[1][key];
        return (positives + weight * parent) / (positives + observations[0][key] + weight);
    }

    private static int bin(double x) {
        if (x < .25) return 0;
        if (x < .5) return 1;
        if (x < .75) return 2;
        if (x < .92) return 3;
        if (x < .995) return 4;
        return 5;
    }

    private static double correlation(double dot, double xx, double yy) {
        return xx > 0 && yy > 0 ? Math.min(1, Math.abs(dot) / Math.sqrt(xx * yy)) : 0;
    }

    // One symmetric signature per pair. A pure interaction such as a*b can
    // have zero correlation with either operand. Measure both the raw product
    // and centered interaction, and test the two inverse relations y*a and y*b.
    private static int signature(double[] y, double[] a, double[] b) {
        int n = y.length;
        double sy = 0, sa = 0, sb = 0;
        for (int i = 0; i < n; i++) {
            sy = Math.max(sy, Math.abs(y[i]));
            sa = Math.max(sa, Math.abs(a[i]));
            sb = Math.max(sb, Math.abs(b[i]));
        }
        if (!(sy > 0 && sa > 0 && sb > 0) || !Double.isFinite(sy)
                || !Double.isFinite(sa) || !Double.isFinite(sb)) return -1;

        double my = 0, ma = 0, mb = 0, mp = 0, mr = 0, ms = 0;
        for (int i = 0; i < n; i++) {
            double t = y[i] / sy, u = a[i] / sa, v = b[i] / sb;
            my += t;
            ma += u;
            mb += v;
            mp += u * v;
            mr += t * u;
            ms += t * v;
        }
        my /= n;
        ma /= n;
        mb /= n;
        mp /= n;
        mr /= n;
        ms /= n;
        double yy = 0, aa = 0, bb = 0, ya = 0, yb = 0, ab = 0;
        double pp = 0, yp = 0, rr = 0, br = 0, ss = 0, as = 0, cc = 0, yc = 0;
        for (int i = 0; i < n; i++) {
            double t = y[i] / sy, u = a[i] / sa, v = b[i] / sb;
            double p = u * v - mp, r = t * u - mr, s = t * v - ms;
            t -= my;
            u -= ma;
            v -= mb;
            double c = u * v - (mp - ma * mb);
            yy += t * t;
            aa += u * u;
            bb += v * v;
            ya += t * u;
            yb += t * v;
            ab += u * v;
            pp += p * p;
            yp += t * p;
            rr += r * r;
            br += v * r;
            ss += s * s;
            as += u * s;
            cc += c * c;
            yc += t * c;
        }
        if (Math.min(yy, Math.min(aa, bb)) < 1e-24 * n) return -1;
        double ca = ya / Math.sqrt(yy * aa), cb = yb / Math.sqrt(yy * bb);
        double overlap = ab / Math.sqrt(aa * bb);
        double weak = Math.min(Math.abs(ca), Math.abs(cb)), strong = Math.max(Math.abs(ca), Math.abs(cb));
        double product = correlation(yp, yy, pp);
        double inverse = Math.max(correlation(br, bb, rr), correlation(as, aa, ss));
        // Multiple correlation of the joint linear projection, if full rank.
        double det = 1 - overlap * overlap;
        double joint = det < 1e-10 ? strong : Math.sqrt(Math.max(0,
                (ca * ca + cb * cb - (2 * overlap) * (ca * cb)) / det));
        int coarse = bin(strong) + BINS * bin(joint) + TWO * bin(Math.max(product, inverse));
        int context = bin(weak) + BINS * bin(Math.abs(overlap));
        int interaction = bin(correlation(yc, yy, cc)) + BINS * bin(product);
        return coarse + THREE * context + FIVE * interaction;
    }

    private static final class Generator {
        private static final int ROWS = 12;
        private final SplittableRandom random;
        private final double[][] x = new double[4][ROWS];
        private final double[] a = new double[ROWS], b = new double[ROWS], distractor = new double[ROWS];
        private final double[] y = new double[ROWS];

        Generator(long seed) { random = new SplittableRandom(seed); }

        void observe(int[][] counts) {
            sample: for (;;) {
                int columns = random.nextInt(2, x.length + 1);
                for (int j = 0; j < columns; j++) {
                    double low = random.nextBoolean() ? .1 : -2;
                    double high = random.nextBoolean() ? 1.5 : 4;
                    for (int i = 0; i < ROWS; i++) x[j][i] = random.nextDouble(low, high);
                }
                generate(a, columns);
                generate(b, columns);
                generate(distractor, columns);
                if (same(a, b) || same(a, distractor) || same(b, distractor)) continue;
                int op = random.nextInt(12);
                for (int i = 0; i < ROWS; i++) {
                    double u = a[i], v = b[i];
                    y[i] = switch (op) {
                        case 0 -> u + v;
                        case 1 -> u - v;
                        case 2 -> u * v;
                        case 3 -> u / v;
                        case 4 -> u * (u + v);
                        case 5 -> v * (u - v);
                        case 6 -> (u + v) / (u - v);
                        case 7 -> StrictMath.sin(u) * v;
                        case 8 -> u + StrictMath.cos(v);
                        case 9 -> StrictMath.sin(u + v);
                        case 10 -> StrictMath.cos(u * v);
                        default -> (u + v) * (u - v);
                    };
                    if (!Double.isFinite(y[i])) continue sample;
                }
                int positive = signature(y, a, b), negative = signature(y, a, distractor);
                if (positive < 0 || negative < 0) continue;
                add(counts[1], positive);
                add(counts[0], negative);
                return;
            }
        }

        private static boolean same(double[] left, double[] right) {
            for (int i = 0; i < ROWS; i++) if (left[i] != right[i]) return false;
            return true;
        }

        private static void add(int[] counts, int key) {
            counts[key % THREE]++;
            counts[THREE + key % FIVE]++;
            counts[THREE + FIVE + key]++;
        }

        private void generate(double[] dest, int columns) {
            int i = random.nextInt(columns);
            int j = (i + random.nextInt(1, columns)) % columns;
            int op = random.nextInt(10);
            for (int k = 0; k < ROWS; k++) {
                double u = x[i][k], v = x[j][k];
                dest[k] = switch (op) {
                    case 0 -> u + v;
                    case 1 -> u - v;
                    case 2 -> u * v;
                    case 3 -> u / v;
                    case 4 -> StrictMath.sin(u);
                    case 5 -> StrictMath.cos(u);
                    case 6 -> StrictMath.exp(u);
                    case 7 -> u * u;
                    case 8 -> StrictMath.sin(u) + v;
                    default -> StrictMath.sin(u) * v;
                };
            }
        }
    }
}
