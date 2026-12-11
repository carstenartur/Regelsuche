package de.regelsuche.sdk.discovery;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.LogIntegralEquationCandidates;
import de.regelsuche.math.algorithms.scientific.ScalarIntegralSearch;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

/** Extraction equivalence on independent fixtures, without the frozen study's labels or draws. */
class LogIntegralPrototypeEquivalenceTest {
    private static final EquationCandidateBudget BUDGET =
            new EquationCandidateBudget(113, 95, 16, 20, 16, 2_000_000, 32, 1, 2879);

    @Test void formulasCoefficientsRankingErrorsAndAllWorkCountersMatchTheIndependentReference() {
        var standard = LogIntegralEquationCandidates.Limits.standard();
        for (var context : fixtures()) assertEquivalent(context, standard);
    }

    @Test void cappedDisabledInvalidAndCancelledRunsKeepTheSamePartialResultsAndChargedWork() {
        var context = fixture(43, -.4, 1.8, x -> -1.9 * Math.exp(.21 * x * x + .13 * Math.sin(x)),
                List.of(input(0), input(0).sin()));
        for (var limits : List.of(
                new LogIntegralEquationCandidates.Limits(42, 64, 8, 300_000, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 1, 1, 300_000, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 2, 300_000, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 97, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 1, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 20_000, 2317, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 20_000, 2_000_000, 4000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 0, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 0, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 20_000, 0, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 8, 300_000, 20_000, 2_000_000, 0),
                new LogIntegralEquationCandidates.Limits(512, 0, 8, 300_000, 20_000, 2_000_000, 2_000_000),
                new LogIntegralEquationCandidates.Limits(512, 64, 0, 300_000, 20_000, 2_000_000, 2_000_000))) {
            assertEquivalent(context, limits);
        }
        for (var outer : List.of(new EquationCandidateBudget(1, 95, 16, 20, 16, 2_000_000, 32, 1, 2879),
                new EquationCandidateBudget(113, 95, 16, 20, 16, 11, 32, 1, 2879))) {
            assertEquivalent(new EquationCandidateContext(context.measurements(), context.targets(), context.seeds(), outer),
                    LogIntegralEquationCandidates.Limits.standard());
        }
        assertEquivalent(new EquationCandidateContext(new double[][]{{0}, {1}, {1}, {3}, {4}, {5}},
                new double[]{1, 2, 3, 4, 5, 6}, List.of(), BUDGET), LogIntegralEquationCandidates.Limits.standard());
        Thread.currentThread().interrupt();
        try { assertEquivalent(context, LogIntegralEquationCandidates.Limits.standard()); }
        finally { Thread.interrupted(); }
    }

    @Test void studyLogArmsUseProductionWhileTheReferenceHelperKeepsHistoricalOutputFormatting() {
        var product = CalculusStudyArms.create("log_integral");
        var combined = CalculusStudyArms.create("existing_plus_log");
        var reference = CalculusStudyArms.logarithmicIntegralReference();
        var context = fixture(39, .1, 1.7, x -> 1.4 * Math.exp(-.28 * x * x * x), List.of(input(0).pow(literal(2))));
        assertInstanceOf(LogIntegralEquationCandidates.class, product.providers().getFirst());
        assertInstanceOf(LogIntegralEquationCandidates.class, combined.providers().getFirst());
        assertInstanceOf(ScalarIntegralSearch.class, reference.providers().getFirst());
        var expected = reference.providers().getFirst().propose(context).stream().map(ScientificFormula::expression).toList();
        assertEquals(expected, product.providers().getFirst().propose(context).stream().map(ScientificFormula::expression).toList());
        assertEquals(expected, combined.providers().getFirst().propose(context).stream().map(ScientificFormula::expression).toList());
        assertEquals(reference.work().get(), product.work().get());
        assertEquals(reference.work().get(), combined.work().get());
    }

    private static void assertEquivalent(EquationCandidateContext context, LogIntegralEquationCandidates.Limits limits) {
        var referenceLimits = new ScalarIntegralSearch.Limits(limits.maxRows(), limits.maxStructures(), limits.maxProposals(),
                24, 21, limits.maxPreprocessingWork(), limits.maxPrimitiveWork(), limits.maxEvaluations(), limits.maxLinearAlgebraWork());
        var referenceProvider = new ScalarIntegralSearch(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 1, referenceLimits);
        var productProvider = new LogIntegralEquationCandidates(limits);
        assertEquals(referenceProvider.id(), productProvider.id());
        assertEquals(referenceProvider.requiresSingleSeries(), productProvider.requiresSingleSeries());
        var reference = referenceProvider.search(context);
        var product = productProvider.search(context);
        assertEquals(reference.candidates().size(), product.candidates().size());
        for (int i = 0; i < reference.candidates().size(); i++) {
            var expected = reference.candidates().get(i);
            var actual = product.candidates().get(i);
            assertEquals(expected.integrand().portableTree(), actual.integrand().portableTree());
            assertEquals(expected.formula().portableTree(), actual.formula().portableTree());
            assertEquals(expected.formula().expression(), actual.formula().expression());
            assertEquals(expected.screeningNmse(), actual.screeningNmse());
            assertEquals(expected.fittingNmse(), actual.fittingNmse());
        }
        var d = product.diagnostics();
        var comparable = new ScalarIntegralSearch.Diagnostics(ScalarIntegralSearch.Mode.LOGARITHMIC_INTEGRAL, 1,
                d.observationCount(), d.structuresAttempted(), d.primitiveCalls(), d.unsupportedPrimitives(),
                d.domainRejections(), d.fitFailures(), d.linearSystems(), 0, d.preprocessingWork(),
                d.primitiveNodeVisits(), d.evaluations(), d.linearAlgebraWork(),
                ScalarIntegralSearch.Termination.valueOf(d.termination().name()));
        assertEquals(reference.diagnostics(), comparable);
    }

    private static List<EquationCandidateContext> fixtures() {
        return List.of(
                fixture(37, -.9, 1.3, x -> 1.8 * Math.exp(.23 * x * x * x - .31 * x), List.of()),
                fixture(42, -.5, 1.6, x -> -3.1 * Math.exp(.37 * Math.sin(x)) + .0007 * Math.cos(41 * x), List.of(input(0).cos())),
                fixture(34, .2, 2.4, x -> 1.2 * Math.exp(.18 * x * x), List.of(input(0), input(0).sin(), input(0))),
                fixture(29, -2.6, -.4, x -> -1.6 * Math.pow(-x, .43), List.of(literal(1).divide(input(0)))),
                fixture(12, -.3, 1.9, x -> 7.3, List.of(input(0))),
                fixture(13, -.3, 1.9, x -> -7.3, List.of(input(0))),
                fixture(14, -.3, 1.9, x -> 1, List.of(input(0))),
                fixture(15, -.3, 1.9, x -> -1, List.of(input(0))),
                fixture(18, -1, 1, x -> x, List.of()),
                fixture(19, 0, 1, x -> x, List.of()),
                fixture(30, -1.1, 1.7, x -> Math.exp(.14 * x), List.of(literal(1).divide(input(0)), input(0).tanh())));
    }

    private static EquationCandidateContext fixture(int rows, double lower, double upper, DoubleUnaryOperator function,
                                                     List<ScientificFormula> seeds) {
        double[][] x = new double[rows][1];
        double[] y = new double[rows];
        for (int i = 0; i < rows; i++) {
            double fraction = i == 0 || i == rows - 1 ? i / (double) (rows - 1)
                    : (i + .11 * Math.cos(1.9 * i)) / (rows - 1);
            // Reversed rows also exercise the sorting ledger and first-observation sign.
            int row = rows - 1 - i;
            x[row][0] = lower + (upper - lower) * fraction;
            y[row] = function.applyAsDouble(x[row][0]);
        }
        return new EquationCandidateContext(x, y, seeds, BUDGET);
    }
}
