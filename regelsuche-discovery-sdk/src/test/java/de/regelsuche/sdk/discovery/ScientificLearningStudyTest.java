package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RecursiveFormulaSearch;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentArchive;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentSearch;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificSearchMemory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Fixed cross-task transfer/control panel; never asserts a hoped-for performance gain. */
@EnabledIfSystemProperty(named = "fragment.study", matches = "true")
class ScientificLearningStudyTest {
    private static final EquationCandidateBudget BUDGET = new EquationCandidateBudget(128, 63, 12, 12, 12,
            2_000_000, 16, 0, 7921);
    private static final EquationCandidateBudget DIRECT_BUDGET = new EquationCandidateBudget(BUDGET.maxCandidates(),
            BUDGET.maxNodes(), BUDGET.maxDepth(), BUDGET.maxParameters(), BUDGET.maxIterations(),
            BUDGET.maxEvaluations(), BUDGET.maxPopulation(), 4, BUDGET.seed());
    private static final List<ScientificLawArchive.Unit> UNITS = List.of(ScientificLawArchive.Unit.ANONYMOUS,
            ScientificLawArchive.Unit.ANONYMOUS);
    private record Data(double[][] x, double[] y) {}
    private record Run(EquationSearchResult search, ScientificSearchMemory memory, double milliseconds) {}
    private record TransferPanel(boolean confirmation, String[] arms, int[] seeds,
            ScientificFragmentArchive relevant, ScientificFragmentArchive irrelevant,
            ScientificSearchMemory calibrated) {}

    @Test void pairedTransferAndControls() {
        var relevant = archive(false);
        var irrelevant = archive(true);
        var calibrated = calibrate(relevant);
        var online = ScientificSearchMemory.empty();
        int version = Integer.getInteger("fragment.study.version", 1);
        assertTrue(version >= 1 && version <= 3, "known frozen study version");
        boolean confirmation = version == 3;
        String[] arms = confirmation ? new String[] {"none", "irrelevant", "frozen", "calibrated", "direct"}
                : new String[] {"none", "irrelevant", "frozen", "calibrated", "online"};
        int[] seeds = switch (version) {
            case 2 -> new int[] {2951, 8407};
            case 3 -> new int[] {3163, 9241};
            default -> new int[] {1937, 7331};
        };
        System.out.println("FRAGMENT_VERSION\t" + version);
        System.out.println("FRAGMENT_STUDY\tfamily\tseed\tarm\tselected_nmse\tcoverage_nmse\thit\tcandidates\trefits\tevaluations\tmilliseconds\ttermination\texpression");
        var panel = new TransferPanel(confirmation, arms, seeds, relevant, irrelevant, calibrated);
        for (int family = 0; family < 8; family++) for (int seedIndex = 0; seedIndex < seeds.length; seedIndex++) {
            online = runCase(panel, family, seedIndex, online);
        }
    }

    private static ScientificSearchMemory runCase(TransferPanel panel, int family, int seedIndex,
            ScientificSearchMemory online) {
        int seed = panel.seeds()[seedIndex];
        var fitting = data(family, seed, 96, 1, panel.confirmation());
        var external = data(family, seed ^ 0x58ab37L, 256, 1.25, panel.confirmation());
        for (int order = 0; order < panel.arms().length; order++) {
            int arm = (order + 2 * family + seedIndex) % panel.arms().length;
            boolean learning = !panel.confirmation() && arm == 4;
            var memory = arm == 3 ? panel.calibrated() : learning ? online : ScientificSearchMemory.empty();
            var run = panel.confirmation() && arm == 4 ? runDirect(fitting, memory)
                    : run(fitting, arm == 0 ? null : arm == 1 ? panel.irrelevant() : panel.relevant(), memory, learning);
            if (learning) online = run.memory();
            if (panel.confirmation()) assertEquals(memory, run.memory(), "confirmation memory stays frozen");
            report(family, seed, panel.arms()[arm], run, external);
        }
        return online;
    }

    private static ScientificSearchMemory calibrate(ScientificFragmentArchive archive) {
        var memory = ScientificSearchMemory.empty();
        long evaluations = 0;
        double milliseconds = 0;
        for (int family = 0; family < 6; family++) {
            var run = run(data(family, 83901, 96, 1), archive, memory, true);
            memory = run.memory();
            evaluations += stages(run.search()).stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
            milliseconds += run.milliseconds();
        }
        System.out.printf(Locale.ROOT, "FRAGMENT_CALIBRATION\t6\t%d\t%.3f\t%s%n", evaluations, milliseconds, memory.statistics());
        return memory;
    }

    private static Run run(Data data, ScientificFragmentArchive archive, ScientificSearchMemory memory, boolean learning) {
        ScientificFragmentSearch provider = archive == null ? null
                : RegelsucheDiscovery.fragmentCandidateProvider(archive, UNITS, memory, learning);
        long started = System.nanoTime();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(data.x(), data.y(), EquationSearchOptions.standard(),
                provider == null ? List.of() : List.of(provider), BUDGET);
        return new Run(result, provider == null ? memory : provider.memory(), (System.nanoTime() - started) / 1e6);
    }

    private static Run runDirect(Data data, ScientificSearchMemory memory) {
        long started = System.nanoTime();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(data.x(), data.y(), EquationSearchOptions.standard(),
                List.of(new RecursiveFormulaSearch()), DIRECT_BUDGET);
        return new Run(result, memory, (System.nanoTime() - started) / 1e6);
    }

    private static void report(int family, int seed, String arm, Run run, Data external) {
        var selected = run.search().best().map(r -> r.model());
        double nmse = selected.map(model -> nmse(model, external)).orElse(Double.POSITIVE_INFINITY);
        double coverage = run.search().ranked().stream().mapToDouble(r -> nmse(r.model(), external)).min().orElse(Double.POSITIVE_INFINITY);
        var stages = stages(run.search());
        long candidates = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::proposed).sum();
        long refits = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::refits).sum();
        long evaluations = stages.stream().mapToLong(EquationSearchDiagnostics.Stage::evaluations).sum();
        assertTrue(candidates <= BUDGET.maxCandidates());
        assertTrue(evaluations <= BUDGET.maxEvaluations());
        System.out.printf(Locale.ROOT, "FRAGMENT_STUDY\t%d\t%d\t%s\t%.12g\t%.12g\t%b\t%d\t%d\t%d\t%.3f\t%s\t%s%n",
                family, seed, arm, nmse, coverage, nmse <= 1e-8, candidates, refits, evaluations, run.milliseconds(),
                run.search().diagnostics().termination(), selected.map(EquationModel::expression).orElse("none"));
    }

    private static List<EquationSearchDiagnostics.Stage> stages(EquationSearchResult result) {
        return result.diagnostics().stages().stream().filter(stage -> stage.generator().equals("provider_learned_fragments")
                || stage.generator().equals("recursive_formula")).toList();
    }

    private static ScientificFragmentArchive archive(boolean irrelevant) {
        var entries = new ArrayList<ScientificLawArchive.Entry>();
        var x = ScientificFormula.input(0);
        var y = ScientificFormula.input(1);
        for (int motif = 0; motif < 3; motif++) for (int parent = 0; parent < 2; parent++) {
            var inner = x.multiply(ScientificFormula.literal(parent == 0 ? .6 : .9));
            var fragment = motif(inner, motif, irrelevant);
            var formula = parent == 0 ? fragment.add(y) : fragment.multiply(fragment).add(y);
            entries.add(new ScientificLawArchive.Entry("source-" + irrelevant + "-" + motif + "-" + parent, UNITS,
                    new EquationModel("prior", formula.expression(), formula.boundedOperationCount() + 1, 0, formula)));
        }
        return RegelsucheDiscovery.learnEquationFragments(new ScientificLawArchive(entries),
                ScientificFragmentArchive.Limits.standard()).archive();
    }

    private static ScientificFormula motif(ScientificFormula inner, int motif, boolean irrelevant) {
        if (irrelevant) return switch (motif) { case 0 -> inner.cos().cos(); case 1 -> inner.tanh().sin(); default -> inner.tanh().exp(); };
        return switch (motif) { case 0 -> inner.exp().sin(); case 1 -> inner.sin().exp(); default -> inner.exp().tanh(); };
    }

    private static Data data(int family, long seed, int count, double span) {
        return data(family, seed, count, span, false);
    }

    private static Data data(int family, long seed, int count, double span, boolean confirmation) {
        var random = new Random(seed);
        double[][] x = new double[count][2];
        double[] y = new double[count];
        var shape = motif(ScientificFormula.input(0).multiply(ScientificFormula.literal(.75)), family / 2, false);
        for (int i = 0; i < count; i++) {
            x[i][0] = span * (2 * random.nextDouble() - 1);
            x[i][1] = span * (2 * random.nextDouble() - 1);
            double part = shape.applyAsDouble(x[i]);
            y[i] = confirmation && family < 6 ? confirmationValue(family, part, x[i]) : value(family, part, x[i], random);
        }
        return new Data(x, y);
    }

    private static double confirmationValue(int family, double part, double[] row) {
        return family % 2 == 0 ? .8 + 1.4 * part / (2.4 + row[1] * row[1]) : Math.exp(.35 * part + .2 * row[1]);
    }

    private static double value(int family, double part, double[] row, Random random) {
        if (family == 6) return .7 + 1.4 * row[0] - .3 * row[1];
        if (family == 7) return random.nextGaussian();
        return family % 2 == 0 ? 1.3 + 2.1 * part * row[1] : .4 + 1.2 * part + .7 * row[1] * row[1];
    }

    private static double nmse(EquationModel model, Data data) {
        double mean = Arrays.stream(data.y()).average().orElseThrow();
        double error = 0;
        double variance = 0;
        for (int i = 0; i < data.y().length; i++) {
            double prediction = model.predict(data.x()[i]);
            if (!Double.isFinite(prediction)) return Double.POSITIVE_INFINITY;
            double difference = prediction - data.y()[i];
            double centered = data.y()[i] - mean;
            error += difference * difference;
            variance += centered * centered;
        }
        return error / variance;
    }
}
