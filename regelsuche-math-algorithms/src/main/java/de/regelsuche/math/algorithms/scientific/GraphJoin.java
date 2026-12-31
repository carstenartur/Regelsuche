package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.ScientificFormula.Op;

/**
 * Joins two existing DAG nodes against a target vector without materialising all
 * pairs. The index is a proposal filter. A hit always replays the original
 * forward operation on every screen row, including zero and domain checks.
 * The caller must then validate the selected expression on the full sample.
 */
final class GraphJoin {
    private final double[][] vectors;
    private final double[] target;
    private final double[] tolerance;
    private final int anchor;
    private final Index sums;
    private final Index products;
    private final boolean add, subtract, multiply, divide;
    private int size;
    private long allowance = Long.MAX_VALUE;
    private long checked;
    private final EquationSearchDeadline deadline;

    GraphJoin(int capacity, double[] target, FormulaLanguage language) {
        this(capacity, target, language, EquationSearchDeadline.unlimited());
    }

    GraphJoin(int capacity, double[] target, FormulaLanguage language, EquationSearchDeadline deadline) {
        this.deadline = deadline;
        if (capacity <= 0 || target.length == 0) throw new IllegalArgumentException("empty join");
        this.target = target.clone();
        tolerance = new double[target.length];
        int pivot = 0;
        for (int i = 0; i < target.length; i++) {
            double v = Math.abs(target[i]);
            if (!Double.isFinite(v)) throw new IllegalArgumentException("nonfinite target");
            tolerance[i] = 1e-10 * v + 32 * Math.ulp(v);
            // Prefer a small normal nonzero value to separate additive residuals.
            if (v >= 0x1p-990 && (Math.abs(target[pivot]) < 0x1p-990 || v < Math.abs(target[pivot]))) pivot = i;
        }
        anchor = pivot;
        vectors = new double[capacity][];
        add = language.allows(FormulaOperator.ADD);
        subtract = language.allows(FormulaOperator.SUBTRACT);
        multiply = language.allows(FormulaOperator.MULTIPLY);
        divide = language.allows(FormulaOperator.DIVIDE);
        sums = add || subtract ? new Index(capacity, Math.abs(target[anchor])) : null;
        products = multiply || divide ? new Index(capacity, 0) : null;
    }

    /** Values remain owned by the caller and must stay unchanged after insertion. */
    void add(int id, double[] values) {
        if (id != size || id >= vectors.length || values.length != target.length) {
            throw new IllegalArgumentException("unexpected node or screen length");
        }
        size++;
        for (double v : values) if (!Double.isFinite(v)) return;
        vectors[id] = values;
        if (sums != null) sums.insert(id, values[anchor]);
        if (products != null) products.insert(id, values[anchor]);
    }

    /** Find b such that node[id] op node[b] agrees with the target. */
    int mate(int id, Op op) {
        return find(id, op, false);
    }

    /** Find b such that node[b] op node[id] agrees with the target. */
    int reverseMate(int id, Op op) {
        return find(id, op, true);
    }

    /** Bound even unsuccessful bucket scans. Count a full vector per probe. */
    int boundedMate(int id, Op op, boolean reverse, long available) {
        allowance = available;
        checked = 0;
        return find(id, op, reverse);
    }

    long checkedWork() { return checked; }

    private int find(int id, Op op, boolean reverse) {
        double[] a = vectors[id];
        if (a == null) return -1;
        double v = a[anchor], t = target[anchor];
        Index index;
        double residual;
        switch (op) {
            case ADD -> {
                if (!add) return -1;
                index = sums;
                residual = t - v;
            }
            case SUBTRACT -> {
                if (!subtract) return -1;
                index = sums;
                residual = reverse ? t + v : v - t;
            }
            case MULTIPLY -> {
                if (!multiply) return -1;
                index = products;
                residual = t / v;
            }
            case DIVIDE -> {
                if (!divide || reverse && v == 0) return -1;
                index = products;
                residual = reverse ? t * v : v / t;
            }
            default -> { return -1; }
        }
        // Zero targets can leave a denominator or multiplicand unconstrained.
        if (index == products && Math.abs(t) < 0x1p-990) {
            return scanAll(a, op, reverse);
        }
        if (!Double.isFinite(residual)) return -1;
        return scanBuckets(a, op, reverse, index, index.key(residual));
    }

    private int scanAll(double[] a, Op op, boolean reverse) {
        for (int j = 0; j < size; j++) {
            if ((j & 63) == 63 && deadline.stopRequested()) return -1;
            if (allowance - checked < target.length) return -1;
            checked += target.length;
            if (vectors[j] != null && matches(a, vectors[j], op, reverse)) return j;
        }
        return -1;
    }

    private int scanBuckets(double[] a, Op op, boolean reverse, Index index, int key) {
        // Many candidates can hit the same bin, especially near zero. Poll
        // inside long chains so the next deadline check is never a full scan away.
        int probes = 0;
        for (int delta = 0; delta < 3; delta++) {
            int bin = index.bucket(key + (delta == 0 ? 0 : delta == 1 ? -1 : 1));
            for (int link = index.head[bin]; link != 0; link = index.next[link - 1]) {
                if ((++probes & 63) == 0 && deadline.stopRequested()) return -1;
                if (allowance - checked < target.length) return -1;
                checked += target.length;
                if (matches(a, vectors[link - 1], op, reverse)) return link - 1;
            }
        }
        return -1;
    }

    private boolean matches(double[] a, double[] b, Op op, boolean reverse) {
        double[] left = reverse ? b : a;
        double[] right = reverse ? a : b;
        for (int i = 0; i < target.length; i++) {
            double value = op.evaluate(left[i], right[i]);
            if (!Double.isFinite(value) || Math.abs(value - target[i]) > tolerance[i]) return false;
        }
        return true;
    }

    /**
     * Signed keys retain the exponent and 20 fraction bits. For additive joins,
     * use uniform bins below the target's binade so a small residual lost to
     * cancellation can still be found. Adjacent bins cover rounding at edges.
     */
    private static final class Index {
        final int[] head, next;
        final int shift;
        final double threshold, scale;
        final int offset;

        Index(int capacity, double floor) {
            int length = Integer.highestOneBit(capacity) << 1;
            head = new int[length];
            next = new int[capacity];
            shift = 32 - Integer.numberOfTrailingZeros(length);
            int exponent = Math.max(-990, Math.getExponent(floor));
            threshold = floor == 0 ? 0 : Math.scalb(1.0, exponent);
            scale = Math.scalb(1.0, 20 - exponent);
            offset = floor == 0 ? 0 : (exponent + 1022) << 20;
        }

        int key(double value) {
            double v = Math.abs(value);
            int magnitude = v < threshold ? (int) (v * scale)
                    : (int) (Double.doubleToRawLongBits(v) >>> 32) - offset;
            return value < 0 ? -magnitude : magnitude;
        }

        int bucket(int key) {
            return (key * 0x9e3779b9) >>> shift;
        }

        void insert(int id, double value) {
            int bin = bucket(key(value));
            next[id] = head[bin];
            head[bin] = id + 1;
        }
    }
}
