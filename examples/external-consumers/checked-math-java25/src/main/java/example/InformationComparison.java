package example;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.fromCanonicalText;
import static de.regelsuche.sdk.optimization.CancellationToken.NONE;

import de.regelsuche.math.algorithms.information.FiniteInformation.Comparison;
import de.regelsuche.math.algorithms.information.FiniteInformation.Evidence;
import de.regelsuche.math.algorithms.information.FiniteInformation.Interval;
import de.regelsuche.math.algorithms.information.FiniteInformation.Observation;
import de.regelsuche.math.algorithms.information.FiniteInformation.Source;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.information.FiniteInformationSdk;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/** Compares two Boolean observations with the same noise channel and two source laws. */
public final class InformationComparison {
    private static final OptimizationBudget BUDGET = new OptimizationBudget(20_000_000, 100_000, 64, 20_000);
    private static final ExactRational TENTH = fromCanonicalText("1/10");
    private static final int BITS = 3;
    private static final int WORDS = 1 << BITS;

    private InformationComparison() {}

    static Source uniformSource() {
        return source(Collections.nCopies(WORDS, fromCanonicalText("1/8")));
    }

    static Source correlatedSource() {
        var half = fromCanonicalText("1/2");
        var probabilities = IntStream.range(0, WORDS).mapToObj(x -> {
            var givenZero = flipProbability(x, 0, TENTH);
            var givenOne = flipProbability(x, WORDS - 1, TENTH);
            return half.multiply(givenZero.add(givenOne));
        }).toList();
        return source(probabilities);
    }

    private static Source source(List<ExactRational> probabilities) {
        var channel = IntStream.range(0, WORDS).mapToObj(x -> IntStream.range(0, WORDS)
            .mapToObj(y -> flipProbability(x, y, TENTH)).toList()).toList();
        return new Source(probabilities, channel);
    }

    private static ExactRational flipProbability(int from, int to, ExactRational flip) {
        int hammingDistance = Integer.bitCount(from ^ to);
        return flip.pow(hammingDistance).multiply(ONE.subtract(flip).pow(BITS - hammingDistance));
    }

    static Comparison compare(Source source) {
        var coordinate = new Observation(IntStream.range(0, WORDS).mapToObj(x -> (x & 1) != 0).toList());
        var majority = new Observation(IntStream.range(0, WORDS).mapToObj(x -> Integer.bitCount(x) > BITS / 2).toList());
        var result = FiniteInformationSdk.compare(source, coordinate, majority, 8, BUDGET, NONE);
        verify(source, coordinate, result.left().orElseThrow(() -> new IllegalStateException(result.reason())));
        verify(source, majority, result.right().orElseThrow(() -> new IllegalStateException(result.reason())));
        return result;
    }

    private static void verify(Source source, Observation observation, Evidence evidence) {
        var verification = FiniteInformationSdk.verify(source, observation, evidence, BUDGET, NONE);
        if (!verification.valid()) throw new IllegalStateException(verification.reason());
    }

    // Decimal rounding is for display only. The SDK compares the exact rational endpoints.
    static String decimalBounds(Interval interval) {
        return "[" + decimal(interval.lower(), RoundingMode.FLOOR) + ", "
            + decimal(interval.upper(), RoundingMode.CEILING) + "]";
    }

    private static String decimal(ExactRational value, RoundingMode rounding) {
        return new BigDecimal(value.numerator()).divide(new BigDecimal(value.denominator()), 5, rounding).toPlainString();
    }

    private static void printComparison(String sourceName, Comparison comparison) {
        System.out.printf("%s information in bits: bit 0=%s, majority=%s, order=%s; comparison work=%d%n",
            sourceName, decimalBounds(comparison.left().orElseThrow().bits()),
            decimalBounds(comparison.right().orElseThrow().bits()), comparison.order(), comparison.work());
    }

    public static void main(String[] args) {
        printComparison("uniform source", compare(uniformSource()));
        printComparison("correlated source", compare(correlatedSource()));
    }
}
