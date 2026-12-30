package de.regelsuche.math.algorithms.scientific;

import java.util.SplittableRandom;

/**
 * Learned priority of a computed intermediate vector for one fitting problem.
 * A synthetic expression contributes one internal node and a competing node
 * on exactly the same inputs. Their labels come from the construction of the
 * expression, never from test rows or solutions of the problems being fitted.
 * The score ranks candidates. It does not certify membership or equivalence.
 */
public final class SubtermPrior {
    private static final int BINS = 8;
    private static final int PAIR = BINS * BINS;
    private static final int JOINT = PAIR * PAIR;
    private static final SubtermPrior EMPTY = new SubtermPrior(0, new int[0][]);

    private final int trained;
    private final int[][] observations;

    private SubtermPrior(int trained, int[][] observations) {
        this.trained = trained;
        this.observations = observations;
    }

    /** Neutral ordering for a search without synthetic training. */
    public static SubtermPrior empty() { return EMPTY; }

    /** Number of nondegenerate synthetic training programs. */
    public int trained() { return trained; }

    /**
     * Train once, then share the immutable result across fitting threads.
     * Each accepted program yields two labeled observations. Storage does
     * not grow with the number of programs. Zero programs disable the prior.
     */
    public static SubtermPrior train(int programs, long seed) {
        if (programs < 0 || programs > 20_000_000) throw new IllegalArgumentException("programs");
        if (programs == 0) return empty();
        int[][] counts = new int[2][PAIR + JOINT + JOINT * PAIR];
        var generator = new Generator(seed);
        for (int i = 0; i < programs; i++) generator.observe(counts);
        return new SubtermPrior(programs, counts);
    }

    double score(double[][] x, double[] y, double[] v) {
        if (x.length == 0 || x.length != y.length || v.length != y.length)
            throw new IllegalArgumentException("inconsistent observation count");
        if (trained == 0) return .5;
        int key = signature(x, y, v);
        if (key < 0) return 0;
        double base = estimate(key % PAIR, .5, 8);
        double joint = estimate(PAIR + key % JOINT, base, 32);
        return estimate(PAIR + JOINT + key, joint, 32);
    }

    private double estimate(int key, double parent, int weight) {
        int positives = observations[1][key];
        return (positives + weight * parent) / (positives + observations[0][key] + weight);
    }

    // Highest resolution near a perfect relationship. The clamping handles
    // rounding errors at one. Signed associations are useful in both directions.
    private static int bin(double association) {
        double r = Math.abs(association);
        if (r < .2) return 0;
        if (r < .4) return 1;
        if (r < .6) return 2;
        if (r < .8) return 3;
        if (r < .9) return 4;
        if (r < .975) return 5;
        if (r < .999) return 6;
        return 7;
    }

    // Combine linear association, pair ordering, absolute-value ordering,
    // an uncentered cosine, and dependence conditional on each input.
    // The full contingency table backs off to coarser tables for sparse bins.
    private static int signature(double[][] x, double[] y, double[] v) {
        int n = y.length;
        double sy = 0, sv = 0;
        for (int i = 0; i < n; i++) {
            sy = Math.max(sy, Math.abs(y[i]));
            sv = Math.max(sv, Math.abs(v[i]));
        }
        if (!(sy > 0) || !(sv > 0) || !Double.isFinite(sy) || !Double.isFinite(sv)) return -1;
        double my = 0, mv = 0, dot = 0, normY = 0, normV = 0;
        for (int i = 0; i < n; i++) {
            double a = y[i] / sy, b = v[i] / sv;
            my += a;
            mv += b;
            dot += a * b;
            normY += a * a;
            normV += b * b;
        }
        my /= n;
        mv /= n;
        double yy = 0, vv = 0, yv = 0;
        for (int i = 0; i < n; i++) {
            double a = y[i] / sy - my, b = v[i] / sv - mv;
            yy += a * a;
            vv += b * b;
            yv += a * b;
        }
        if (yy < n * 1e-24 || vv < n * 1e-24) return -1;
        int order = 0, magnitude = 0;
        int m = Math.min(12, n);
        for (int i = 1; i < m; i++) {
            for (int j = 0; j < i; j++) {
                order += Double.compare(y[i], y[j]) * Double.compare(v[i], v[j]);
                magnitude += Double.compare(Math.abs(y[i]), Math.abs(y[j]))
                        * Double.compare(Math.abs(v[i]), Math.abs(v[j]));
            }
        }
        double pairs = .5 * m * (m - 1);
        double direct = 0, conditional = 0;
        for (int j = 0; j < x[0].length; j++) {
            double mx = 0, xx = 0, xy = 0, xv = 0;
            for (double[] row : x) mx += row[j] / n;
            for (int i = 0; i < n; i++) {
                double d = x[i][j] - mx;
                xx += d * d;
                xy += d * (y[i] / sy - my);
                xv += d * (v[i] / sv - mv);
            }
            if (!(xx > 0) || !Double.isFinite(xx)) continue;
            double ay = xy / Math.sqrt(xx), av = xv / Math.sqrt(xx);
            double ry = yy - ay * ay, rv = vv - av * av;
            direct = Math.max(direct, Math.abs(av) / Math.sqrt(vv));
            if (ry > yy * 1e-10 && rv > vv * 1e-10)
                conditional = Math.max(conditional, Math.abs(yv - ay * av) / Math.sqrt(ry * rv));
        }
        int base = bin(yv / Math.sqrt(yy * vv)) + BINS * bin(order / pairs);
        int nonlinear = bin(magnitude / pairs) + BINS * bin(dot / Math.sqrt(normY * normV));
        int context = bin(direct) + BINS * bin(conditional);
        return base + PAIR * nonlinear + JOINT * context;
    }

    private static final class Generator {
        private static final int ROWS = 12;
        private final SplittableRandom random;
        private final double[][][] inputs = new double[4][ROWS][];
        private final double[] term = new double[ROWS], other = new double[ROWS];
        private final double[] y = new double[ROWS];

        Generator(long seed) {
            random = new SplittableRandom(seed);
            for (int j = 0; j < inputs.length; j++)
                for (int i = 0; i < ROWS; i++) inputs[j][i] = new double[j + 1];
        }

        void observe(int[][] counts) {
            sample: for (;;) {
                var x = inputs[random.nextInt(inputs.length)];
                for (int j = 0; j < x[0].length; j++) {
                    double low = random.nextBoolean() ? .1 : -2;
                    double high = random.nextBoolean() ? 1.5 : 4;
                    for (int i = 0; i < ROWS; i++) x[i][j] = random.nextDouble(low, high);
                }
                int depth = random.nextInt(1, 4);
                if (!branch(x, term, depth) || !branch(x, other, depth)) continue;
                if (same(term, other)) continue;
                System.arraycopy(term, 0, y, 0, ROWS);
                int tail = random.nextInt(1, 6);
                for (int i = 0; i < tail; i++)
                    if (!extend(x, y, i > 0 && random.nextInt(3) == 0)) continue sample;
                if (same(term, y) || same(other, y)) continue;
                int positive = signature(x, y, term), negative = signature(x, y, other);
                if (positive < 0 || negative < 0) continue;
                add(counts[1], positive);
                add(counts[0], negative);
                return;
            }
        }

        private static void add(int[] counts, int key) {
            counts[key % PAIR]++;
            counts[PAIR + key % JOINT]++;
            counts[PAIR + JOINT + key]++;
        }

        private static boolean same(double[] a, double[] b) {
            for (int i = 0; i < ROWS; i++) if (a[i] != b[i]) return false;
            return true;
        }

        private boolean branch(double[][] x, double[] values, int depth) {
            int col = random.nextInt(x[0].length);
            for (int i = 0; i < ROWS; i++) values[i] = x[i][col];
            for (int i = 0; i < depth; i++) if (!extend(x, values, false)) return false;
            return true;
        }

        private boolean extend(double[][] x, double[] values, boolean reuse) {
            int op = random.nextInt(12);
            int col = random.nextInt(x[0].length);
            for (int i = 0; i < ROWS; i++) {
                double a = values[i], b = reuse ? term[i] : x[i][col];
                double result = switch (op) {
                    case 0 -> a + b;
                    case 1 -> a - b;
                    case 2 -> b - a;
                    case 3 -> a * b;
                    case 4 -> a / b;
                    case 5 -> b / a;
                    case 6 -> StrictMath.exp(a);
                    case 7 -> StrictMath.sin(a);
                    case 8 -> StrictMath.cos(a);
                    case 9 -> StrictMath.sqrt(a);
                    case 10 -> StrictMath.log(a);
                    default -> StrictMath.tan(a);
                };
                if (!Double.isFinite(result)) return false;
                values[i] = result;
            }
            return true;
        }
    }
}
