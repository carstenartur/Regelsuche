package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.scientific.ScientificLearningCodec;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.EquationCandidateProvider;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificConstraintSelection;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificFormulaConstraints;
import de.regelsuche.math.algorithms.scientific.ScientificFragmentArchive;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificSearchMemory;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ScientificLearningDiscoveryTest {
    @Test void priorFragmentsPersistAndReenterTheCommonSdkFitPath() {
        var x = ScientificFormula.input(0);
        var part = x.sin().exp();
        var learned = RegelsucheDiscovery.learnEquationFragments(new ScientificLawArchive(List.of(
                entry("prior-1", part.add(x)), entry("prior-2", part.multiply(x)))), ScientificFragmentArchive.Limits.standard());
        var saved = RegelsucheDiscovery.encodeScientificLearning(new ScientificLearningCodec.Snapshot(
                learned.archive(), ScientificSearchMemory.empty()));
        var restored = RegelsucheDiscovery.decodeScientificLearning(saved);
        var provider = RegelsucheDiscovery.fragmentCandidateProvider(restored.fragments(),
                List.of(ScientificLawArchive.Unit.ANONYMOUS), restored.memory(), true);
        double[][] inputs = rows();
        var targets = java.util.Arrays.stream(inputs).mapToDouble(row -> 1.7 + 2.3 * part.applyAsDouble(row)).toArray();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(inputs, targets, EquationSearchOptions.standard(),
                List.of(provider), new EquationCandidateBudget(48, 63, 12, 12, 16, 1_000_000, 16, 0, 37));
        assertTrue(result.ranked().stream().anyMatch(r -> r.model().family().equals("provider_learned_fragments")
                && Math.max(r.interiorNmse(), r.edgeNmse()) < 1e-8));
        assertFalse(provider.memory().statistics().isEmpty());
    }

    @Test void constrainedSdkSelectionCertifiesTheActuallyFittedPredictor() {
        var formula = ScientificFormula.input(0).multiply(ScientificFormula.input(0)).add(ScientificFormula.literal(1));
        EquationCandidateProvider provider = new EquationCandidateProvider() {
            @Override public String id() { return "quadratic_proposal"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return List.of(formula); }
        };
        var inputs = rows();
        var targets = java.util.Arrays.stream(inputs).mapToDouble(formula).toArray();
        var policy = new ScientificConstraintSelection.Policy(List.of(new BernsteinPositivity.Interval(
                ExactRational.NEGATIVE_ONE, ExactRational.ONE)), new ScientificFormulaConstraints.Requirements(true, List.of()),
                4, 128, new IterationLimits(2_000_000, 50_000, 10_000));
        var result = RegelsucheDiscovery.discoverConstrainedEquations(inputs, targets, EquationSearchOptions.standard(),
                List.of(provider), EquationCandidateBudget.standard(), policy);
        assertTrue(result.prediction().isPresent());
        for (var candidate : result.ranked()) {
            var checked = result.checks().stream().filter(c -> c.model() == candidate.model()).findFirst().orElseThrow();
            assertEquals(ScientificFormulaConstraints.Status.CERTIFIED, checked.constraints().status());
            assertTrue(ScientificFormulaConstraints.verify(candidate.model().archiveFormula().orElseThrow(), policy.box(),
                    policy.requirements(), checked.constraints(), policy.limits()).valid());
        }
    }

    @Test void newPortableUnariesRemainOutsideRationalCertificatesAndConstrainedPredictions() {
        var policy = new ScientificConstraintSelection.Policy(List.of(new BernsteinPositivity.Interval(
                ExactRational.NEGATIVE_ONE, ExactRational.ONE)), ScientificFormulaConstraints.Requirements.domainOnly(),
                4, 8, new IterationLimits(200_000, 20_000, 10_000));
        var x = ScientificFormula.input(0);
        for (var formula : List.of(x.atan(), x.sign())) {
            var checked = RegelsucheDiscovery.certifyEquation(formula, policy);
            assertEquals(ScientificFormulaConstraints.Status.UNSUPPORTED, checked.status());
            assertEquals("NONRATIONAL_OPERATOR", checked.reason());
            assertTrue(checked.obligations().isEmpty());
            assertFalse(ScientificFormulaConstraints.verify(formula, policy.box(), policy.requirements(),
                    checked, policy.limits()).valid());
            var model = new EquationModel("unary", formula.expression(), formula.boundedOperationCount() + 1, 0, formula);
            var search = new EquationSearchResult(1, 3, 1, 1, List.of(new RankedEquation(model, 0, 0, 0)),
                    Optional.empty(), Optional.empty());
            var selected = RegelsucheDiscovery.selectConstrainedEquations(search, policy);
            assertTrue(selected.prediction().isEmpty());
            assertTrue(selected.ranked().isEmpty());
            assertEquals(ScientificFormulaConstraints.Status.UNSUPPORTED, selected.checks().getFirst().constraints().status());
        }
    }

    @Test void newPortableUnariesSurviveLearningPersistenceAndFrozenProposalReuse() {
        var x = ScientificFormula.input(0);
        var part = x.atan().add(x.sign());
        var learned = RegelsucheDiscovery.learnEquationFragments(new ScientificLawArchive(List.of(
                entry("unary-prior-1", part.add(x)), entry("unary-prior-2", part.multiply(x)))),
                ScientificFragmentArchive.Limits.standard());
        byte[] encoded = RegelsucheDiscovery.encodeScientificLearning(new ScientificLearningCodec.Snapshot(
                learned.archive(), ScientificSearchMemory.empty()));
        var restored = RegelsucheDiscovery.decodeScientificLearning(encoded);
        assertArrayEquals(encoded, RegelsucheDiscovery.encodeScientificLearning(restored));
        var provider = RegelsucheDiscovery.fragmentCandidateProvider(restored.fragments(),
                List.of(ScientificLawArchive.Unit.ANONYMOUS), restored.memory(), false);
        var proposals = provider.propose(new EquationCandidateContext(new double[][] {{-1}, {0}, {1}},
                new double[] {0, 0, 0}, List.of(), EquationCandidateBudget.standard()));
        for (var expected : List.of(x.atan(), x.sign())) {
            var actual = proposals.stream().filter(formula -> formula.portableTree().equals(expected.portableTree())).findFirst().orElseThrow();
            assertSameUnaryValues(expected, actual);
        }
    }

    private static void assertSameUnaryValues(ScientificFormula expected, ScientificFormula actual) {
        for (double value : new double[] {Double.NEGATIVE_INFINITY, -1, -0.0, 0.0, .73, Double.POSITIVE_INFINITY, Double.NaN}) {
            var row = new double[] {value};
            assertEquals(Double.doubleToLongBits(expected.applyAsDouble(row)), Double.doubleToLongBits(actual.applyAsDouble(row)));
        }
    }

    private static ScientificLawArchive.Entry entry(String id, ScientificFormula formula) {
        return new ScientificLawArchive.Entry(id, List.of(ScientificLawArchive.Unit.ANONYMOUS),
                new EquationModel("prior", formula.expression(), formula.boundedOperationCount() + 1, 0, formula));
    }
    private static double[][] rows() {
        double[][] rows = new double[64][1];
        for (int i = 0; i < rows.length; i++) rows[i][0] = -1 + 2.0 * i / (rows.length - 1);
        return rows;
    }
}
