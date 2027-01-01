package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.BiFunction;
import java.util.stream.IntStream;

/** Compares complete discovery and selection procedures on repeated, paired training splits. */
public final class RepeatedEquationValidation {
    private static final int FOLDS = 3;
    private static final int REPEATS = 2;
    private static final long SEED = 41_871L;

    private RepeatedEquationValidation() { }

    /** Existing rule sets; this selects procedures, never individual formulas using external labels. */
    public enum Mode { SYMBOLIC, LINEAR, STABLE, REGULARIZED }

    /** Each callback receives only that search's training rows and must create a fresh procedure. */
    @FunctionalInterface
    public interface Discovery {
        EquationSearchResult discover(double[][] inputs, double[] targets);
    }

    public enum Source {
        SYMBOLIC, LINEAR, RIDGE, INTERACTION, QUADRATIC;
        public String label() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Symbolic rank is one-based; full-data reference fits have symbolic rank zero. */
    public record Candidate(EquationModel model, Source source, int symbolicRank) {
        public Candidate {
            Objects.requireNonNull(model, "model");
            Objects.requireNonNull(source, "source");
            if (source == Source.SYMBOLIC ? symbolicRank < 1 : symbolicRank != 0) {
                throw new IllegalArgumentException("candidate source and symbolic rank differ");
            }
        }
    }

    /** Complete final search followed by available linear, ridge, interaction and quadratic refits. */
    public record DetailedResult(Result result, EquationSearchResult finalSearch, List<Candidate> candidates,
                                 int selectedIndex) {
        public DetailedResult {
            Objects.requireNonNull(result, "result");
            Objects.requireNonNull(finalSearch, "finalSearch");
            candidates = List.copyOf(candidates);
            if (selectedIndex < 1 || selectedIndex > candidates.size()
                    || candidates.get(selectedIndex - 1).model() != result.model()) {
                throw new IllegalArgumentException("selected model is absent from the final pool");
            }
            int symbolic = finalSearch.ranked().size();
            if (candidates.size() < symbolic) throw new IllegalArgumentException("incomplete final symbolic pool");
            for (int i = 0; i < symbolic; i++) {
                var candidate = candidates.get(i);
                if (candidate.source() != Source.SYMBOLIC || candidate.symbolicRank() != i + 1
                        || candidate.model() != finalSearch.ranked().get(i).model()) {
                    throw new IllegalArgumentException("final symbolic pool differs from its ranking");
                }
            }
            int previous = Source.SYMBOLIC.ordinal();
            for (int i = symbolic; i < candidates.size(); i++) {
                int current = candidates.get(i).source().ordinal();
                if (current <= previous) throw new IllegalArgumentException("reference sources must be unique and ordered");
                previous = current;
            }
        }
    }

    /** The count of held-out predictions is per eligible procedure. Direct fits have no SDK rank. */
    public record Result(EquationModel model, String winner, int rank, int candidates,
                         Map<String, Double> mse, int predictions, Set<String> rejected,
                         Map<String, EquationModel> alternatives) {
        public Result(EquationModel model, String winner, int rank, int candidates,
                      Map<String, Double> mse, int predictions, Set<String> rejected) {
            this(model, winner, rank, candidates, mse, predictions, rejected, Map.of());
        }

        public Result(EquationModel model, String winner, int rank, int candidates,
                      Map<String, Double> mse, int predictions) {
            this(model, winner, rank, candidates, mse, predictions, Set.of());
        }

        public Result {
            rejected = Set.copyOf(rejected);
            alternatives = Collections.unmodifiableMap(new LinkedHashMap<>(alternatives));
            mse = Collections.unmodifiableMap(new LinkedHashMap<>(mse));
        }
    }

    // Declaration order breaks ties. Prefer a checked expression when the symbolic scores coincide.
    private enum Rule {
        LINEAR, BOUNDED, PARSIMONIOUS, BEST, RELATIVE, RIDGE, INTERACTION, QUADRATIC;

        boolean regularized() { return this == RIDGE || this == INTERACTION || this == QUADRATIC; }

        String label() { return name().toLowerCase(Locale.ROOT); }
    }

    /**
     * Supply independent training rows only. Each of two shuffled three-fold partitions
     * holds out every row once. A fold regenerates its entire candidate list, including its
     * own internal validation, without those rows. Scores pool squared errors over rows.
     * The selected procedure is applied afresh to the full training set. Any external
     * priors or source models in the options must be independent of these observations.
     */
    public static Result fit(double[][] x, double[] y, EquationSearchOptions options, boolean includeLinear) {
        Objects.requireNonNull(options, "options");
        return fit(x, y, includeLinear, (a, b) -> ScientificEquationSearch.discoverWithOptions(a, b, options));
    }

    /**
     * As in {@link #fit}, with the linear competitor and a training-only refit stability check.
     * MSE values include rejected rules so their original validation scores remain auditable.
     * This is a finite stress test for continuous features, not a domain guarantee.
     */
    public static Result fitStable(double[][] x, double[] y, EquationSearchOptions options) {
        Objects.requireNonNull(options, "options");
        return fit(x, y, true, true, (a, b) -> ScientificEquationSearch.discoverWithOptions(a, b, options));
    }

    /**
     * Adds fold-local regularized response surfaces to {@link #fitStable}. The alternatives
     * contain all available full-training refits, including any rejected by validation.
     * Only the winning model is intended for deployment.
     */
    public static Result fitRegularized(double[][] x, double[] y, EquationSearchOptions options) {
        Objects.requireNonNull(options, "options");
        return fit(x, y, true, true, true, (a, b) -> ScientificEquationSearch.discoverWithOptions(a, b, options));
    }

    /**
     * Same six fold searches and one final refit, retaining the complete final pool.
     * Independent search allowances belong to the callback; a cumulative depleted session is not a CV procedure.
     */
    public static DetailedResult fitDetailed(double[][] x, double[] y, Mode mode, Discovery discover) {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(discover, "discover");
        double magnitude = checkedMagnitude(x, y);
        var validation = new Validation(x, y, mode != Mode.SYMBOLIC,
                mode == Mode.STABLE || mode == Mode.REGULARIZED, mode == Mode.REGULARIZED, discover::discover);
        return validation.run(magnitude);
    }

    public static DetailedResult fitDetailed(double[][] x, double[] y, EquationSearchOptions options, Mode mode) {
        Objects.requireNonNull(options, "options");
        return fitDetailed(x, y, mode, (a, b) -> ScientificEquationSearch.discoverWithOptions(a, b, options));
    }

    /** Replays all supplied training rows within one extra target span on either side. */
    public static Optional<RankedEquation> bounded(EquationSearchResult result, double[][] x, double[] y) {
        var range = Arrays.stream(y).summaryStatistics();
        double span = range.getMax() - range.getMin();
        return result.selectForDomain(x, Math.max(-Double.MAX_VALUE, range.getMin() - span),
                Math.min(Double.MAX_VALUE, range.getMax() + span));
    }

    static Result fit(double[][] x, double[] y, boolean includeLinear,
                      BiFunction<double[][], double[], EquationSearchResult> discover) {
        return fit(x, y, includeLinear, false, discover);
    }

    static Result fit(double[][] x, double[] y, boolean includeLinear, boolean checkStability,
                      BiFunction<double[][], double[], EquationSearchResult> discover) {
        return fit(x, y, includeLinear, checkStability, false, discover);
    }

    static Result fit(double[][] x, double[] y, boolean includeLinear, boolean checkStability,
                      boolean includeRegularized, BiFunction<double[][], double[], EquationSearchResult> discover) {
        double magnitude = checkedMagnitude(x, y);
        var validation = new Validation(x, y, includeLinear, checkStability, includeRegularized, discover);
        return validation.run(magnitude).result();
    }

    private static double checkedMagnitude(double[][] x, double[] y) {
        if (x.length < 12 || x.length != y.length || x[0] == null || x[0].length == 0) {
            throw new IllegalArgumentException("Expected at least twelve training rows with inputs and targets");
        }
        double magnitude = 0;
        for (int i = 0; i < y.length; i++) {
            if (x[i] == null || x[i].length != x[0].length || !Double.isFinite(y[i])
                    || !Arrays.stream(x[i]).allMatch(Double::isFinite)) {
                throw new IllegalArgumentException("Invalid training row " + i);
            }
            magnitude = Math.max(magnitude, Math.abs(y[i]));
        }
        return magnitude;
    }

    /** All mutable state belongs to this single training run. */
    private static final class Validation {
        private final double[][] x;
        private final double[] y;
        private final boolean includeLinear;
        private final boolean checkStability;
        private final boolean includeRegularized;
        private final BiFunction<double[][], double[], EquationSearchResult> discover;
        private final Map<Rule, Double> errors = new EnumMap<>(Rule.class);
        private final ArrayList<Map<Rule, EquationModel>> foldModels = new ArrayList<>(FOLDS * REPEATS);
        private final Map<String, Double> scores = new LinkedHashMap<>();
        private final Set<String> rejected = new LinkedHashSet<>();
        private final int predictions;

        Validation(double[][] x, double[] y, boolean includeLinear, boolean checkStability,
                   boolean includeRegularized,
                   BiFunction<double[][], double[], EquationSearchResult> discover) {
            this.x = x;
            this.y = y;
            this.includeLinear = includeLinear;
            this.checkStability = checkStability;
            this.includeRegularized = includeRegularized;
            this.discover = discover;
            predictions = Math.multiplyExact(y.length, REPEATS);
            for (var rule : Rule.values()) {
                if (!includeLinear && rule == Rule.LINEAR || !includeRegularized && rule.regularized()) continue;
                errors.put(rule, 0.0);
            }
        }

        DetailedResult run(double magnitude) {
            var random = new SplittableRandom(SEED);
            for (int repeat = 0; repeat < REPEATS; repeat++) {
                int[] folds = partition(y.length, random);
                for (int fold = 0; fold < FOLDS; fold++) evaluateFold(folds, fold);
            }
            var full = discover.apply(x, y);
            var refit = models(full, x, y, includeLinear, includeRegularized);
            Rule winner = choose(refit, magnitude);
            var result = result(full, refit, winner);
            var candidates = new ArrayList<Candidate>();
            for (int i = 0; i < full.ranked().size(); i++) {
                candidates.add(new Candidate(full.ranked().get(i).model(), Source.SYMBOLIC, i + 1));
            }
            for (var rule : List.of(Rule.LINEAR, Rule.RIDGE, Rule.INTERACTION, Rule.QUADRATIC)) {
                var model = refit.get(rule);
                if (model != null) candidates.add(new Candidate(model, Source.valueOf(rule.name()), 0));
            }
            int selected = result.rank();
            if (selected == 0) {
                selected = 1 + IntStream.range(0, candidates.size())
                        .filter(i -> candidates.get(i).source().label().equals(winner.label())).findFirst().orElseThrow();
            }
            return new DetailedResult(result, full, candidates, selected);
        }

        private void evaluateFold(int[] folds, int heldOut) {
            int[] train = IntStream.range(0, y.length).filter(i -> folds[i] != heldOut).toArray();
            double[][] a = Arrays.stream(train).mapToObj(i -> x[i].clone()).toArray(double[][]::new);
            double[] b = Arrays.stream(train).mapToDouble(i -> y[i]).toArray();
            var models = models(discover.apply(a, b), a, b, includeLinear, includeRegularized);
            if (checkStability) foldModels.add(models);
            // A missing model or a single nonfinite prediction disqualifies the whole rule.
            errors.keySet().retainAll(models.keySet());
            for (int i = 0; i < y.length; i++) {
                if (folds[i] != heldOut) continue;
                for (var entry : errors.entrySet()) {
                    double residual = models.get(entry.getKey()).predict(x[i]) - y[i];
                    entry.setValue(Math.hypot(entry.getValue(), residual));
                }
            }
        }

        private Rule choose(Map<Rule, EquationModel> refit, double magnitude) {
            Rule winner = null;
            double minimum = Double.POSITIVE_INFINITY;
            double tolerance = 32 * Math.ulp(magnitude);
            for (var rule : errors.keySet()) {
                double rmse = errors.get(rule) / Math.sqrt(predictions);
                double mse = rmse * rmse;
                if (!Double.isFinite(mse) || !refit.containsKey(rule)) continue;
                scores.put(rule.label(), mse);
                if (checkStability && !RefitStability.accepts(x, y, refit.get(rule),
                        foldModels.stream().map(m -> m.get(rule)).toList())) {
                    rejected.add(rule.label());
                    continue;
                }
                // Treat errors within roundoff of zero as ties, retaining the actual MSE for reporting.
                double score = Math.max(tolerance, rmse);
                if (score < minimum) {
                    minimum = score;
                    winner = rule;
                }
            }
            if (winner == null) throw new IllegalStateException("No validated equation for repeated validation");
            return winner;
        }

        private Result result(EquationSearchResult full, Map<Rule, EquationModel> refit, Rule winner) {
            var model = refit.get(winner);
            int rank = 0;
            int count = 0;
            if (winner != Rule.LINEAR && !winner.regularized()) {
                count = full.ranked().size();
                rank = 1 + IntStream.range(0, count).filter(i -> full.ranked().get(i).model() == model)
                        .findFirst().orElseThrow();
            }
            var alternatives = new LinkedHashMap<String, EquationModel>();
            refit.forEach((rule, candidate) -> {
                if (rule.regularized()) alternatives.put(rule.label(), candidate);
            });
            return new Result(model, winner.label(), rank, count, scores, predictions, rejected, alternatives);
        }
    }

    private static int[] partition(int rows, SplittableRandom random) {
        int[] folds = IntStream.range(0, rows).map(i -> i % FOLDS).toArray();
        for (int i = rows - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int swap = folds[i];
            folds[i] = folds[j];
            folds[j] = swap;
        }
        return folds;
    }

    private static Map<Rule, EquationModel> models(EquationSearchResult result, double[][] x, double[] y,
                                                    boolean includeLinear, boolean includeRegularized) {
        var models = new EnumMap<Rule, EquationModel>(Rule.class);
        if (includeLinear) linear(x, y).ifPresent(m -> models.put(Rule.LINEAR, m));
        bounded(result, x, y).ifPresent(r -> models.put(Rule.BOUNDED, r.model()));
        result.parsimonious().or(result::best).ifPresent(r -> models.put(Rule.PARSIMONIOUS, r.model()));
        result.best().ifPresent(r -> models.put(Rule.BEST, r.model()));
        result.relativeErrorSelection().ifPresent(r -> models.put(Rule.RELATIVE, r.model()));
        if (includeRegularized) {
            RegularizedResponseSurfaces.fit(x, y).forEach((name, model) ->
                    models.put(Rule.valueOf(name.toUpperCase(Locale.ROOT)), model));
        }
        return models;
    }

    private static Optional<EquationModel> linear(double[][] x, double[] y) {
        int width = x[0].length;
        double[][] columns = new double[width][y.length];
        double[] means = new double[width];
        for (int j = 0; j < width; j++) {
            for (int i = 0; i < y.length; i++) columns[j][i] = x[i][j];
            means[j] = Arrays.stream(columns[j]).average().orElseThrow();
        }
        double[] slopes = CenteredLeastSquares.solve(columns, y.clone());
        double intercept = Arrays.stream(y).average().orElseThrow();
        for (int j = 0; j < width; j++) intercept = Math.fma(-slopes[j], means[j], intercept);
        if (!Double.isFinite(intercept)) return Optional.empty();
        var formula = ScientificFormula.literal(intercept);
        for (int j = 0; j < width; j++) {
            if (slopes[j] != 0) {
                formula = formula.add(ScientificFormula.literal(slopes[j]).multiply(ScientificFormula.input(j)));
            }
        }
        return Optional.of(new EquationModel("linear", formula.expression(), formula.boundedOperationCount() + 1,
                width + 1, formula));
    }
}
