package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;

class ScientificFormulaConstraintsTest {
    private static final IterationLimits LIMITS = new IterationLimits(2_000_000, 20_000, 10_000);

    @Test void certifiesOriginalRationalDenominatorAndSuppliedMonotonicity() {
        var x = ScientificFormula.input(0);
        var denominator = x.multiply(x).subtract(x).add(ScientificFormula.literal(.375));
        var formula = ScientificFormula.literal(1).divide(denominator);
        var result = check(formula, "0", "1", ScientificFormulaConstraints.Requirements.domainOnly());
        assertEquals(ScientificFormulaConstraints.Status.CERTIFIED, result.status());
        assertTrue(result.obligations().stream().allMatch(item -> item.certificate().isPresent()));
        assertTrue(ScientificFormulaConstraints.verify(formula, box("0", "1"),
                ScientificFormulaConstraints.Requirements.domainOnly(), result, LIMITS).valid());
        var increasing = x.divide(x.add(ScientificFormula.literal(1)));
        var constraints = new ScientificFormulaConstraints.Requirements(true, List.of(0));
        assertEquals(ScientificFormulaConstraints.Status.CERTIFIED,
                check(increasing, "0", "3", constraints).status());
    }

    @Test void cancellationDoesNotEraseOriginalPolesAndNegativeClaimsHaveWitnesses() {
        var x = ScientificFormula.input(0);
        assertEquals(ScientificFormulaConstraints.Status.VIOLATED,
                check(x.divide(x), "-1", "1", ScientificFormulaConstraints.Requirements.domainOnly()).status());
        var negative = ScientificFormula.literal(-1).subtract(x.multiply(x));
        var result = check(negative, "-1", "1",
                new ScientificFormulaConstraints.Requirements(true, List.of()));
        assertEquals(ScientificFormulaConstraints.Status.VIOLATED, result.status());
        assertTrue(result.counterexample().isPresent());
    }

    @Test void certificateBindsFormulaBoxAndRequestedProperties() {
        var positive = ScientificFormula.input(0).multiply(ScientificFormula.input(0)).add(ScientificFormula.literal(1));
        var requirement = new ScientificFormulaConstraints.Requirements(true, List.of());
        var result = check(positive, "-1", "1", requirement);
        assertFalse(ScientificFormulaConstraints.verify(positive.subtract(ScientificFormula.literal(2)),
                box("-1", "1"), requirement, result, LIMITS).valid());
        assertFalse(ScientificFormulaConstraints.verify(positive, box("-2", "2"), requirement, result, LIMITS).valid());
        assertFalse(ScientificFormulaConstraints.verify(positive, box("-1", "1"),
                new ScientificFormulaConstraints.Requirements(true, List.of(0)), result, LIMITS).valid());
    }

    @Test void unsupportedAndExhaustedSearchNeverPretendToProveDomain() {
        var x = ScientificFormula.input(0);
        assertEquals(ScientificFormulaConstraints.Status.UNSUPPORTED,
                check(x.sin(), "-1", "1", ScientificFormulaConstraints.Requirements.domainOnly()).status());
        var limited = ScientificFormulaConstraints.check(x.multiply(x).add(ScientificFormula.literal(1)),
                box("-1", "1"), new ScientificFormulaConstraints.Requirements(true, List.of()),
                4, new IterationLimits(1, 10, 1000));
        assertEquals(ScientificFormulaConstraints.Status.UNAVAILABLE, limited.status());
        assertTrue(limited.obligations().isEmpty());
    }

    @Test void multivariateDerivativeAndBinaryConstantsAreNotDecimalRounded() {
        var x = ScientificFormula.input(0);
        var y = ScientificFormula.input(1);
        var formula = x.multiply(x).add(y.multiply(y)).add(ScientificFormula.literal(.1));
        var axes = List.of(interval("0", "1"), interval("0", "2"));
        var result = ScientificFormulaConstraints.check(formula, axes,
                new ScientificFormulaConstraints.Requirements(true, List.of(0, 1)), 4, LIMITS);
        assertEquals(ScientificFormulaConstraints.Status.CERTIFIED, result.status());
        var constant = result.obligations().getFirst().polynomial().terms()
                .get(new de.regelsuche.math.algorithms.positivity.SparsePolynomial.Exponent(0, 0));
        assertEquals(new ExactRational(java.math.BigInteger.valueOf(3602879701896397L),
                java.math.BigInteger.valueOf(36028797018963968L)), constant);
    }

    private static ScientificFormulaConstraints.Result check(ScientificFormula formula, String low, String high,
            ScientificFormulaConstraints.Requirements requirements) {
        return ScientificFormulaConstraints.check(formula, box(low, high), requirements, 6, LIMITS);
    }

    private static List<BernsteinPositivity.Interval> box(String low, String high) {
        return List.of(interval(low, high));
    }

    private static BernsteinPositivity.Interval interval(String low, String high) {
        return new BernsteinPositivity.Interval(ExactRational.parse(low), ExactRational.parse(high));
    }
}
