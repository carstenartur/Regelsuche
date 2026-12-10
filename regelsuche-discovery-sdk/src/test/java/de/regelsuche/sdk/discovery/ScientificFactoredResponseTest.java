package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificFactoredResponseTest {
    @Test
    void recoversChangingAmplitudeWithUnknownRateFrequencyAndPhase() {
        var random = new SplittableRandom(82041L);
        double[][] x = new double[480][2];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = i % 16 == 0 ? 0 : random.nextDouble(-3, 3);
            x[i][1] = random.nextDouble(-2, 5);
            y[i] = law(x[i]);
        }
        var options = EquationSearchOptions.standard().withFactoredResponses();
        var selected = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options)
                .relativeErrorSelection().orElseThrow().model();
        for (int i = 0; i < 200; i++) {
            double[] point = {random.nextDouble(-5, 5), random.nextDouble(5, 9)};
            assertEquals(law(point), selected.predict(point), 1e-6, selected::expression);
        }
    }

    private static double law(double[] x) {
        return x[0] * (3.2 - 0.7 * Math.exp(-0.33 * x[1]) + 1.4 * Math.sin(4.2 * x[1] - 0.45));
    }

    @Test
    void executesJointlyFittedDriftAndSignedAmplitudeOnIncomingMeasurements() {
        var random = new SplittableRandom(571327L);
        double[][] rows = new double[384][2];
        double[] targets = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            rows[i][0] = random.nextDouble(-2.0, 2.0);
            rows[i][1] = random.nextDouble(0.0, 8.0);
            targets[i] = modulatedValue(rows[i]);
        }
        var options = EquationSearchOptions.standard().withModulatedHarmonics();
        var selected = RegelsucheDiscovery.discoverEquationsWithOptions(rows, targets, options)
                .relativeErrorSelection().orElseThrow().model();
        var plan = RegelsucheDiscovery.prepareEquation(selected);
        assertTrue(plan.sourceOperations().isPresent(), selected::expression);
        var evaluate = plan.newEvaluator();
        for (int i = 0; i < 96; i++) {
            double[] next = {random.nextDouble(-3.5, 3.5), random.nextDouble(8.0, 12.0)};
            double prediction = evaluate.applyAsDouble(next);
            assertEquals(modulatedValue(next), prediction, 1e-5, selected::expression);
            assertEquals(Double.doubleToLongBits(selected.predict(next)), Double.doubleToLongBits(prediction));
        }
    }

    private static double modulatedValue(double[] x) {
        return 4.0 - 0.29 * x[0] + (0.35 + 1.26 * x[0]) * Math.sin(1.73 * x[1] + 0.42);
    }

    @Test
    void shortDecimalPeerKeepsTheOriginalFitInThePortfolio() {
        double slope = -3.14729;
        double[][] x = new double[96][1];
        double[] y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = (i + 1) / 32.0;
            y[i] = (slope - 8 * Math.ulp(slope)) * x[i][0];
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                x, y, EquationSearchOptions.standard().withShortDecimalCoefficients());
        var pair = result.coefficientComparisons().stream()
                .filter(p -> p.restricted().model().family().equals("short_decimal_scale"))
                .findFirst().orElseThrow();
        assertTrue(result.ranked().contains(pair.unrestricted()));
        assertTrue(result.ranked().contains(pair.restricted()));
        double[] next = {4.0};
        assertNotEquals(4 * slope, pair.unrestricted().model().predict(next));
        assertEquals(4 * slope, pair.restricted().model().predict(next));
    }

    @Test
    void compilesAnInnerShiftWithoutEnablingOlderCoordinateProfiles() {
        var random = new SplittableRandom(8173);
        var x = new double[160][2];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(.5, 2.5);
            x[i][1] = random.nextDouble(.5, 2.5);
            y[i] = 1.73 * Math.log(x[i][0] / x[i][1] + .4783) - .312;
        }
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(
                x, y, EquationSearchOptions.standard().withInnerCoordinateCoefficients());
        var model = result.ranked().stream().map(r -> r.model())
                .filter(m -> m.family().equals("inner_coordinate")).findFirst().orElseThrow();
        var evaluate = RegelsucheDiscovery.prepareEquation(model).newEvaluator();
        var next = new double[]{4.5, .25};
        assertEquals(1.73 * Math.log(18 + .4783) - .312, evaluate.applyAsDouble(next), 1e-10);
        assertEquals(model.predict(next), evaluate.applyAsDouble(next));
    }

    @Test
    void discoveredSharedArgumentUsesFewerOperationsAndPreservesEveryPredictionBit() {
        var random = new SplittableRandom(10313);
        var x = new double[160][2];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = random.nextDouble(.6, 2.6);
            x[i][1] = random.nextDouble(.6, 2.6);
            double z = x[i][0] + Math.sin(x[i][1]);
            y[i] = 1.35 * z + .83 * Math.log(z) - .44;
        }
        var standard = EquationSearchOptions.standard();
        assertFalse(standard.structures().contains(EquationSearchOptions.Structure.SHARED_SUBEXPRESSIONS));
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, standard.withSharedSubexpressions());
        var model = result.ranked().stream().map(r -> r.model())
                .filter(m -> m.family().equals("shared_coordinate")).findFirst().orElseThrow();
        var plan = RegelsucheDiscovery.prepareEquation(model);
        assertEquals(PreparedEquation.Representation.SHARED_PLAN, plan.representation(), model::expression);
        assertTrue(plan.selectedOperations().orElseThrow() < plan.sourceOperations().orElseThrow());
        var evaluate = plan.newEvaluator();
        for (int i = 0; i < 64; i++) {
            double[] next = {random.nextDouble(3, 5), random.nextDouble(.1, .5)};
            double z = next[0] + Math.sin(next[1]);
            double prediction = evaluate.applyAsDouble(next);
            assertEquals(1.35 * z + .83 * Math.log(z) - .44, prediction, 1e-9);
            assertEquals(Double.doubleToRawLongBits(model.predict(next)), Double.doubleToRawLongBits(prediction));
        }
    }

    @Test
    void addedStructuresAreImmutableAndCompositionPreservesOptions() {
        var structures = EnumSet.of(EquationSearchOptions.Structure.COUPLED_TERMS);
        var initial = new EquationSearchOptions(false, false, Optional.empty(), Optional.empty(),
                false, false, false, structures);
        var options = initial.withSimpleExponentHypotheses().withFactoredResponses().withOutputPowers().withImplicitPowerRelations()
                .withOuterFunctions().withForwardSearch().withSeparableConstraints().withDynamicSignalDiagnostics()
                .withJointFrequencies().withConditionFrequencyLaws().withSimpleConstants().withNestedArguments()
                .withResidualRefinement().withModulatedHarmonics().withComposedCoordinateLaws();
        structures.clear();
        assertEquals(1, initial.structures().size());
        var allStructures = EnumSet.allOf(EquationSearchOptions.Structure.class);
        assertFalse(options.structures().contains(EquationSearchOptions.Structure.JOINT_COORDINATE_PAIRS));
        assertFalse(options.withJointCoordinatePairs().structures().contains(EquationSearchOptions.Structure.EXACT_OBSERVED_POLYNOMIALS));
        assertEquals(allStructures, options.withJointCoordinatePairs().withExactObservedPolynomials()
                .withExactMultivariatePolynomials().withRecombinedResponses().withExtrapolationSelection()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withSymbolicCoefficientRecovery().withTranslatedResponses()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withMultiCoordinateLaws().withSearchDiagnostics()
                .withStableFormulaCandidates().withTransientFitting().structures());
        assertTrue(options.signalDiagnostics() && options.dynamicSignalDiagnostics() && options.outputPowers());
        assertTrue(EquationSearchOptions.standard().structures().isEmpty());
        var broad = EquationSearchOptions.broadSearch();
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.COMPOSED_COORDINATE_LAWS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.RECOMBINED_RESPONSES));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.ROBUST_FITTING));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.TRANSIENT_FITTING));
        assertEquals(EnumSet.of(EquationSearchOptions.Structure.ROBUST_FITTING, EquationSearchOptions.Structure.TRANSIENT_FITTING),
                EquationSearchOptions.standard().withTransientFitting().structures());
        assertEquals(EnumSet.of(EquationSearchOptions.Structure.ROBUST_FITTING),
                EquationSearchOptions.standard().withRobustFitting().structures());
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.EXTRAPOLATION_SELECTION));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.EXPANDED_COORDINATE_LAWS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.PROJECTED_COORDINATE_LAWS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.SHORT_DECIMAL_COEFFICIENTS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.SYMBOLIC_COEFFICIENT_RECOVERY));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.TRANSLATED_RESPONSES));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.NESTED_COORDINATE_LAWS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.INNER_COORDINATE_COEFFICIENTS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.SHARED_SUBEXPRESSIONS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.MULTI_COORDINATE_LAWS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.SEARCH_DIAGNOSTICS));
        assertFalse(broad.structures().contains(EquationSearchOptions.Structure.STABLE_FORMULA_CANDIDATES));
        assertEquals(Set.of(EquationSearchOptions.Structure.SHARED_SUBEXPRESSIONS),
                EquationSearchOptions.standard().withSharedSubexpressions().structures());
        assertEquals(Set.of(EquationSearchOptions.Structure.INNER_COORDINATE_COEFFICIENTS),
                EquationSearchOptions.standard().withInnerCoordinateCoefficients().structures());
        assertEquals(options.structures(), broad.withComposedCoordinateLaws().structures());
        assertEquals(allStructures, broad.withJointCoordinatePairs().withExactObservedPolynomials()
                .withExactMultivariatePolynomials().withRecombinedResponses().withExtrapolationSelection()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withSymbolicCoefficientRecovery().withTranslatedResponses()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withMultiCoordinateLaws().withSearchDiagnostics()
                .withStableFormulaCandidates().withTransientFitting().structures());
    }
}
