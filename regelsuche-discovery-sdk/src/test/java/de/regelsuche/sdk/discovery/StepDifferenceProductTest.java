package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StepDifferenceProductTest {
    private static final SequenceGenerators.Limits STANDARD = new SequenceGenerators.Limits(2_000_000, 4096, 4);
    private static final PolynomialRecurrences.Limits REC = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
    private static final String PRODUCT = "STEP_DIFFERENCE_PRODUCT";

    @Test void optionalSdkFallbackRecoversAPrimitivePeriodBeyondTheOrdinaryOrderLimit() {
        var word = List.of(3, 41, 7, -11, 17, -9, 31, 5, 13, 19);
        var values = IntStream.range(0, 75).mapToObj(i -> BigInteger.valueOf(word.get(i % 10))).toList();
        var baseline = RegelsucheDiscovery.discoverSequenceLaws(-19, values.subList(0, 25), REC, STANDARD);
        assertTrue(baseline.forecast(50).values().isEmpty());
        assertTrue(baseline.generators().attempts().stream().noneMatch(a -> a.family().name().equals(PRODUCT)));
        var proposed = RegelsucheDiscovery.discoverSequenceLaws(-19, values.subList(0, 25), REC, STANDARD.withStepDifferenceProducts());
        assertEquals(SequenceDiscovery.Decision.STEP_DIFFERENCE_PRODUCT, proposed.forecast(50).decision());
        assertEquals(values.subList(25, 75), proposed.forecast(50).values());
    }

    @Test void productOfDistinctStepsCountsNonnegativeSolutionsAcrossAnUnseenCommonPeriod() {
        var exact = new ArrayList<BigInteger>();
        for (int n = 0; n < 120; n++) {
            int ways = 0;
            for (int x = 0; 5 * x <= n; x++) if ((n - 5 * x) % 7 == 0) ways++;
            exact.add(BigInteger.valueOf(ways));
        }
        var attempt = onlyProduct(exact.subList(0, 25), STANDARD.withStepDifferenceProducts());
        var tested = attempt.models().stream().filter(m -> m.stepDifferenceFactors().equals(Optional.of(List.of(5, 7)))).findFirst().orElseThrow();
        assertEquals(exact.subList(25, 120), tested.forecast(95).values());
        var corrupted = new ArrayList<>(exact.subList(0, 25));
        corrupted.set(24, BigInteger.valueOf(537));
        assertTrue(onlyProduct(corrupted, STANDARD.withStepDifferenceProducts()).models().isEmpty());
    }

    @Test void sparsityConstantNullValidationAndTightBudgetsCannotAdmitAnUnsupportedLaw() {
        var sparse = new ArrayList<>(Collections.nCopies(25, BigInteger.ZERO));
        sparse.set(23, BigInteger.ONE);
        assertTrue(onlyProduct(sparse, STANDARD.withStepDifferenceProducts()).models().isEmpty());
        var zeroHoldout = IntStream.range(0, 25).mapToObj(i -> i % 10 >= 5 ? BigInteger.ONE : BigInteger.ZERO).toList();
        assertTrue(onlyProduct(zeroHoldout, STANDARD.withStepDifferenceProducts()).models().isEmpty());
        assertEquals(SequenceGenerators.Status.LIMIT_REACHED,
                onlyProduct(zeroHoldout, new SequenceGenerators.Limits(2, 64, 5).withStepDifferenceProducts()).status());
    }

    @Test void disagreementAtEitherPriorityBlocksRatherThanSelectingTheFirstHypothesis() {
        var x = alternative(PRODUCT, 1);
        var y = alternative(PRODUCT, 2);
        assertEquals(SequenceDiscovery.Decision.AMBIGUOUS, SequenceDiscovery.Result.chooseGenerators(List.of(x,y),1).decision());
        var established = alternative("INTERLEAVED", 3);
        assertEquals(established.values(), SequenceDiscovery.Result.chooseGenerators(List.of(y,established),1).values());
        assertEquals(SequenceDiscovery.Decision.AMBIGUOUS,
                SequenceDiscovery.Result.chooseGenerators(List.of(y,established,alternative("DIGIT_AUTOMATON", 4)),1).decision());
        assertEquals(SequenceDiscovery.Decision.DELAYED_LINEAR_RECURRENCE,
                SequenceDiscovery.Result.chooseGenerators(List.of(x,y,alternative("DELAYED_LINEAR", 3)),1).decision());
    }

    private static SequenceDiscovery.Alternative alternative(String family, int value) {
        return new SequenceDiscovery.Alternative(family, "", "FOUND", List.of(BigInteger.valueOf(value)));
    }

    private static SequenceGenerators.Attempt onlyProduct(List<BigInteger> prefix, SequenceGenerators.Limits limits) {
        return SequenceGenerators.discover(0, prefix, limits).attempts().stream()
                .filter(a -> a.family() == SequenceGenerators.Family.STEP_DIFFERENCE_PRODUCT).findFirst().orElseThrow();
    }
}
