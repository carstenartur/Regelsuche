package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SymbolicRefinementTest {
    private final double[][] x = IntStream.rangeClosed(1, 15).mapToObj(i -> new double[]{-i, i}).toArray(double[][]::new);

    private double[] labels(ScientificFormula f) {
        return Arrays.stream(x).mapToDouble(f).toArray();
    }

    private SymbolicRefinement.Result apply(ScientificFormula f, SymbolicRefinement.Domain domain) {
        return SymbolicRefinement.propose(f, x, labels(f), () -> 0, 100, domain);
    }

    @ParameterizedTest
    @ValueSource(doubles = {Math.PI, Math.E, 1.4142135623730951, 0.9189385332046727, 0.07957747154594767})
    void dictionary(double value) {
        assertEquals(value, ConstantDictionary.match(value).applyAsDouble(new double[0]), 1e-14);
    }

    @Test void noCoarseRounding() {
        assertNull(ConstantDictionary.match(3.14159));
        assertNull(ConstantDictionary.match(Double.POSITIVE_INFINITY));
        assertNull(ConstantDictionary.match(0));
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.8813735870195428, 1.005052538742381, 1.146215834780589})
    void positiveBases(double c) {
        var f = literal(c).multiply(input(1)).exp();
        var proposal = apply(f, SymbolicRefinement.Domain.PRESERVE);
        assertSame(f, proposal.original());
        assertTrue(proposal.selected().expression().contains("sqrt"));
        assertTrue(proposal.selected().expression().contains("**"));
    }

    @Test void signedLogAndFallback() {
        var f = literal(1).divide(input(0).multiply(input(0))).log();
        assertSame(f, apply(f, SymbolicRefinement.Domain.PRESERVE).selected());
        var adjusted = apply(f, SymbolicRefinement.Domain.OBSERVED_HALF_AXIS);
        assertTrue(adjusted.reasons().contains("x0<0:log"));
        assertTrue(Double.isNaN(adjusted.selected().applyAsDouble(new double[]{2})));
        var both = apply(f, SymbolicRefinement.Domain.ABSOLUTE);
        assertEquals(-2 * Math.log(2), both.selected().applyAsDouble(new double[]{2}));
        x[4][0] = 2;
        assertSame(f, apply(f, SymbolicRefinement.Domain.OBSERVED_HALF_AXIS).selected());
    }

    @Test void expiredAndFailedValidation() {
        var f = literal(Math.log(1 + Math.sqrt(2))).multiply(input(1)).exp();
        var y = labels(f);
        assertSame(f, SymbolicRefinement.propose(f, x, y, () -> 10, 10).selected());
        y[9] = 0;
        assertSame(f, SymbolicRefinement.propose(f, x, y, () -> 0, 10).selected());
    }

    @Test void independentExponentRetainsRepresentation() {
        var f = input(0).multiply(input(1).log()).exp();
        assertSame(f, apply(f, SymbolicRefinement.Domain.PRESERVE).selected());
        var g = input(1).log().multiply(input(1).add(literal(5))).exp();
        assertNotSame(g, apply(g, SymbolicRefinement.Domain.PRESERVE).selected());
    }

    @Test void probeSeparatesWeakAndVisibleSignals() {
        assertEquals(OmittedInputAudit.Signal.VISIBLE, OmittedInputAudit.probe(a -> a[0], x, 0, 1e-8, 1e-6));
        assertEquals(OmittedInputAudit.Signal.BELOW_TOLERANCE,
                OmittedInputAudit.probe(a -> a[0] * 1e-12, x, 0, 1e-8, 1e-6));
        assertEquals(OmittedInputAudit.Signal.UNRESOLVED,
                OmittedInputAudit.probe(a -> 1 + a[0] * 1e-50, x, 0, 1e-8, 1e-6));
        assertEquals(OmittedInputAudit.Signal.INVALID_DOMAIN,
                OmittedInputAudit.probe(a -> Math.log(a[0]), x, 0, 1e-8, 1e-6));
        assertEquals(-1, x[0][0]);
    }
}
