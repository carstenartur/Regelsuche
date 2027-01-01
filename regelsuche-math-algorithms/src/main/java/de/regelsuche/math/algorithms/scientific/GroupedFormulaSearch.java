package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Predictive selection with two repetitions of three-fold validation. The caller supplies
 * training data only, independent group identifiers and an a priori operating envelope.
 * Random group folds estimate transfer between groups, not chronological forecasting.
 */
public final class GroupedFormulaSearch {
    private GroupedFormulaSearch() {}

    /** A finite, closed input box. Constants and repeated bounds are allowed. */
    public static final class Domain {
        private final double[] lower;
        private final double[] upper;

        public Domain(double[] lower, double[] upper) {
            this.lower = lower.clone();
            this.upper = upper.clone();
            if (lower.length < 1 || lower.length > ScientificFormula.MAX_INPUTS || lower.length != upper.length)
                throw new IllegalArgumentException("Expected 1 to 16 matching intervals");
            for (int j = 0; j < lower.length; j++) {
                if (!Double.isFinite(lower[j]) || !Double.isFinite(upper[j]) || lower[j] > upper[j])
                    throw new IllegalArgumentException("Invalid interval " + j);
            }
        }

        boolean contains(double[] row) {
            for (int j = 0; j < lower.length; j++)
                if (!(lower[j] <= row[j] && row[j] <= upper[j])) return false;
            return true;
        }

        void check(double[] row) {
            if (row.length != lower.length) throw new IllegalArgumentException("Wrong input dimension");
            for (int j = 0; j < lower.length; j++) {
                if (!(lower[j] <= row[j] && row[j] <= upper[j]))
                    throw new IllegalArgumentException("Outside operating envelope at column " + j);
            }
        }

        /** Conservative check for an arbitrary portable formula, including intermediate values. */
        public boolean accepts(ScientificFormula formula) {
            return FormulaDomain.finiteOn(formula, lower, upper);
        }

        boolean accepts(ScientificFormula f, int limit) {
            return FormulaDomain.finiteOn(f, lower, upper, -Double.MAX_VALUE, Double.MAX_VALUE, limit);
        }

        String rejection(ScientificFormula formula) {
            if (FormulaTreeOps.nodes(formula.tree()) > 1024) return "NODE_LIMIT";
            return accepts(formula) ? null : "DOMAIN";
        }

        ScientificFormula certify(SymbolicFit fit) {
            var formula = fit.formula();
            if (rejection(formula) != null) throw new ArithmeticException("Uncertified prediction range");
            return formula;
        }
    }

    /** Internal selection error is not an independent estimate of generalization. */
    public record Score(String family, double validationRmse) {}

    /** The raw expression is certified only on domain. Use predict for checked evaluation. */
    public record Result(ScientificFormula formula, Domain domain, Score selected, List<Score> scores,
                         int refitRows, FormulaLeaders leaders) {
        public Result(ScientificFormula formula, Domain domain, Score selected, List<Score> scores, int refitRows) {
            this(formula, domain, selected, scores, refitRows, new FormulaLeaders(List.of()));
        }

        public Result {
            scores = List.copyOf(scores);
        }

        public double predict(double... row) {
            domain.check(row);
            return formula.applyAsDouble(row);
        }
    }

    record Sample(double[][] x, double[] y, Domain domain) {}
    record Recipe(String name, Function<Sample, SymbolicFit> fit) {}
    record Trial(Recipe recipe, Score score, double[] predictions) {}
    record Fold(Sample train, int[] held) {}

    /** No held-out targets or query rows are needed for model construction. */
    public static Result fit(double[][] x, double[] y, long[] groups, Domain domain, long seed) {
        var study = new Study(x, y, groups, domain, seed);
        study.surfaces();
        return study.finish();
    }

    static final class Study {
        final Sample data;
        final EquationSearchDeadline deadline;
        final List<Fold> folds = new ArrayList<>();
        final List<Trial> trials = new ArrayList<>();

        Study(double[][] x, double[] y, long[] groups, Domain domain, long seed) {
            this(x, y, groups, domain, seed, null);
        }

        Study(double[][] x, double[] y, long[] groups, Domain domain, long seed, EquationSearchDeadline deadline) {
            this.deadline = deadline;
            if (x.length != y.length || x.length != groups.length)
                throw new IllegalArgumentException("Mismatched training rows");
            for (int i = 0; i < x.length; i++) {
                domain.check(x[i]);
                if (!Double.isFinite(y[i])) throw new IllegalArgumentException("Nonfinite target");
            }
            data = new Sample(x, y, domain);
            var random = new Random(seed);
            for (int repeat = 0; repeat < 2; repeat++) {
                int[] assignment = partition(groups, random);
                for (int part = 0; part < 3; part++) {
                    int id = part;
                    int[] train = IntStream.range(0, y.length).filter(i -> assignment[i] != id).toArray();
                    int[] held = IntStream.range(0, y.length).filter(i -> assignment[i] == id).toArray();
                    folds.add(new Fold(new Sample(Arrays.stream(train).mapToObj(i -> x[i]).toArray(double[][]::new),
                            Arrays.stream(train).mapToDouble(i -> y[i]).toArray(), domain), held));
                }
            }
        }

        /** Descriptive fit. Score disjoint portions twice, training on the complete sample every time. */
        Study(Sample all, EquationSearchDeadline deadline) {
            data = all;
            this.deadline = deadline;
            for (int k = 0; k < 6; k++) {
                int slot = k % 3;
                folds.add(new Fold(data, IntStream.range(0, data.y.length).filter(i -> i % 3 == slot).toArray()));
            }
        }

        void surfaces() {
            evaluate(new Recipe("mean", s -> SymbolicFit.fit(s.x, s.y, List.of(), 0)));
            evaluate(new Recipe("single", s -> bestAxis(s, false)));
            evaluate(new Recipe("square", s -> bestAxis(s, true)));
            evaluate(new Recipe("linear", s -> surface(s, false, false, 0.1)));
            evaluate(new Recipe("quadratic", s -> surface(s, true, false, 0.01)));
            evaluate(new Recipe("ridge", s -> surface(s, true, false, 10)));
            if (Arrays.stream(data.domain.lower).anyMatch(l -> l > 0)) {
                evaluate(new Recipe("log-linear", s -> surface(s, false, true, 0.1)));
                evaluate(new Recipe("log-quadratic", s -> surface(s, true, true, 0.01)));
            }
        }

        boolean stopped() { return deadline != null && deadline.stopRequested(); }

        void evaluate(Recipe recipe) {
            if (stopped()) return;
            // A later ensemble may reuse these exact fold fits. Never share a fit across folds.
            var fitted = new IdentityHashMap<Sample, SymbolicFit>();
            Recipe frozen = new Recipe(recipe.name, sample -> fitted.computeIfAbsent(sample, recipe.fit));
            int n = data.y.length;
            double[] predictions = new double[2 * n];
            double loss = 0;
            try {
                for (int f = 0; f < folds.size(); f++) {
                    if (stopped()) return;
                    var fold = folds.get(f);
                    var formula = data.domain.certify(frozen.fit.apply(fold.train));
                    for (int i : fold.held) {
                        double p = formula.applyAsDouble(data.x[i]);
                        predictions[(f / 3) * n + i] = p;
                        double error = p - data.y[i];
                        loss += error * error;
                    }
                }
            } catch (ArithmeticException rejected) {
                SearchTrace.record(recipe.name, "FOLD_REJECTED", null, Double.NaN);
                return;
            }
            SearchTrace.record(recipe.name, Double.isFinite(loss) ? "RANKED" : "NONFINITE",
                    null, Math.sqrt(loss / predictions.length));
            if (Double.isFinite(loss)) {
                trials.add(new Trial(frozen, new Score(recipe.name, Math.sqrt(loss / predictions.length)), predictions));
            }
        }

        List<Trial> ranked() {
            return trials.stream().sorted(Comparator.comparingDouble(t -> t.score.validationRmse)).toList();
        }

        /** Refit every ranked recipe on the identical sample, certify once and send it to the caller's archive. */
        void refits(List<Trial> ranked, BooleanSupplier stop, BiConsumer<Score, ScientificFormula> retain) {
            refits(ranked, stop, retain, null);
        }

        void refits(List<Trial> ranked, BooleanSupplier stop, BiConsumer<Score, ScientificFormula> retain,
                    TermSearch terms) {
            for (Trial trial : ranked) {
                if (stop.getAsBoolean()) {
                    SearchTrace.record(trial.recipe.name, "REFIT_BUDGET", null, trial.score.validationRmse);
                    break;
                }
                ScientificFormula formula;
                try {
                    var fit = trial.recipe.fit.apply(data);
                    formula = data.domain.certify(fit);
                    if (terms != null) terms.remember(trial.recipe.name, formula, fit);
                } catch (ArithmeticException rejected) {
                    SearchTrace.record(trial.recipe.name, "REFIT_REJECTED", null, trial.score.validationRmse);
                    continue;
                }
                retain.accept(trial.score, formula);
            }
        }

        Result finish() {
            List<Trial> ranked = ranked();
            var book = new FormulaLeaders.Book(data.x, data.y, data.domain, v -> v);
            refits(ranked, () -> !book.isEmpty() && stopped(),
                    (score, formula) -> book.offer(score.family, formula, score.validationRmse));
            if (book.isEmpty()) throw new ArithmeticException("No certified full-data model");
            var archive = book.snapshot();
            var first = archive.entries().getFirst();
            return new Result(first.formula(), data.domain, new Score(first.stage(), first.validationRmse()),
                    ranked.stream().map(Trial::score).toList(), data.y.length, archive);
        }
    }

    static int[] partition(long[] groups, Random random) {
        Map<Long, Integer> counts = new LinkedHashMap<>();
        for (long group : groups) counts.merge(group, 1, Integer::sum);
        if (counts.size() < 3) throw new IllegalArgumentException("At least three independent groups required");
        var ids = new ArrayList<>(counts.keySet());
        Collections.shuffle(ids, random);
        int[] sizes = new int[3];
        for (long group : ids) {
            int k = sizes[0] <= sizes[1] ? 0 : 1;
            if (sizes[2] < sizes[k]) k = 2;
            sizes[k] += counts.put(group, k);
        }
        return Arrays.stream(groups).mapToInt(counts::get).toArray();
    }

    private static SymbolicFit bestAxis(Sample s, boolean squared) {
        double best = Double.POSITIVE_INFINITY;
        SymbolicFit winner = null;
        for (int j = 0; j < s.x[0].length; j++) {
            var axis = ScientificFormula.input(j);
            SymbolicFit fit;
            ScientificFormula formula;
            try {
                fit = SymbolicFit.fit(s.x, s.y, List.of(squared ? axis.multiply(axis) : axis), 0);
                formula = s.domain.certify(fit);
            } catch (ArithmeticException invalidAxis) {
                // Infeasibility of one column does not invalidate its competitors.
                continue;
            }
            double loss = 0;
            for (int i = 0; i < s.y.length; i++) {
                double d = formula.applyAsDouble(s.x[i]) - s.y[i];
                loss += d * d;
            }
            if (loss < best) {
                winner = fit;
                best = loss;
            }
        }
        if (winner == null) throw new ArithmeticException("No finite axis");
        return winner;
    }

    private static SymbolicFit surface(Sample s, boolean quadratic, boolean logarithmic, double penalty) {
        List<ScientificFormula> basis = new ArrayList<>();
        int width = s.x[0].length;
        for (int j = 0; j < width; j++) {
            var axis = ScientificFormula.input(j);
            basis.add(logarithmic && s.domain.lower[j] > 0 ? axis.log() : axis);
        }
        if (quadratic) {
            for (int j = 0; j < width; j++) {
                for (int k = j; k < width; k++) basis.add(basis.get(j).multiply(basis.get(k)));
            }
        }
        return SymbolicFit.fit(s.x, s.y, basis, penalty);
    }
}
