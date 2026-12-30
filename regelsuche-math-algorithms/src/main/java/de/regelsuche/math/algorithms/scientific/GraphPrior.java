package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.FormulaOperator.*;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * Immutable frequency model for ordering graph proposals. Training evaluates
 * independent synthetic programs. No externally supplied observations enter
 * training. At search time only the fitting fold determines the ranking.
 * Scores are heuristics, never evidence that a fitted expression is correct.
 */
public final class GraphPrior {
    private static final int OPS = FormulaOperator.values().length;
    private static final int BASE = OPS + 1;
    private static final int TOTAL = OPS + OPS * BASE * BASE;
    private static final int GROUPS = 3 * 4 * 3 * 3;
    private static final GraphPrior EMPTY = new GraphPrior(0, new int[0][]);

    private final int trained;
    private final int[][] counts;

    private GraphPrior(int trained, int[][] counts) {
        this.trained = trained;
        this.counts = counts;
    }

    public static GraphPrior empty() { return EMPTY; }
    public int trained() { return trained; }

    /**
     * Run once outside the fitting loop. The count is the number of accepted
     * programs, excluding nonfinite and degenerate examples. Memory is independent
     * of the corpus size. A fixed seed reproduces the same training sequence.
     */
    public static GraphPrior train(int count, long seed) {
        if (count < 0 || count > 20_000_000) throw new IllegalArgumentException("invalid program count");
        if (count == 0) return empty();
        int[][] counts = new int[GROUPS + 1][TOTAL + 1];
        var generator = new Generator(seed);
        for (int i = 0; i < count; i++) generator.observe(counts);
        return new GraphPrior(count, counts);
    }

    /** Snapshot of the ordering for one fitting problem. No data rows are retained. */
    public Ranking rank(double[][] x, double[] y) {
        if (x.length == 0 || y.length != x.length || x[0] == null || x[0].length == 0) {
            throw new IllegalArgumentException("invalid training shape");
        }
        int columns = x[0].length;
        for (double[] row : x) {
            if (row == null || row.length != columns) throw new IllegalArgumentException("ragged inputs");
            for (double v : row) if (!Double.isFinite(v)) throw new IllegalArgumentException("nonfinite inputs");
        }
        for (double v : y) if (!Double.isFinite(v)) throw new IllegalArgumentException("nonfinite targets");
        if (trained == 0) return Ranking.NEUTRAL;
        int group = group(x, y, columns);
        return group < 0 ? Ranking.NEUTRAL : new Ranking(counts[group], counts[GROUPS]);
    }

    /** Thread-safe lookup for a root operation and its immediate operand operations. */
    public static final class Ranking {
        private static final Ranking NEUTRAL = new Ranking(null, null);
        private final int[] local;
        private final int[] global;
        private final double backoff;
        private final double scale;

        private Ranking(int[] local, int[] global) {
            this.local = local;
            this.global = global;
            // Smooth small groups by adding 64 observations distributed like the full corpus.
            backoff = global == null ? 0 : 64.0 / global[TOTAL];
            scale = local == null ? 0 : 1.0 / (local[TOTAL] + 64.0);
        }

        /** Higher scores in [0,1] come first. Use null for leaves and absent operands. */
        public double score(FormulaOperator parent, FormulaOperator left, FormulaOperator right) {
            if (parent == null || local == null) return 0;
            int p = parent.ordinal();
            int key = index(parent, left, right);
            double root = local[p] + backoff * global[p];
            double triplet = local[key] + backoff * global[key];
            return (0.65 * root + 0.35 * triplet) * scale;
        }
    }

    private static int index(FormulaOperator parent, FormulaOperator left, FormulaOperator right) {
        int a = left == null ? OPS : left.ordinal();
        int b = right == null ? OPS : right.ordinal();
        if ((parent == ADD || parent == MULTIPLY) && a > b) {
            int t = a;
            a = b;
            b = t;
        }
        return OPS + (parent.ordinal() * BASE + a) * BASE + b;
    }

    // Group observations by sign, magnitude, relative spread and strongest linear
    // association. Scale both axes before computing moments to avoid overflow.
    private static int group(double[][] x, double[] y, int columns) {
        double lo = y[0], hi = y[0];
        for (double v : y) {
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        double size = Math.max(Math.abs(lo), Math.abs(hi));
        if (hi == lo || !Double.isFinite(size)) return -1;
        double mean = 0;
        for (double v : y) mean += v / size;
        mean /= y.length;
        double variance = 0;
        for (double v : y) {
            double d = v / size - mean;
            variance += d * d;
        }
        if (variance < 1e-20 * y.length) return -1;
        double strongest = 0;
        for (int j = 0; j < columns; j++) {
            double scale = 0;
            for (double[] row : x) scale = Math.max(scale, Math.abs(row[j]));
            if (scale == 0) continue;
            double center = 0;
            for (double[] row : x) center += row[j] / scale;
            center /= y.length;
            double spread = 0, cov = 0;
            for (int i = 0; i < y.length; i++) {
                double d = x[i][j] / scale - center;
                spread += d * d;
                cov += d * (y[i] / size - mean);
            }
            if (spread > 1e-20 * y.length) strongest = Math.max(strongest, cov * cov / (spread * variance));
        }
        int sign = lo >= 0 ? 0 : hi <= 0 ? 1 : 2;
        int magnitude = size <= 1 ? 0 : size < 4 ? 1 : size < 32 ? 2 : 3;
        int width = variance < .01 * y.length ? 0 : variance < .16 * y.length ? 1 : 2;
        int dependence = strongest < .25 ? 0 : strongest < .9 ? 1 : 2;
        return ((sign * 4 + magnitude) * 3 + width) * 3 + dependence;
    }

    /** Topologically ordered programs with one continuous constant and reusable nodes. */
    private static final class Generator {
        private static final int ROWS = 16;
        private static final int INPUTS = 4;
        private static final int START = INPUTS + 1;
        private static final int END = START + 8;
        private static final FormulaOperator[] BINARY = {ADD, SUBTRACT, MULTIPLY, DIVIDE};
        private static final FormulaOperator[] UNARY = {SIN, COS, EXP, LOG, TAN, SQRT};
        private final SplittableRandom random;
        private final double[][] x = new double[ROWS][INPUTS];
        private final double[][] values = new double[END][ROWS];
        private final FormulaOperator[] op = new FormulaOperator[END];
        private final int[] key = new int[END];

        Generator(long seed) { random = new SplittableRandom(seed); }

        void observe(int[][] counts) {
            sample: for (;;) {
                int columns = random.nextInt(1, INPUTS + 1);
                int end = random.nextInt(START + 2, END + 1);
                for (int j = 0; j < columns; j++) {
                    double low = random.nextBoolean() ? .1 : -2;
                    double high = random.nextBoolean() ? 1.5 : 4;
                    for (int i = 0; i < ROWS; i++) x[i][j] = values[j][i] = random.nextDouble(low, high);
                }
                Arrays.fill(values[INPUTS], random.nextDouble(.125, 3) * (random.nextBoolean() ? 1 : -1));
                for (int k = START; k < end; k++) {
                    boolean binary = k == START || random.nextBoolean();
                    var choices = binary ? BINARY : UNARY;
                    var parent = choices[random.nextInt(choices.length)];
                    int a = k == START ? random.nextInt(columns) : k - 1;
                    int b = k == START ? INPUTS : random.nextInt(columns);
                    if (binary && k > START && random.nextBoolean()) b = random.nextInt(START, k);
                    if (binary && random.nextBoolean()) {
                        int t = a;
                        a = b;
                        b = t;
                    }
                    op[k] = parent;
                    key[k] = index(parent, op[a], binary ? op[b] : null);
                    if (!evaluate(parent, values[a], values[b], values[k])) continue sample;
                }
                int group = group(x, values[end - 1], columns);
                if (group < 0) continue;
                // Each graph casts one vote per internal node and a heavier vote for its root.
                for (int k = START; k < end; k++) {
                    int weight = k == end - 1 ? 8 : 1;
                    observe(counts[group], op[k].ordinal(), key[k], weight);
                    observe(counts[GROUPS], op[k].ordinal(), key[k], weight);
                }
                return;
            }
        }

        private static void observe(int[] counts, int parent, int key, int weight) {
            counts[parent] += weight;
            counts[key] += weight;
            counts[TOTAL] += weight;
        }

        private static boolean evaluate(FormulaOperator parent, double[] a, double[] b, double[] dest) {
            for (int i = 0; i < ROWS; i++) {
                dest[i] = switch (parent) {
                    case ADD -> a[i] + b[i];
                    case SUBTRACT -> a[i] - b[i];
                    case MULTIPLY -> a[i] * b[i];
                    case DIVIDE -> a[i] / b[i];
                    case SIN -> StrictMath.sin(a[i]);
                    case COS -> StrictMath.cos(a[i]);
                    case EXP -> StrictMath.exp(a[i]);
                    case LOG -> StrictMath.log(a[i]);
                    case TAN -> StrictMath.tan(a[i]);
                    case SQRT -> StrictMath.sqrt(a[i]);
                    default -> throw new AssertionError(parent);
                };
                if (!Double.isFinite(dest[i])) return false;
            }
            return true;
        }
    }
}
