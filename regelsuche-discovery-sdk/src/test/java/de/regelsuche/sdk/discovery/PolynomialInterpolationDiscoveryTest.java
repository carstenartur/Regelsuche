package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.ModularRecurrenceLift.Image;
import de.regelsuche.math.algorithms.sequence.ShiftedStripTableaux;
import de.regelsuche.polynomial.PrimeField;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.*;

class PolynomialInterpolationDiscoveryTest {
    @Test
    void matchesDenseDiscoveryAtANegativeStartingIndexAndRejectsChangedHoldout() {
        var images = new ArrayList<Image>();
        for (int p : new int[]{101, 103, 107}) {
            var terms = new ArrayList<Integer>();
            int factorial = 1;
            for (int k = 0; k < 18; k++) {
                terms.add(factorial);
                factorial = factorial * (k + 1) % p;
            }
            images.add(new Image(p, -5, terms));
        }
        var dense = RegelsucheDiscovery.searchModularPolynomialRecurrence(3, 5, 3, images).orElseThrow();
        var model = RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(3, 5, 3, images).orElseThrow();
        assertEquals(dense.coefficients(), model.coefficients());
        assertEquals(1, model.order());
        assertEquals(1, model.indexDegree());
        Image last = images.getLast();
        var corrupted = new ArrayList<>(last.terms());
        corrupted.set(corrupted.size() - 1, (corrupted.getLast() + 1) % last.prime());
        images.set(images.size() - 1, new Image(last.prime(), last.firstIndex(), corrupted));
        assertTrue(RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(1, 1, 3, images).isEmpty());
    }

    @Test
    void rejectsUnalignedFieldsAndDoesNotInventAUniqueZeroRelation() {
        var zeros = new Image(3, -12, java.util.Collections.nCopies(14, 0));
        assertTrue(RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(3, 5, 2, List.of(zeros)).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(
                2, 1, 2, List.of(zeros, zeros)));
        var shifted = new Image(5, -11, zeros.terms());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(
                2, 1, 2, List.of(zeros, shifted)));
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(
                17, 1, 2, List.of(zeros)));
    }

    @Test
    @EnabledIfSystemProperty(named = "eightRowInterpolationStudy", matches = "true")
    void recoversAllEightRowIntegerCoefficientsThroughTheSdk() throws Exception {
        List<Integer> primes = new ArrayList<>(List.of(998244353, 1004535809));
        for (int k = 1_000_000_000 / 4096; primes.size() < 50; k--) {
            int p = 4096 * k + 1;
            if (!primes.contains(p) && PrimeField.isPrimeModulus(p)) primes.add(p);
        }
        var images = primes.parallelStream().map(prime -> new Image(prime, 1, IntStream.rangeClosed(1, 1100)
                .map(n -> ShiftedStripTableaux.residues(8, n, prime)[8]).boxed().toList())).toList();
        var model = RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(6, 160, 50, images).orElseThrow();
        assertEquals(6, model.order());
        assertEquals(147, model.indexDegree());
        var expected = new ArrayList<BigInteger>();
        var path = Path.of("..", "docs", "research", "shifted-strip-width", "eight-operator.tsv");
        for (String line : Files.readAllLines(path).stream().skip(1).toList()) {
            String[] fields = line.split("\\t");
            assertEquals(expected.size() / 148, Integer.parseInt(fields[0]));
            expected.addAll(Arrays.stream(fields[1].split(",")).map(BigInteger::new).toList());
        }
        assertEquals(expected, model.coefficients());
    }
}
