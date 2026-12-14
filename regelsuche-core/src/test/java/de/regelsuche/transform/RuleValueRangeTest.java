package de.regelsuche.transform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.BinaryOperator;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RuleValueRangeTest {
    private static final ExactRational THIRD = fraction(1, 3);
    private static final ExactRational TWO_THIRDS = fraction(2, 3);
    private static final PatternExpr X = PatternExpr.var("x");

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundedRanges")
    void boundedRangesRespectBothEndpoints(
        String name,
        RuleValueRange range,
        boolean includesLower,
        boolean includesUpper,
        Assumption.Kind lowerKind,
        Assumption.Kind upperKind
    ) {
        assertEquals(includesLower, range.contains(-2));
        assertEquals(includesUpper, range.contains(3));
        assertTrue(range.contains(fraction(-3, 2)));
        assertTrue(range.contains(fraction(5, 2)));
        assertTrue(range.contains(0));
        assertFalse(range.contains(fraction(-5, 2)));
        assertFalse(range.contains(fraction(7, 2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boundedRanges")
    void boundedRangesCompileRealDomainAndCorrectDirectedDifferences(
        String name,
        RuleValueRange range,
        boolean includesLower,
        boolean includesUpper,
        Assumption.Kind lowerKind,
        Assumption.Kind upperKind
    ) {
        assertEquals(List.of(
            new RequiredAssumptionTemplate(Assumption.Kind.REAL, X),
            new RequiredAssumptionTemplate(lowerKind,
                PatternExpr.op(BinaryOperator.SUB, X, PatternExpr.num(-2))),
            new RequiredAssumptionTemplate(upperKind,
                PatternExpr.op(BinaryOperator.SUB, PatternExpr.num(3), X))),
            range.requirements(X));
    }

    private static Stream<Arguments> boundedRanges() {
        return Stream.of(
            Arguments.of("closed", RuleValueRange.closed(-2, 3), true, true,
                Assumption.Kind.NON_NEGATIVE, Assumption.Kind.NON_NEGATIVE),
            Arguments.of("open", RuleValueRange.open(-2, 3), false, false,
                Assumption.Kind.POSITIVE, Assumption.Kind.POSITIVE),
            Arguments.of("closedOpen", RuleValueRange.closedOpen(-2, 3), true, false,
                Assumption.Kind.NON_NEGATIVE, Assumption.Kind.POSITIVE),
            Arguments.of("openClosed", RuleValueRange.openClosed(-2, 3), false, true,
                Assumption.Kind.POSITIVE, Assumption.Kind.NON_NEGATIVE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("oneSidedRanges")
    void oneSidedRangesHaveOnlyTheirDeclaredFiniteBoundary(
        String name,
        RuleValueRange range,
        boolean includesBoundary,
        boolean lowerBound,
        Assumption.Kind boundKind
    ) {
        assertEquals(includesBoundary, range.contains(-2));
        assertEquals(lowerBound, range.contains(Long.MAX_VALUE));
        assertEquals(!lowerBound, range.contains(Long.MIN_VALUE));
        assertEquals(lowerBound, range.contains(fraction(-3, 2)));
        assertEquals(!lowerBound, range.contains(fraction(-5, 2)));
        PatternExpr difference = lowerBound
            ? PatternExpr.op(BinaryOperator.SUB, X, PatternExpr.num(-2))
            : PatternExpr.op(BinaryOperator.SUB, PatternExpr.num(-2), X);
        assertEquals(List.of(
            new RequiredAssumptionTemplate(Assumption.Kind.REAL, X),
            new RequiredAssumptionTemplate(boundKind, difference)),
            range.requirements(X));
    }

    private static Stream<Arguments> oneSidedRanges() {
        return Stream.of(
            Arguments.of("atLeast", RuleValueRange.atLeast(-2), true, true,
                Assumption.Kind.NON_NEGATIVE),
            Arguments.of("greaterThan", RuleValueRange.greaterThan(-2), false, true,
                Assumption.Kind.POSITIVE),
            Arguments.of("atMost", RuleValueRange.atMost(-2), true, false,
                Assumption.Kind.NON_NEGATIVE),
            Arguments.of("lessThan", RuleValueRange.lessThan(-2), false, false,
                Assumption.Kind.POSITIVE));
    }

    @Test
    void rationalBoundsRemainExactBeyondFloatingPointPrecision() {
        ExactRational large = ExactRational.integer(BigInteger.TEN.pow(40));
        ExactRational lower = large.add(THIRD);
        ExactRational upper = large.add(TWO_THIRDS);
        RuleValueRange range = RuleValueRange.closedOpen(lower, upper);

        assertTrue(range.contains(lower));
        assertTrue(range.contains(large.add(fraction(1, 2))));
        assertFalse(range.contains(upper));
        assertFalse(range.contains(large));
        assertFalse(range.contains(large.add(ExactRational.ONE)));
    }

    @Test
    void closedSingletonContainsExactlyItsCanonicalRationalValue() {
        RuleValueRange singleton = RuleValueRange.closed(THIRD, fraction(2, 6));

        assertTrue(singleton.contains(THIRD));
        assertTrue(singleton.contains(fraction(3, 9)));
        assertFalse(singleton.contains(fraction(1, 4)));
        assertFalse(singleton.contains(fraction(1, 2)));
        assertEquals(3, singleton.requirements(X).size());
    }

    @ParameterizedTest
    @MethodSource("boundedFactories")
    void reversedIntervalsAreRejected(
        BiFunction<ExactRational, ExactRational, RuleValueRange> factory
    ) {
        assertThrows(IllegalArgumentException.class,
            () -> factory.apply(TWO_THIRDS, THIRD));
    }

    @ParameterizedTest
    @MethodSource("boundedFactories")
    void boundedFactoriesRejectMissingEndpoints(
        BiFunction<ExactRational, ExactRational, RuleValueRange> factory
    ) {
        assertThrows(NullPointerException.class, () -> factory.apply(null, THIRD));
        assertThrows(NullPointerException.class, () -> factory.apply(THIRD, null));
    }

    private static Stream<BiFunction<ExactRational, ExactRational, RuleValueRange>>
        boundedFactories() {
        return Stream.of(RuleValueRange::closed, RuleValueRange::open,
            RuleValueRange::closedOpen, RuleValueRange::openClosed);
    }

    @Test
    void equalBoundsAreRejectedWheneverEitherEndpointIsOpen() {
        assertThrows(IllegalArgumentException.class,
            () -> RuleValueRange.open(THIRD, fraction(2, 6)));
        assertThrows(IllegalArgumentException.class,
            () -> RuleValueRange.closedOpen(THIRD, THIRD));
        assertThrows(IllegalArgumentException.class,
            () -> RuleValueRange.openClosed(THIRD, THIRD));
    }

    @ParameterizedTest
    @MethodSource("oneSidedFactories")
    void oneSidedFactoriesRejectMissingEndpoints(
        Function<ExactRational, RuleValueRange> factory
    ) {
        assertThrows(NullPointerException.class, () -> factory.apply(null));
    }

    private static Stream<Function<ExactRational, RuleValueRange>> oneSidedFactories() {
        return Stream.of(RuleValueRange::atLeast, RuleValueRange::greaterThan,
            RuleValueRange::atMost, RuleValueRange::lessThan);
    }

    @Test
    void unboundedRangeRetainsTheRealDomainRequirement() {
        RuleValueRange range = RuleValueRange.unbounded();
        ExactRational huge = ExactRational.integer(BigInteger.TEN.pow(100));

        assertTrue(range.contains(huge));
        assertTrue(range.contains(huge.negate()));
        assertTrue(range.contains(0));
        assertTrue(range.contains(THIRD));
        assertEquals(List.of(new RequiredAssumptionTemplate(Assumption.Kind.REAL, X)),
            range.requirements(X));
    }

    @Test
    void membershipAndRequirementsRejectNullEvenForUnboundedRanges() {
        assertThrows(NullPointerException.class,
            () -> RuleValueRange.unbounded().contains(null));
        assertThrows(NullPointerException.class,
            () -> RuleValueRange.unbounded().requirements(null));
    }

    @Test
    void templatesInstantiateSymbolicBindingsWithoutLosingRationalEndpoints() {
        List<RequiredAssumptionTemplate> requirements =
            RuleValueRange.closedOpen(THIRD, TWO_THIRDS).requirements(X);
        Map<String, Expr> bindings = Map.of("x",
            new BinaryExpr(new VariableExpr("y"), BinaryOperator.ADD, new NumberExpr(1)));

        assertEquals(List.of(
            Assumption.real("y + 1"),
            Assumption.nonNegative("y + 1 - (1 / 3)"),
            Assumption.positive("(2 / 3) - (y + 1)")),
            requirements.stream().map(template -> template.instantiate(bindings)).toList());
        assertThrows(IllegalArgumentException.class,
            () -> requirements.getFirst().instantiate(Map.of()));
    }

    @Test
    void numericBindingsRemainExactInInstantiatedExpressionTrees() {
        List<RequiredAssumptionTemplate> requirements =
            RuleValueRange.openClosed(THIRD, TWO_THIRDS).requirements(X);
        Expr value = new NumberExpr(fraction(3, 7));
        Map<String, Expr> bindings = Map.of("x", value);

        assertEquals(new BinaryExpr(value, BinaryOperator.SUB, new NumberExpr(THIRD)),
            requirements.get(1).expressionPattern().instantiate(bindings));
        assertEquals(new BinaryExpr(new NumberExpr(TWO_THIRDS), BinaryOperator.SUB, value),
            requirements.get(2).expressionPattern().instantiate(bindings));
        assertEquals(Assumption.real("3 / 7"), requirements.getFirst().instantiate(bindings));
    }

    @Test
    void compoundPatternsCanBeConstrainedDirectly() {
        PatternExpr sum = PatternExpr.op(BinaryOperator.ADD, X, PatternExpr.var("y"));
        Map<String, Expr> bindings = Map.of("x", new VariableExpr("a"),
            "y", new VariableExpr("b"));

        assertEquals(List.of(Assumption.real("a + b"),
            Assumption.positive("a + b - 0")),
            RuleValueRange.greaterThan(0).requirements(sum).stream()
                .map(template -> template.instantiate(bindings)).toList());
    }

    @Test
    void requirementsAreImmutableAndDeduplicatedInStableOrder() {
        PatternExpr literal = PatternExpr.num(THIRD);
        RuleValueRange singleton = RuleValueRange.closed(THIRD, THIRD);
        List<RequiredAssumptionTemplate> requirements = singleton.requirements(literal);

        assertEquals(List.of(
            new RequiredAssumptionTemplate(Assumption.Kind.REAL, literal),
            RequiredAssumptionTemplate.nonNegative(
                PatternExpr.op(BinaryOperator.SUB, literal, literal))), requirements);
        assertEquals(requirements, singleton.requirements(literal));
        assertThrows(UnsupportedOperationException.class,
            () -> requirements.add(RequiredAssumptionTemplate.positive(literal)));
    }

    @Test
    void integralOverloadsPreserveTheFullLongRange() {
        ExactRational lower = ExactRational.integer(Long.MIN_VALUE);
        ExactRational upper = ExactRational.integer(Long.MAX_VALUE);

        assertEquals(RuleValueRange.closed(lower, upper),
            RuleValueRange.closed(Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(RuleValueRange.open(lower, upper),
            RuleValueRange.open(Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(RuleValueRange.closedOpen(lower, upper),
            RuleValueRange.closedOpen(Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(RuleValueRange.openClosed(lower, upper),
            RuleValueRange.openClosed(Long.MIN_VALUE, Long.MAX_VALUE));
        assertEquals(RuleValueRange.atLeast(lower), RuleValueRange.atLeast(Long.MIN_VALUE));
        assertEquals(RuleValueRange.greaterThan(lower), RuleValueRange.greaterThan(Long.MIN_VALUE));
        assertEquals(RuleValueRange.atMost(upper), RuleValueRange.atMost(Long.MAX_VALUE));
        assertEquals(RuleValueRange.lessThan(upper), RuleValueRange.lessThan(Long.MAX_VALUE));
        assertTrue(RuleValueRange.closed(lower, upper).contains(Long.MIN_VALUE));
        assertTrue(RuleValueRange.closed(lower, upper).contains(Long.MAX_VALUE));
    }

    @Test
    void valueIdentityIncludesEndpointValuesAndBoundaryKinds() {
        RuleValueRange first = RuleValueRange.closed(THIRD, TWO_THIRDS);
        RuleValueRange equivalent = RuleValueRange.closed(fraction(2, 6), fraction(4, 6));

        assertEquals(first, equivalent);
        assertEquals(first.hashCode(), equivalent.hashCode());
        assertNotEquals(first, RuleValueRange.open(THIRD, TWO_THIRDS));
        assertNotEquals(first, RuleValueRange.closed(THIRD, ExactRational.ONE));
        assertNotEquals(first, RuleValueRange.atLeast(THIRD));
        assertNotEquals(first, RuleValueRange.unbounded());
        assertEquals(RuleValueRange.unbounded(), RuleValueRange.unbounded());
    }

    private static ExactRational fraction(long numerator, long denominator) {
        return new ExactRational(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator));
    }
}
