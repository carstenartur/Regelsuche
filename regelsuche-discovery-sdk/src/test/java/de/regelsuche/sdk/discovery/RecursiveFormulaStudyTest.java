package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RecursiveFormulaSearch;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Frozen paired mechanism comparison; prints every signal and control, including regressions. */
@EnabledIfSystemProperty(named = "recursive.study", matches = "true")
class RecursiveFormulaStudyTest {
    private static final EquationCandidateBudget BUDGET = EquationCandidateBudget.standard();
    private record Data(double[][] x, double[] y) {}

    @Test void compareFrozenPanelWithTheSameWorkCeilings() {
        var warmup = data(4, 919, 48, 1);
        run(warmup, false);
        run(warmup, true);
        System.out.println("RECURSIVE_STUDY\tfamily\tseed\tarm\tselected_family\tselected_nmse\tcoverage_nmse\thit\tproposed\trefits\tevaluations\tnew_validated\ttermination\tmilliseconds\texpression");
        int[] seeds = {1949, 3911, 7177};
        for (int family = 0; family < 6; family++) for (int index = 0; index < seeds.length; index++) {
            int seed = seeds[index];
            var fitting = data(family, seed, 120, 1);
            var external = data(family, seed ^ 0x71a4d39L, 512, 1.4);
            for (int order = 0; order < 2; order++) {
                boolean recursive = (order + index) % 2 == 1;
                long started = System.nanoTime();
                var result = run(fitting, recursive);
                double milliseconds = (System.nanoTime() - started) / 1e6;
                var chosen = result.best().map(r -> r.model());
                double error = chosen.map(model -> nmse(model, external)).orElse(Double.POSITIVE_INFINITY);
                double coverage = result.ranked().stream().mapToDouble(r -> nmse(r.model(), external)).min().orElse(Double.POSITIVE_INFINITY);
                var stages = result.diagnostics().stages().stream().filter(stage -> stage.generator().equals("recursive_formula")
                        || stage.generator().equals("provider_one_step")).toList();
                long candidates = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
                long refits = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
                long evaluations = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
                long validated = result.ranked().stream().filter(r -> r.model().family().equals("recursive_formula")
                        || r.model().family().equals("provider_one_step")).count();
                assertTrue(candidates <= BUDGET.maxCandidates());
                assertTrue(evaluations <= BUDGET.maxEvaluations());
                System.out.printf(Locale.ROOT, "RECURSIVE_STUDY\t%d\t%d\t%s\t%s\t%.12g\t%.12g\t%b\t%d\t%d\t%d\t%d\t%s\t%.3f\t%s%n",
                        family, seed, recursive ? "recursive" : "one_step", chosen.map(EquationModel::family).orElse("none"),
                        error, coverage, error <= 1e-8, candidates, refits, evaluations, validated,
                        result.diagnostics().termination(), milliseconds, chosen.map(EquationModel::expression).orElse("none"));
            }
        }
    }

    private static EquationSearchResult run(Data data, boolean recursive) {
        EquationCandidateProvider provider = recursive ? new RecursiveFormulaSearch() : new OneStepProvider();
        return RegelsucheDiscovery.discoverEquationsWithOptions(data.x, data.y, EquationSearchOptions.standard(), List.of(provider), BUDGET);
    }

    /** Same fitting-only seeds and typed primitive operators, expanded once at the root only. */
    private static final class OneStepProvider implements EquationCandidateProvider {
        @Override public String id() { return "one_step"; }
        @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
            var seeds = new ArrayList<ScientificFormula>();
            for (int j = 0; j < context.featureCount(); j++) seeds.add(ScientificFormula.input(j));
            seeds.addAll(context.seeds());
            var proposals = new ArrayList<ScientificFormula>();
            for (var seed : seeds) append(proposals, seed, context);
            for (int operation = 0; operation < 7; operation++) for (var seed : seeds) {
                var proposal = switch (operation) {
                    case 0 -> seed.sin();
                    case 1 -> seed.cos();
                    case 2 -> seed.tanh();
                    case 3 -> seed.exp();
                    case 4 -> seed.log();
                    case 5 -> seed.sqrt();
                    default -> seed.abs();
                };
                append(proposals, proposal, context);
            }
            for (int operation = 0; operation < 4; operation++) for (var seed : seeds) for (int column = 0; column < context.featureCount(); column++) {
                var other = ScientificFormula.input(column);
                var proposal = switch (operation) {
                    case 0 -> seed.multiply(other);
                    case 1 -> seed.add(other);
                    case 2 -> seed.subtract(other);
                    default -> seed.divide(other);
                };
                append(proposals, proposal, context);
            }
            return List.copyOf(proposals);
        }

        private static void append(List<ScientificFormula> proposals, ScientificFormula formula, EquationCandidateContext context) {
            if (proposals.size() < context.budget().maxCandidates()) proposals.add(formula);
        }
    }

    private static Data data(int family, long seed, int count, double span) {
        var random = new Random(seed);
        var x = new double[count][3];
        var y = new double[count];
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < 3; j++) x[i][j] = span * (2 * random.nextDouble() - 1);
            double a = x[i][0], b = x[i][1], c = x[i][2];
            y[i] = switch (family) {
                case 0 -> Math.exp(Math.sin(1.2 * a) + 0.4 * b);
                case 1 -> 0.4 + 1.6 * Math.tanh(a + b * c);
                case 2 -> -0.7 + 1.1 * Math.cos(a + Math.log(2.2 + b * c));
                case 3 -> 1 / (2.4 + Math.sin(a + b) * Math.cos(c));
                case 4 -> 0.3 + 1.2 * a - 0.4 * b + 0.9 * c;
                case 5 -> random.nextGaussian();
                default -> throw new IllegalArgumentException("unknown panel family");
            };
        }
        return new Data(x, y);
    }

    private static double nmse(EquationModel model, Data data) {
        double mean = Arrays.stream(data.y).average().orElseThrow();
        double variance = 0;
        double error = 0;
        for (int i = 0; i < data.y.length; i++) {
            double predicted = model.predict(data.x[i]);
            if (!Double.isFinite(predicted)) return Double.POSITIVE_INFINITY;
            double residual = data.y[i] - predicted;
            double centered = data.y[i] - mean;
            error += residual * residual;
            variance += centered * centered;
        }
        return error / variance;
    }
}
