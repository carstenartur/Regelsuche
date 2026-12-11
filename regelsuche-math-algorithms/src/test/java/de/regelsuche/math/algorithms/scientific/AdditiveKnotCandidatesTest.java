package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class AdditiveKnotCandidatesTest {
    @Test void shiftAndSlopeAreDiscoveredWithoutAFormulaSeed() {
        var x = rows(128, 411);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = 1.3 + .2 * x[i][0] + 1.8 * Math.abs(x[i][0] - .37);
        var context = new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
        var proposals = new AdditiveKnotCandidates().analyze(context);
        assertFalse(proposals.proposals().isEmpty());
        double best = Double.POSITIVE_INFINITY;
        for (var proposal : proposals.proposals()) {
            var fit = ScientificFormulaFit.fit(proposal, x, y, context.budget());
            if (fit.model().isPresent()) {
                double error = 0;
                for (int i = 0; i <= 80; i++) {
                    double t = -3 + 6.0 * i / 80;
                    error = Math.max(error, Math.abs(fit.model().orElseThrow().predict(new double[]{t})
                            - (1.3 + .2 * t + 1.8 * Math.abs(t - .37))));
                }
                best = Math.min(best, error);
            }
        }
        assertTrue(best < 1e-6, "discovered knot should extrapolate: " + best);
        assertTrue(proposals.preprocessingWork() <= AdditiveKnotCandidates.Limits.standard().maxPreprocessingWork());
    }

    @Test void limitsCancellationAndRepeatedCoordinatesHaveDefinedResults() {
        var x = rows(64, 51);
        var y = new double[x.length];
        var context = new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
        var empty = new AdditiveKnotCandidates(new AdditiveKnotCandidates.Limits(12, 4, 16, 0)).analyze(context);
        assertEquals(0, empty.qrFits());
        assertEquals(AdditiveKnotCandidates.Termination.WORK_LIMIT, empty.termination());
        Thread.currentThread().interrupt();
        try {
            var cancelled = new AdditiveKnotCandidates().analyze(context);
            assertEquals(AdditiveKnotCandidates.Termination.CANCELLED, cancelled.termination());
            assertEquals(0, cancelled.preprocessingWork());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        for (var row : x) row[0] = 3;
        var constant = new AdditiveKnotCandidates().analyze(new EquationCandidateContext(x, y, List.of(), context.budget()));
        assertTrue(constant.proposals().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new AdditiveKnotCandidates.Limits(0, 2, 1, 200));
    }

    @Test void providerIsDeterministicAndCannotModifyObservationArrays() {
        var x = rows(64, 81);
        var y = new double[x.length];
        for (int i = 0; i < y.length; i++) y[i] = Math.abs(x[i][0] + .23);
        double original = x[0][0];
        var context = new EquationCandidateContext(x, y, List.of(), EquationCandidateBudget.standard());
        var provider = new AdditiveKnotCandidates();
        var a = provider.analyze(context);
        var b = provider.analyze(context);
        assertEquals(a.proposals().stream().map(ScientificFormula::expression).toList(),
                b.proposals().stream().map(ScientificFormula::expression).toList());
        assertEquals(a.preprocessingWork(), b.preprocessingWork());
        assertEquals(original, x[0][0]);
        assertThrows(UnsupportedOperationException.class, () -> a.proposals().clear());
    }

    @Test void parameterPreflightSkipsImpossiblePathsAndRetainsFeasiblePrefixes() {
        var sample = scaledKink(1, 0);
        var provider = new AdditiveKnotCandidates();
        var full = provider.analyze(context(sample, 12));
        for (int parameters : new int[]{2, 4, 6}) {
            var context = context(sample, parameters);
            var bounded = provider.analyze(context);
            int expected = parameters / 2 - 1;
            assertEquals(expected, bounded.proposals().size());
            assertEquals(full.proposals().subList(0, expected).stream().map(ScientificFormula::expression).toList(),
                    bounded.proposals().stream().map(ScientificFormula::expression).toList());
            assertTrue(bounded.qrFits() < full.qrFits(), "ineligible extensions must not be fitted");
            if (expected == 0) assertEquals(0, bounded.qrFits());
            for (var proposal : bounded.proposals()) {
                assertTrue(ScientificFormulaFit.assessStructure(proposal, 1, sample.y().length,
                        context.budget()).eligible());
                var fit = ScientificFormulaFit.fit(proposal, sample.x(), sample.y(), context.budget());
                assertTrue(fit.model().isPresent());
                assertTrue(fit.parameterCount() <= parameters);
            }
        }
        var wide = new double[sample.y().length][8];
        var random = new SplittableRandom(782);
        for (var row : wide) for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(-1, 1);
        var impossible = provider.analyze(new EquationCandidateContext(wide, sample.y(), List.of(), budget(10)));
        assertTrue(impossible.proposals().isEmpty());
        assertEquals(0, impossible.qrFits(), "an entirely ineligible affine-plus-knot dictionary needs no QR");
    }

    @Test void extremeFiniteAxesRetainPortableValuesAndCanBeRefitted() {
        for (double scale : new double[]{1e-310, 1.6e308}) {
            var sample = scaledKink(scale, 0);
            var context = context(sample, 12);
            var result = new AdditiveKnotCandidates().analyze(context);
            assertFalse(result.proposals().isEmpty(), "finite normalized response at scale " + scale);
            for (var proposal : result.proposals()) {
                assertTrue(ScientificFormulaFit.assessStructure(proposal, 1, sample.y().length,
                        context.budget()).eligible());
                var restored = ScientificFormula.fromPortableTree(proposal.portableTree().orElseThrow(), 1);
                for (int i = 0; i < sample.y().length; i++) {
                    double value = proposal.applyAsDouble(sample.x()[i]);
                    assertTrue(Double.isFinite(value));
                    assertEquals(value, restored.applyAsDouble(sample.x()[i]));
                    assertTrue(Math.abs(value - sample.y()[i]) < .2, "the normalized QR values must be retained");
                }
                var refit = ScientificFormulaFit.fit(proposal, sample.x(), sample.y(), context.budget());
                assertTrue(refit.model().isPresent(), "common refit at scale " + scale + ": " + refit.status());
                assertTrue(refit.fittingNmse() < 1e-20, "common fit must recover the review response: " + refit.fittingNmse());
                var model = refit.model().orElseThrow();
                var modelTree = ScientificFormula.fromPortableTree(model.formula().orElseThrow()
                        .portableTree().orElseThrow(), 1);
                for (int i = 0; i <= 80; i++) {
                    var row = new double[]{scale * (-1 + 2.0 * i / 80)};
                    double t = row[0] / scale;
                    assertEquals(1.3 + .2 * t + 1.8 * Math.abs(t - .37), model.predict(row), 1e-9);
                    assertEquals(model.predict(row), modelTree.applyAsDouble(row));
                }
            }
            var bounded = new AdditiveKnotCandidates().analyze(context(sample, 6));
            assertEquals(1, bounded.proposals().size(), "normalized terms have their real common-fitter cost");
            assertEquals(result.proposals().getFirst().expression(), bounded.proposals().getFirst().expression());
            assertTrue(bounded.qrFits() < result.qrFits());
            assertTrue(result.preprocessingWork() <= AdditiveKnotCandidates.Limits.standard().maxPreprocessingWork());
        }
    }

    private record Sample(double[][] x, double[] y) {}

    private static Sample scaledKink(double scale, double offset) {
        var random = new SplittableRandom(411);
        var x = new double[128][1];
        var y = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = offset + scale * random.nextDouble(-1, 1);
            double t = (x[i][0] - offset) / scale;
            y[i] = 1.3 + .2 * t + 1.8 * Math.abs(t - .37);
        }
        return new Sample(x, y);
    }

    private static EquationCandidateContext context(Sample sample, int parameters) {
        return new EquationCandidateContext(sample.x(), sample.y(), List.of(), budget(parameters));
    }

    private static EquationCandidateBudget budget(int parameters) {
        return new EquationCandidateBudget(768, 127, 24, parameters, 30, 20_000_000, 32, 6, 4721);
    }

    private static double[][] rows(int count, long seed) {
        var random = new SplittableRandom(seed);
        var x = new double[count][1];
        for (var row : x) row[0] = random.nextDouble(-2, 2);
        return x;
    }
}
