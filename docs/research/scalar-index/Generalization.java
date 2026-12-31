package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;

/**
 * Independent numerical comparison. Four strata, four templates per stratum,
 * five choices for each of two unary functions = 400 distinct formula trees.
 * No benchmark input, result, external evaluator, task hint or wall clock.
 * Mismatches on unseen data never cause a new search or candidate selection.
 */
public final class Generalization {
    private static final long TRAIN_SEED = 1_960_217_811L;
    private static final long TEST_SEED = 6_704_173_623L;
    private static final int CAPACITY = 6144;
    private static final int WIDTH = 24;
    private static final int WORK = 2_000_000;
    private static final int TRAIN = 48;
    private static final int TEST = 64;
    private static final double TOLERANCE = 1e-11;
    private static final String[] GROUP = {"simple", "shared", "disjoint", "deep"};
    private static final String[] NAMES = {"sin","cos","sqrt","exp","tan"};
    private static final DoubleUnaryOperator[] UNARY = {
        StrictMath::sin, StrictMath::cos, StrictMath::sqrt, StrictMath::exp, StrictMath::tan
    };

    private Generalization() {}

    // Independent target generator. Keep it separate from the solver AST.
    private record Term(String text, ToDoubleFunction<double[]> f) {
        static Term input(int i) { return new Term("x" + i, row -> row[i]); }
        Term map(int h) {
            return new Term(NAMES[h] + "(" + text + ")", row -> UNARY[h].applyAsDouble(f.applyAsDouble(row)));
        }
        Term plus(Term b) { return new Term("(" + text + "+" + b.text + ")",
                r -> f.applyAsDouble(r) + b.f.applyAsDouble(r)); }
        Term minus(Term b) { return new Term("(" + text + "-" + b.text + ")",
                r -> f.applyAsDouble(r) - b.f.applyAsDouble(r)); }
        Term times(Term b) { return new Term("(" + text + "*" + b.text + ")",
                r -> f.applyAsDouble(r) * b.f.applyAsDouble(r)); }
        Term over(Term b) { return new Term("(" + text + "/" + b.text + ")",
                r -> f.applyAsDouble(r) / b.f.applyAsDouble(r)); }

        double[] evaluate(double[][] rows) {
            double[] values = Arrays.stream(rows).mapToDouble(f).toArray();
            if (!Arrays.stream(values).allMatch(Double::isFinite)) throw new IllegalStateException(text);
            return values;
        }
    }

    private static Term truth(int template, int h, int k, int[] columns) {
        Term a = Term.input(columns[0]).map(h), b = Term.input(columns[1]).map(k);
        Term c = Term.input(columns[2]), d = Term.input(columns[3]);
        return switch (template) {
            // Short arithmetic joins. Two independently transformed arguments.
            case 0 -> a.over(c).plus(b.plus(d));
            case 1 -> a.over(c).minus(b.plus(d));
            case 2 -> a.over(c).times(b.plus(d));
            case 3 -> a.over(c).over(b.plus(d));
            // A nontrivial subtree occurs in both branches.
            case 4 -> a.plus(c.times(b)).over(a.plus(d.map(3)));
            case 5 -> a.minus(b.map(1)).times(a.plus(c.times(d)));
            case 6 -> a.times(c).plus(b).over(a.plus(d.times(b)));
            case 7 -> a.plus(b.map(0)).times(c.times(a).minus(d));
            // Disjoint argument sets and no repeated subtree.
            case 8 -> c.plus(a.map(0)).times(d.minus(b.map(1)));
            case 9 -> c.minus(a.map(2)).over(b.map(3).plus(d));
            case 10 -> a.map(1).plus(c).minus(d.plus(b.map(0)));
            case 11 -> c.times(a.map(2)).plus(d.times(b.map(1)));
            // Five layers. Two reused outer arguments and two nonlinear wraps.
            case 12 -> a.plus(c.times(b)).over(a.plus(d.map(3))).times(a);
            case 13 -> b.over(a.plus(b.map(2)).times(a.plus(c.times(d))));
            case 14 -> a.times(c).minus(b).over(a.plus(d.times(b))).map(0);
            case 15 -> c.plus(a.map(2)).times(d.plus(b.map(0))).map(2);
            default -> throw new IllegalArgumentException();
        };
    }

    private static double[][] rows(long seed, int n, double low, double high) {
        var random = new SplittableRandom(seed);
        double[][] x = new double[n][4];
        for (double[] row : x) for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(low, high);
        return x;
    }

    private static int[] permutation(SplittableRandom random) {
        int[] columns = {0, 1, 2, 3};
        for (int i = 3; i > 0; i--) {
            int k = random.nextInt(i + 1);
            int swap = columns[i];
            columns[i] = columns[k];
            columns[k] = swap;
        }
        return columns;
    }

    private static ScientificSearch configure(StructurePlan structure) {
        var plan = new GraphPlan(CAPACITY, WIDTH, GraphPrior.empty()).withStructure(structure);
        var work = new EquationCandidateWorkBudget(EquationCandidateBudget.standard(), WORK);
        return ScientificSearch.builder().graph(plan).workBudget(work).build();
    }

    private record Outcome(ScientificFormula fit, ScientificFormula confirmed, int nodes, long work,
                           int linkedFits) {
        boolean passes(double[][] x, double[] y) {
            return confirmed != null && CompositionSearch.matches(confirmed, x, y, TOLERANCE);
        }
    }

    // Only the training matrices enter this method. No group, seed or formula
    // identity is available to either candidate generator.
    private static Outcome search(ScientificSearch config, double[][] x, double[] y) {
        var trace = new StructureTrace();
        var proposal = GraphSearch.propose(config, x, y, EquationSearchDeadline.unlimited(), trace);
        if (proposal.expired() || proposal.nodes() > CAPACITY || proposal.generationWork() > WORK
                || proposal.passes() != 1) throw new IllegalStateException("budget or pass mismatch");
        var fit = trace.selected < 0 ? null : trace.graph.formula(trace.selected);
        var confirmed = proposal.formula().orElse(null);
        if (confirmed != null && (confirmed != fit || !CompositionSearch.matches(confirmed, x, y, TOLERANCE))) {
            throw new IllegalStateException("unexpected confirmation");
        }
        return new Outcome(fit, confirmed, proposal.nodes(), proposal.generationWork(),
                trace.scalarFits);
    }

    private record Trial(int template, Term reference, long trainSeed, Outcome plain, Outcome linked) {}

    private static List<Trial> propose(ScientificSearch plain, ScientificSearch linked, boolean smoke) {
        var random = new SplittableRandom(TRAIN_SEED);
        var trials = new ArrayList<Trial>();
        var formulas = new HashSet<String>();
        var canonical = new HashSet<String>();
        for (int t = 0; t < 16; t++) {
            for (int u = 0; u < 5; u++) {
                for (int v = 0; v < 5; v++) {
                    var columns = permutation(random);
                    var target = truth(t, u, v, columns);
                    if (!formulas.add(target.text) || !canonical.add(truth(t, u, v, new int[]{0,1,2,3}).text))
                        throw new IllegalStateException("duplicate formula");
                    long seed = random.nextLong();
                    if (smoke && (u != 1 || v != 2)) continue;
                    double[][] train = rows(seed, TRAIN, .18, 1.14);
                    double[] y = target.evaluate(train);
                    Outcome a = search(plain, train, y);
                    Outcome b = search(linked, train, y);
                    trials.add(new Trial(t, target, seed, a, b));
                }
            }
        }
        if (trials.size() != (smoke ? 16 : 400)) throw new IllegalStateException("incomplete trial set");
        return trials;
    }

    private static final class Summary {
        int n, fitA, fitB, trainA, trainB, heldA, heldB, gain, loss, fromJoin;
        long workA, workB;

        void record(Trial trial, boolean a, boolean b) {
            n++;
            if (trial.plain.fit != null) fitA++;
            if (trial.linked.fit != null) fitB++;
            if (trial.plain.confirmed != null) trainA++;
            if (trial.linked.confirmed != null) trainB++;
            if (a) heldA++;
            if (b) heldB++;
            if (a && !b) loss++;
            if (!a && b) {
                gain++;
                if (trial.linked.linkedFits > 0) fromJoin++;
            }
            workA += trial.plain.work;
            workB += trial.linked.work;
        }

        void print(String group) {
            if (heldB - heldA != gain - loss) throw new IllegalStateException("unpaired counts");
            System.out.printf("%s,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n", group, n, fitA, fitB,
                    trainA, trainB, heldA, heldB, gain, loss, fromJoin, workA, workB);
        }
    }

    private static String text(ScientificFormula f) { return f == null ? "-" : f.expression(); }
    private static int bit(boolean b) { return b ? 1 : 0; }

    private static void evaluate(List<Trial> trials, Path file) throws IOException {
        var random = new SplittableRandom(TEST_SEED);
        var summary = new Summary[5];
        Arrays.setAll(summary, i -> new Summary());
        try (var out = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW))) {
            out.println("group\ttemplate\ttrainSeed\ttestSeed\treference\tplainFit\tlinkedFit\tplainConfirmed"
                    + "\tlinkedConfirmed\tplainHeld\tlinkedHeld\tplainNodes\tlinkedNodes\tplainWork\tlinkedWork"
                    + "\tlinkedFits");
            for (var trial : trials) {
                long seed = random.nextLong();
                double[][] test = rows(seed, TEST, .06, 1.14);
                double[] y = trial.reference.evaluate(test);
                var a = trial.plain;
                var b = trial.linked;
                boolean pa = a.passes(test, y), pb = b.passes(test, y);
                int i = trial.template / 4;
                summary[i].record(trial, pa, pb);
                summary[4].record(trial, pa, pb);
                out.printf("%s\t%d\t%d\t%d\t%s\t%s\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d%n",
                        GROUP[i], trial.template, trial.trainSeed, seed, trial.reference.text, text(a.fit), text(b.fit),
                        bit(a.confirmed != null), bit(b.confirmed != null), bit(pa), bit(pb), a.nodes, b.nodes,
                        a.work, b.work, b.linkedFits);
            }
            if (out.checkError()) throw new IOException("incomplete detail output");
        }
        System.out.println("group,n,fitPlain,fitLinked,confirmedPlain,confirmedLinked,heldPlain,heldLinked,"
                + "gains,losses,gainsWithLinkedFit,workPlain,workLinked");
        for (int i = 0; i < summary.length; i++) summary[i].print(i < GROUP.length ? GROUP[i] : "all");
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 1 || args.length > 2 || (args.length == 2 && !args[1].equals("--smoke")))
            throw new IllegalArgumentException("Expected a fresh TSV output path and optional --smoke");
        boolean smoke = args.length == 2;
        int programs = smoke ? 2_000 : 2_000_000;
        var term = SubtermPrior.train(programs, 289036L);
        var pair = PairPrior.train(programs, 731907L);
        var plan = new StructurePlan(term, 100);
        var trials = propose(configure(plan.withDepth(pair)), configure(plan.withScalarIndex(pair)), smoke);
        evaluate(trials, Path.of(args[0]));
    }
}
