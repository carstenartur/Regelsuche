package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Uses the shared holdout validator directly, without fitting already-fitted research models twice. */
@EnabledIfSystemProperty(named = "balanced.study", matches = ".+")
class BalancedFormulaStudyTest {
    private static final EquationCandidateBudget BUDGET = EquationCandidateBudget.standard();

    @Test void compareHistoricalAndFreshPanelsWithOneCommonSearchLedger() {
        boolean historical = System.getProperty("balanced.study").equals("historical");
        int[] seeds = historical ? new int[]{1949, 3911, 7177} : new int[]{12011, 12037};
        int count = historical ? 6 : 9;
        for (int family = 0; family < count; family++) for (int index = 0; index < seeds.length; index++) {
            compareCase(historical, family, seeds[index], index);
        }
    }

    private static void compareCase(boolean historical, int family, int seed, int index) {
        var observations = historical ? historical(family, seed, 120, 1)
                : ProjectedResponseStudyTest.data(family, seed, 144, 1, false);
        var interpolation = historical ? historical(family, seed ^ 0x72a4d39L, 512, 1)
                : ProjectedResponseStudyTest.data(family, seed ^ 0x72a4d39L, 256, 1, false);
        var extrapolation = historical ? historical(family, seed ^ 0x71a4d39L, 512, 1.4)
                : ProjectedResponseStudyTest.data(family, seed ^ 0x71a4d39L, 256, 1.4, false);
        var capture = new Capture();
        long baseStart = System.nanoTime();
        var base = ScientificEquationSearch.discoverWithOptions(observations.x(), observations.y(),
                EquationSearchOptions.standard(), List.of(capture), BUDGET);
        double baseMillis = (System.nanoTime() - baseStart) / 1e6;
        int[][] folds = ValidationDesign.split(observations.x());
        for (int turn = 0; turn < 3; turn++) {
            int arm = (turn + index) % 3;
            long start = System.nanoTime();
            var result = arm == 0 ? RecursiveFormulaSearch.search(capture.context)
                    : BalancedFormulaResearch.search(capture.context, arm == 1 ? BalancedFormulaResearch.Mode.BALANCED : BalancedFormulaResearch.Mode.WARM);
            var ranked = new ArrayList<>(base.ranked());
            ranked.addAll(ModelValidation.rank(result.models(), observations.x(), observations.y(), folds[1], folds[2]));
            ranked.sort(ModelValidation.ORDER);
            double extraMillis = (System.nanoTime() - start) / 1e6;
            var selected = ranked.getFirst().model();
            double inside = ProjectedResponseStudyTest.nmse(selected, interpolation);
            double outside = ProjectedResponseStudyTest.nmse(selected, extrapolation);
            double oracle = ranked.stream().map(RankedEquation::model).mapToDouble(model -> Math.max(
                    ProjectedResponseStudyTest.nmse(model, interpolation), ProjectedResponseStudyTest.nmse(model, extrapolation)))
                    .min().orElse(Double.POSITIVE_INFINITY);
            assertTrue(result.proposed() <= BUDGET.maxCandidates());
            assertTrue(result.evaluations() <= BUDGET.maxEvaluations());
            System.out.printf(Locale.ROOT, "BALANCED_STUDY\t%s\t%d\t%d\t%s\t%.12g\t%.12g\t%.12g\t%d\t%d\t%d\t%s\t%.3f\t%.3f\t%s%n",
                    historical ? "historical" : "development", family, seed, arm == 0 ? "legacy" : arm == 1 ? "balanced" : "warm",
                    inside, outside, oracle, result.proposed(), result.evaluations(), result.generations(),
                    result.termination(), baseMillis, extraMillis, selected.expression());
            System.out.printf(Locale.ROOT, "BALANCED_MODEL_METRICS\t%s\t%d\t%d\t%s\t%d\t%d\t%s%n",
                    historical ? "historical" : "development", family, seed, arm == 0 ? "legacy" : arm == 1 ? "balanced" : "warm",
                    selected.complexity(), selected.fittedParameterCount(), selected.expression());
        }
    }

    private static final class Capture implements EquationCandidateProvider {
        private EquationCandidateContext context;
        @Override public String id() { return "research_seed_capture"; }
        @Override public List<ScientificFormula> propose(EquationCandidateContext snapshot) { context = snapshot; return List.of(); }
    }

    private static ProjectedResponseStudyTest.Data historical(int family, long seed, int count, double span) {
        var random = new Random(seed);
        var x = new double[count][3];
        var y = new double[count];
        for (int i = 0; i < count; i++) {
            for (int j = 0; j < 3; j++) x[i][j] = span * (2 * random.nextDouble() - 1);
            double a = x[i][0], b = x[i][1], c = x[i][2];
            y[i] = switch (family) {
                case 0 -> Math.exp(Math.sin(1.2 * a) + .4 * b);
                case 1 -> .4 + 1.6 * Math.tanh(a + b * c);
                case 2 -> -.7 + 1.1 * Math.cos(a + Math.log(2.2 + b * c));
                case 3 -> 1 / (2.4 + Math.sin(a + b) * Math.cos(c));
                case 4 -> .3 + 1.2 * a - .4 * b + .9 * c;
                case 5 -> random.nextGaussian();
                default -> throw new IllegalArgumentException("unknown historical family");
            };
        }
        return new ProjectedResponseStudyTest.Data(x, y);
    }
}
