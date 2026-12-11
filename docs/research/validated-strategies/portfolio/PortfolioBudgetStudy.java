package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Frozen research runner. Family identity and external labels never enter providers. */
public final class PortfolioBudgetStudy {
    private static final EquationCandidateBudget BUDGET =
            new EquationCandidateBudget(32, 63, 12, 12, 0, 10_000, 32, 0, 8609);
    private static final long[] SEEDS = {13007, 41011};
    private static final String[] PORTFOLIOS = {"nested_only", "powers_then_nested", "nested_then_powers"};
    private static final ScientificFormula.Op[] OPERATIONS = {
        ScientificFormula.Op.SIN, ScientificFormula.Op.COS, ScientificFormula.Op.TANH, ScientificFormula.Op.EXP};

    private PortfolioBudgetStudy() {}
    private record Case(String name, int family, double noise) {}
    private record Data(double[][] x, double[] y) {}
    private record Score(double nmse, int finite) {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("expected output directory");
        var output = Path.of(args[0]);
        Files.createDirectories(output);
        warmup();
        try (var runs = writer(output, "runs.tsv");
             var candidates = writer(output, "candidates.tsv");
             var external = writer(output, "external.tsv");
             var stages = writer(output, "stages.tsv")) {
            row(runs, "set_id", "case", "seed", "portfolio", "allocation", "candidate_ceiling", "evaluation_ceiling",
                    "proposed", "refits", "evaluations", "candidate_count", "external_predictions", "termination", "milliseconds");
            row(candidates, "set_id", "candidate_id", "family", "expression", "complexity", "interior_nmse", "edge_nmse",
                    "selection_score", "interior_relative_tail", "edge_relative_tail", "production", "parsimonious");
            row(external, "set_id", "candidate_id", "interpolation_nmse", "extrapolation_nmse", "interpolation_finite", "extrapolation_finite");
            row(stages, "set_id", "provider", "candidate_allowance", "evaluation_allowance", "proposed", "refits", "accepted",
                    "evaluations", "unspent_candidates", "unspent_evaluations", "callback_nanoseconds");
            for (var testCase : cases()) for (int seedIndex = 0; seedIndex < SEEDS.length; seedIndex++) {
                long seed = SEEDS[seedIndex];
                var data = data(testCase, seed, 96, false, true);
                var interpolation = data(testCase, seed ^ 0x18a52d71L, 256, false, false);
                var extrapolation = data(testCase, seed ^ 0x46bce903L, 256, true, false);
                run(testCase, seed, data, interpolation, extrapolation, "baseline", EquationCandidateBudget.Allocation.SEQUENTIAL,
                        runs, candidates, external, stages);
                for (int portfolio = 0; portfolio < PORTFOLIOS.length; portfolio++) for (int order = 0; order < 2; order++) {
                    var mode = (seedIndex + portfolio + order) % 2 == 0
                            ? EquationCandidateBudget.Allocation.SEQUENTIAL : EquationCandidateBudget.Allocation.FAIR;
                    run(testCase, seed, data, interpolation, extrapolation, PORTFOLIOS[portfolio], mode,
                            runs, candidates, external, stages);
                }
            }
        }
    }

    private static List<Case> cases() {
        var result = new ArrayList<Case>();
        String[] names = {"nested_early", "nested_middle", "nested_late"};
        for (int family = 0; family < names.length; family++) {
            result.add(new Case(names[family] + "_clean", family, 0));
            result.add(new Case(names[family] + "_noisy", family, 0.03));
        }
        result.add(new Case("affine", 3, 0));
        result.add(new Case("cubic", 4, 0));
        result.add(new Case("noise", 5, 0));
        return result;
    }

    private static void warmup() {
        var warmup = data(new Case("warmup", 3, 0), 9079, 48, false, true);
        ScientificEquationSearch.discover(warmup.x, warmup.y);
        for (var portfolio : PORTFOLIOS) for (var allocation : EquationCandidateBudget.Allocation.values()) {
            discover(warmup, providers(portfolio), allocation);
        }
    }

    private static void run(Case testCase, long seed, Data data, Data interpolation, Data extrapolation,
                            String portfolio, EquationCandidateBudget.Allocation allocation,
                            PrintWriter runs, PrintWriter candidates, PrintWriter external, PrintWriter stages) {
        String id = testCase.name + ":" + seed + ":" + portfolio + ":" + allocation;
        var providers = providers(portfolio);
        long start = System.nanoTime();
        var result = discover(data, providers, allocation);
        double milliseconds = (System.nanoTime() - start) / 1e6;
        var extra = result.diagnostics().stages().stream().filter(stage -> stage.generator().startsWith("provider_")).toList();
        long proposed = extra.stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
        long refits = extra.stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
        long evaluations = extra.stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
        if (proposed > BUDGET.maxCandidates() || evaluations > BUDGET.maxEvaluations()) {
            throw new IllegalStateException("global work ceiling exceeded");
        }
        row(runs, id, testCase.name, seed, portfolio, allocation, BUDGET.maxCandidates(), BUDGET.maxEvaluations(),
                proposed, refits, evaluations, result.ranked().size(), (long) result.ranked().size() * 512,
                result.diagnostics().termination(), milliseconds);
        writeStages(id, providers, extra, stages);
        int selected = result.best().map(result.ranked()::indexOf).orElse(-1);
        int parsimonious = result.parsimonious().map(result.ranked()::indexOf).orElse(selected);
        for (int index = 0; index < result.ranked().size(); index++) {
            var candidate = result.ranked().get(index);
            var model = candidate.model();
            row(candidates, id, index, model.family(), model.expression(), model.complexity(), candidate.interiorNmse(),
                    candidate.edgeNmse(), candidate.selectionScore(), candidate.interiorRelativeTailError(),
                    candidate.edgeRelativeTailError(), index == selected, index == parsimonious);
            var inside = score(model, interpolation);
            var outside = score(model, extrapolation);
            row(external, id, index, inside.nmse, outside.nmse, inside.finite, outside.finite);
        }
    }

    private static EquationSearchResult discover(Data data, List<TrackedProvider> providers,
                                                 EquationCandidateBudget.Allocation allocation) {
        List<EquationCandidateProvider> callbacks = new ArrayList<>(providers);
        return ScientificEquationSearch.discoverWithOptions(data.x, data.y, EquationSearchOptions.standard(),
                callbacks, BUDGET.withAllocation(allocation));
    }

    private static void writeStages(String id, List<TrackedProvider> providers,
                                     List<EquationSearchDiagnostics.Stage> stages, PrintWriter output) {
        for (var provider : providers) {
            var actual = stages.stream().filter(stage -> stage.generator().equals("provider_" + provider.id())).findFirst();
            int candidates = provider.allowance == null ? 0 : provider.allowance.maxCandidates();
            long evaluations = provider.allowance == null ? 0 : provider.allowance.maxEvaluations();
            long attempted = actual.map(EquationSearchDiagnostics.Stage::proposed).orElse(0L);
            long evaluated = actual.map(EquationSearchDiagnostics.Stage::evaluations).orElse(0L);
            row(output, id, provider.id(), candidates, evaluations, attempted,
                    actual.map(EquationSearchDiagnostics.Stage::refits).orElse(0L),
                    actual.map(EquationSearchDiagnostics.Stage::accepted).orElse(0L), evaluated,
                    candidates - attempted, evaluations - evaluated, provider.callbackNanos);
        }
    }

    private static List<TrackedProvider> providers(String portfolio) {
        return switch (portfolio) {
            case "baseline" -> List.of();
            case "nested_only" -> List.of(new TrackedProvider("nested"));
            case "powers_then_nested" -> List.of(new TrackedProvider("powers"), new TrackedProvider("nested"));
            case "nested_then_powers" -> List.of(new TrackedProvider("nested"), new TrackedProvider("powers"));
            default -> throw new IllegalArgumentException("unknown portfolio");
        };
    }

    private static final class TrackedProvider implements EquationCandidateProvider {
        private final String id;
        private EquationCandidateBudget allowance;
        private long callbackNanos;

        private TrackedProvider(String id) { this.id = id; }
        @Override public String id() { return id; }
        @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
            long start = System.nanoTime();
            allowance = context.budget();
            var result = new ArrayList<ScientificFormula>();
            var input = ScientificFormula.input(0);
            if (id.equals("nested")) {
                for (var inner : OPERATIONS) for (var outer : OPERATIONS) {
                    if (result.size() < allowance.maxCandidates()) result.add(input.unary(inner).unary(outer));
                }
            } else {
                for (int power = 2; power <= 41 && result.size() < allowance.maxCandidates(); power++) {
                    result.add(input.pow(ScientificFormula.literal(power)));
                }
            }
            callbackNanos = Math.max(0, System.nanoTime() - start);
            return List.copyOf(result);
        }
    }

    private static Data data(Case testCase, long seed, int count, boolean extrapolation, boolean discovery) {
        var inputs = new Random(seed);
        var noise = new Random(seed ^ 0x731ad42bL);
        var x = new double[count][1];
        var y = new double[count];
        for (int row = 0; row < count; row++) {
            x[row][0] = extrapolation ? (inputs.nextBoolean() ? 1 : -1) * (1.4 + 0.7 * inputs.nextDouble())
                    : 1.4 * (2 * inputs.nextDouble() - 1);
            y[row] = value(testCase.family, x[row][0], noise);
        }
        if (discovery && testCase.noise > 0) {
            double mean = Arrays.stream(y).average().orElseThrow();
            double sigma = testCase.noise * Math.sqrt(Arrays.stream(y).map(value -> (value - mean) * (value - mean)).average().orElseThrow());
            for (int row = 0; row < count; row++) y[row] += sigma * noise.nextGaussian();
        }
        return new Data(x, y);
    }

    private static double value(int family, double x, Random noise) {
        return switch (family) {
            case 0 -> 0.3 + 1.1 * Math.cos(Math.sin(x));
            case 1 -> -0.2 + 0.8 * Math.cos(Math.cos(x));
            case 2 -> 0.4 + 1.3 * Math.exp(Math.tanh(x));
            case 3 -> 0.5 - 0.9 * x;
            case 4 -> 0.2 + 0.6 * x * x * x;
            case 5 -> noise.nextGaussian();
            default -> throw new IllegalArgumentException("unknown panel family");
        };
    }

    private static Score score(EquationModel model, Data data) {
        double mean = Arrays.stream(data.y).average().orElseThrow();
        double variance = 0;
        double error = 0;
        int finite = 0;
        for (int row = 0; row < data.y.length; row++) {
            double prediction = model.predict(data.x[row]);
            if (Double.isFinite(prediction)) finite++;
            double residual = data.y[row] - prediction;
            error += residual * residual;
            double centered = data.y[row] - mean;
            variance += centered * centered;
        }
        double nmse = error / variance;
        return new Score(finite == data.y.length && Double.isFinite(nmse) ? nmse : Double.POSITIVE_INFINITY, finite);
    }

    private static PrintWriter writer(Path output, String name) throws IOException {
        return new PrintWriter(Files.newBufferedWriter(output.resolve(name), StandardCharsets.UTF_8));
    }

    private static void row(PrintWriter writer, Object... fields) {
        writer.println(String.join("\t", Arrays.stream(fields).map(Object::toString)
                .map(value -> value.replace('\t', ' ').replace('\n', ' ')).toList()));
    }
}
