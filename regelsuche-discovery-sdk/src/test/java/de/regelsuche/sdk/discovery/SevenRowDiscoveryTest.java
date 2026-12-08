package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.ModularRecurrenceLift;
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

class SevenRowDiscoveryTest {
    private static final int WIDTHS = 650;
    private static final int HOLDOUT = 30;

    @Test
    @EnabledIfSystemProperty(named = "sevenRowStudy", matches = "true")
    void recoversTheIntegerCandidateAndComparesDistantCounts() throws Exception {
        List<Integer> primes = new ArrayList<>();
        for (int p = 1_000_000_007; primes.size() < 32; p -= 2) {
            if (PrimeField.isPrimeModulus(p)) primes.add(p);
        }
        var images = primes.parallelStream().map(prime -> new ModularRecurrenceLift.Image(prime, 1,
                IntStream.rangeClosed(1, WIDTHS).map(n -> source(n, prime)).boxed().toList())).toList();
        var model = RegelsucheDiscovery.searchModularPolynomialRecurrence(5, 96, HOLDOUT, images).orElseThrow();
        assertEquals(5, model.order());
        assertEquals(94, model.indexDegree());
        List<BigInteger> frozen = new ArrayList<>();
        var file = Path.of("..", "docs", "research", "shifted-strip-width", "seven-operator.tsv");
        for (String line : Files.readAllLines(file).stream().skip(1).toList()) {
            String[] cells = line.split("\\t");
            assertEquals(frozen.size() / 95, Integer.parseInt(cells[0]));
            frozen.addAll(Arrays.stream(cells[1].split(",")).map(BigInteger::new).toList());
        }
        assertEquals(frozen, model.coefficients());
        var window = new ArrayList<>(List.of(BigInteger.ONE, BigInteger.ONE, BigInteger.valueOf(64),
                BigInteger.valueOf(33461), BigInteger.valueOf(69705920)));
        for (int width = 6; width <= 1009; width++) {
            var next = model.next(width - 5, BigInteger.ZERO, window).orElseThrow();
            if (width == 401) {
                assertEquals(RegelsucheDiscovery.countShiftedStripTableaux(7, width), next);
                assertEquals(2303, next.toString().length());
            }
            if (width > WIDTHS - HOLDOUT && width <= WIDTHS) {
                for (var image : images) {
                    assertEquals(image.terms().get(width - 1).intValue(), next.mod(BigInteger.valueOf(image.prime())).intValueExact());
                }
            }
            if (width == 701 || width == 1009) {
                for (int p : List.of(998244353, 1004535809)) {
                    assertEquals(source(width, p), next.mod(BigInteger.valueOf(p)).intValueExact());
                }
            }
            window.removeFirst();
            window.add(next);
        }
    }

    private static int source(int width, int prime) {
        return ShiftedStripTableaux.residues(7, width, prime)[7];
    }
}
