package de.regelsuche.math.algorithms.polynomial;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Plan;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearch.Request;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearchTest.c;
import static de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearchTest.real;
import static de.regelsuche.math.algorithms.polynomial.RationalDenominatorSearchTest.request;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RationalDenominatorScalarSafetyTest {
    private static final IterationLimits LIMITS = new IterationLimits(1_000_000, 10_000, 10_000);
    private static final Request SOURCE = request(real(2, 1), BigInteger.valueOf(11));

    @Test
    void rejectsAPlanWhoseModularViewDiffersFromTheRetainedInteger() {
        var genuine = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> false).verified().orElseThrow();
        assertEquals(List.of(c(5, 0), c(9, 0)), RationalDenominatorSearch.evaluate(genuine, c(1, 0),
            LIMITS, () -> false).values().orElseThrow());
        var original = genuine.certificate();
        // Canonicalization used to prove H=x+2, while Horner used the retained integer 3.
        // The forged certificate then returned [9,5], instead of the source's [5,9].
        var forged = new RationalDenominatorPlan(SOURCE,
            new Plan(List.of(new Coefficient(new DeceptiveInteger(), BigInteger.ZERO), c(1, 0))),
            original.steps(), original.outputs());
        rejected(RationalDenominatorSearch.verify(SOURCE, forged, LIMITS, () -> false));
    }

    @Test
    void checksEverySourceScalarAndTheSeparatelyRetainedSourceBeforeNumericOverrides() {
        var original = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> false)
            .verified().orElseThrow().certificate();
        var sources = new ArrayList<Request>();
        sources.add(new Request(SOURCE.squareDenominator(), SOURCE.cubeDenominator(),
            new TrappedInteger(SOURCE.modulus())));
        for (boolean square : new boolean[]{true, false}) {
            var coefficients = square ? SOURCE.squareDenominator() : SOURCE.cubeDenominator();
            for (int i = 0; i < coefficients.size(); i++) {
                for (boolean imaginary : new boolean[]{true, false}) {
                    var changed = replace(coefficients, i, imaginary);
                    sources.add(new Request(square ? changed : SOURCE.squareDenominator(),
                        square ? SOURCE.cubeDenominator() : changed, SOURCE.modulus()));
                }
            }
        }
        for (Request source : sources) {
            rejected(RationalDenominatorSearch.search(source, LIMITS, () -> false));
            rejected(RationalDenominatorSearch.verify(source, original, LIMITS, () -> false));
            var retained = new RationalDenominatorPlan(source, original.commonBase(),
                original.steps(), original.outputs());
            rejected(RationalDenominatorSearch.verify(SOURCE, retained, LIMITS, () -> false));
            if (source.modulus() == SOURCE.modulus()) {
                rejected(RationalDenominatorSearch.inferAndSearch(source.squareDenominator(),
                    source.cubeDenominator(), LIMITS, () -> false));
            }
        }
        var ordinaryCopy = new Request(SOURCE.squareDenominator(), SOURCE.cubeDenominator(), SOURCE.modulus());
        assertTrue(RationalDenominatorSearch.verify(SOURCE, new RationalDenominatorPlan(ordinaryCopy,
            original.commonBase(), original.steps(), original.outputs()), LIMITS, () -> false).verified().isPresent());
        assertEquals("CANCELLED", RationalDenominatorSearch.search(sources.getFirst(), LIMITS, () -> true).reason());
    }

    @Test
    void checksBothBaseAndPointComponentsBeforeNumericOverrides() {
        var verified = RationalDenominatorSearch.search(SOURCE, LIMITS, () -> false).verified().orElseThrow();
        var original = verified.certificate();
        for (boolean imaginary : new boolean[]{true, false}) {
            for (int i = 0; i < original.commonBase().denominator().size(); i++) {
                var forged = new RationalDenominatorPlan(SOURCE,
                    new Plan(replace(original.commonBase().denominator(), i, imaginary)),
                    original.steps(), original.outputs());
                rejected(RationalDenominatorSearch.verify(SOURCE, forged, LIMITS, () -> false));
            }
            Coefficient point = replace(List.of(c(1, 0)), 0, imaginary).getFirst();
            var result = RationalDenominatorSearch.evaluate(verified, point, LIMITS, () -> false);
            assertEquals("UNSUPPORTED_INTEGER_TYPE", result.reason());
            assertTrue(result.values().isEmpty());
        }
    }

    private static List<Coefficient> replace(List<Coefficient> input, int index, boolean imaginary) {
        var copy = new ArrayList<>(input);
        var value = input.get(index);
        copy.set(index, new Coefficient(imaginary ? value.real() : new TrappedInteger(value.real()),
            imaginary ? new TrappedInteger(value.imaginary()) : value.imaginary()));
        return copy;
    }

    private static void rejected(RationalDenominatorSearch.Result result) {
        assertEquals("UNSUPPORTED_INTEGER_TYPE", result.reason());
        assertTrue(result.verified().isEmpty());
    }

    private static final class DeceptiveInteger extends BigInteger {
        private static final long serialVersionUID = 1L;
        DeceptiveInteger() { super("3"); }
        @Override public BigInteger mod(BigInteger modulus) { return BigInteger.TWO; }
    }

    private static final class TrappedInteger extends BigInteger {
        private static final long serialVersionUID = 1L;
        TrappedInteger(BigInteger value) { super(value.toByteArray()); }
        @Override public BigInteger abs() { throw new AssertionError("untrusted abs"); }
        @Override public int bitLength() { throw new AssertionError("untrusted bitLength"); }
        @Override public int compareTo(BigInteger other) { throw new AssertionError("untrusted compareTo"); }
        @Override public BigInteger mod(BigInteger modulus) { throw new AssertionError("untrusted mod"); }
        @Override public boolean equals(Object other) { throw new AssertionError("untrusted equals"); }
    }
}
