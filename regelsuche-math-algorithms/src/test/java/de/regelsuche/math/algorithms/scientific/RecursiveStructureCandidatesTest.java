package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.RecursiveStructureCandidates.Method.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RecursiveStructureCandidatesTest {
    private static EquationCandidateContext context(int width, DoubleBinaryOperator law) {
        var random = new Random(71033);
        double[][] x = new double[128][width];
        double[] y = new double[128];
        for (int i = 0; i < x.length; i++) {
            x[i][0] = -.55 + 1.1 * i / 127;
            if (width > 1) x[i][1] = random.nextDouble() - .5;
            y[i] = law.applyAsDouble(x[i][0], width == 1 ? 0 : x[i][1]);
        }
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static void extrapolates(RecursiveStructureCandidates.Method method, int width, DoubleBinaryOperator law) {
        var provider = new RecursiveStructureCandidates(method);
        var c = context(width,law);
        assertTrue(provider.propose(c).stream().anyMatch(f -> f.portableTree().isPresent()
                && IntStream.range(0,8).allMatch(i -> {
                    double u = (i % 2 == 0 ? 1 : -1) * (.7 + .05*i);
                    double v = i * .12 - .3;
                    double value = f.applyAsDouble(width == 1 ? new double[]{u} : new double[]{u,v});
                    return Math.abs(value-law.applyAsDouble(u,v)) < 1e-6;
                })), method::name);
    }

    @Test void simultaneousCenterConstraints() {
        extrapolates(CENTERS,1,(u,v) -> 1/(2+u)+.25/(3-u));
    }

    @Test void coefficientRatioRecoversFractionalPowers() {
        extrapolates(COEFFICIENTS,1,(u,v) -> Math.pow(1+.5*u,.4));
    }

    @Test void variableAndNonlinearDifferentialEquations() {
        extrapolates(DIFFERENTIAL,1,(u,v) -> Math.exp(-.4*u*u+.2*u));
        extrapolates(DIFFERENTIAL,1,(u,v) -> Math.tanh(.4*u+.2));
        extrapolates(DIFFERENTIAL,1,(u,v) -> 1/(1+Math.exp(-.55*u-.3)));
    }

    @Test void outerFunctionRestoredAfterInnerFit() {
        extrapolates(DECOMPOSITION,2,(u,v) -> Math.log(2+.3*u+.2*u*v+.5*Math.sin(v)));
        extrapolates(DECOMPOSITION,2,(u,v) -> -Math.sqrt(3+.4*u+.7*v*v-.25*u*v));
    }

    @Test void inverseStackRestoresOriginalUnits() {
        extrapolates(RECURSION,2,(u,v) -> u*Math.exp(.2+v+.4*u*v));
        extrapolates(RECURSION,2,(u,v) -> Math.exp(Math.exp(.5*u+.3*v)));
        extrapolates(RECURSION,1,(u,v) -> 2+.35*u+.7*Math.atan(u));
    }

    @Test void skipsTargetsWhoseSquaresCannotRetainNormalPrecision() {
        var provider = new RecursiveStructureCandidates();
        var result = provider.generate(context(1, (u,v) -> 1e-180 * Math.exp(u)));
        assertTrue(result.proposals().isEmpty());
        assertEquals("SUBNORMAL_SQUARES", result.evidence().orElseThrow().status());
        var boundary = provider.generate(context(1, (u,v) -> Math.sqrt(Double.MIN_NORMAL)));
        assertEquals("COMPLETED", boundary.evidence().orElseThrow().status());
    }

    @Test void boundedAndCancellable() {
        var c = context(2,(u,v) -> Math.sin(u*v));
        var provider = new RecursiveStructureCandidates();
        var deadline = EquationSearchDeadline.unlimited();
        deadline.cancel();
        assertEquals("CANCELLED",provider.generate(c,50000,deadline).evidence().orElseThrow().status());
        var limited = provider.generate(c,100);
        assertEquals("GENERATION_LIMIT",limited.evidence().orElseThrow().status());
        assertTrue(limited.proposals().isEmpty());
        assertTrue(limited.evidence().orElseThrow().consumedUnits() <= 100);
        assertTrue(provider.requiresSingleSeries());
        var flat = new EquationCandidateContext(new double[32][2],new double[32],List.of(),c.budget());
        assertTrue(provider.propose(flat).isEmpty());
        assertEquals(6,Arrays.stream(RecursiveStructureCandidates.Method.values())
                .map(RecursiveStructureCandidates::new).map(EquationCandidateProvider::id).distinct().count());
    }
}
