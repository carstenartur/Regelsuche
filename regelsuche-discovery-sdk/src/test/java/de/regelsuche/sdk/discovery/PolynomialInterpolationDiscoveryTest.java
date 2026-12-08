package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.ModularRecurrenceLift.Image;
import de.regelsuche.polynomial.PrimeField;
import java.io.IOException;
import java.io.UncheckedIOException;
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
        verifyStudy(8, 1100, 4096, 50, 6, 160, 147, "eight-operator.tsv", null);
    }

    @Test
    @EnabledIfSystemProperty(named = "nineRowInterpolationStudy", matches = "true")
    void recoversAllNineRowIntegerCoefficientsThroughTheSdk() throws IOException {
        String cache = System.getProperty("nineRowPrimeImageDirectory");
        verifyStudy(9, 2820, 8192, 102, 8, 320, 305, "nine-operator.tsv", cache == null ? null : Path.of(cache));
    }

    private static void verifyStudy(int height, int observations, int stride, int fields, int order,
            int maximumDegree, int expectedDegree, String operatorFile, Path independentImages) throws IOException {
        List<Integer> primes = new ArrayList<>(List.of(998244353, 1004535809));
        for (int k = 1_000_000_000 / stride; primes.size() < fields; k--) {
            int p = stride * k + 1;
            if (!primes.contains(p) && PrimeField.isPrimeModulus(p)) primes.add(p);
        }
        var images = primes.parallelStream().map(prime -> {
            if (independentImages == null) {
                return new Image(prime, 1, IntStream.rangeClosed(1, observations)
                        .map(n -> RegelsucheDiscovery.shiftedStripTableauxResidues(height, n, prime)[height])
                        .boxed().toList());
            }
            return checkedImage(independentImages, height, observations, prime);
        }).toList();
        var model = RegelsucheDiscovery.searchModularPolynomialRecurrenceByInterpolation(
                order, maximumDegree, 50, images).orElseThrow();
        assertEquals(order, model.order());
        assertEquals(expectedDegree, model.indexDegree());
        var expected = new ArrayList<BigInteger>();
        var path = Path.of("..", "docs", "research", "shifted-strip-width", operatorFile);
        for (String line : Files.readAllLines(path).stream().skip(1).toList()) {
            String[] cells = line.split("\t");
            assertEquals(expected.size() / (expectedDegree + 1), Integer.parseInt(cells[0]));
            expected.addAll(Arrays.stream(cells[1].split(",")).map(BigInteger::new).toList());
        }
        assertEquals(expected, model.coefficients());
    }

    private static Image checkedImage(Path directory, int height, int count, int prime) {
        try {
            var terms = new ArrayList<Integer>(count);
            for (String line : Files.readAllLines(directory.resolve(prime + "-widths.tsv"))) {
                String[] columns = line.split("\t");
                assertEquals(height - 2, columns.length);
                assertEquals(terms.size() + 1, Integer.parseInt(columns[0]));
                terms.add(Integer.parseInt(columns[columns.length - 1]));
            }
            assertEquals(count, terms.size());
            for (int n : new int[]{8, count - 50, count}) {
                int direct = RegelsucheDiscovery.shiftedStripTableauxResidues(height, n, prime)[height];
                assertEquals(direct, terms.get(n - 1).intValue());
            }
            return new Image(prime, 1, terms);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
