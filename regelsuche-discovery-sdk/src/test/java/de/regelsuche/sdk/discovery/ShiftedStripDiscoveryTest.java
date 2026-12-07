package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.ModularRecurrenceLift;
import de.regelsuche.math.algorithms.sequence.RecurrenceFactorization;
import de.regelsuche.math.algorithms.sequence.ShiftedStripTableaux;
import de.regelsuche.polynomial.PrimeField;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.*;

class ShiftedStripDiscoveryTest {
    @Test void matchesLiteralFillingsBeforeAndAfterRowCompletions() {
        for (int rows = 1; rows <= 6; rows++) {
            for (int width = 1; width <= 10; width++) {
                BigInteger expected = literal(rows, width);
                assertEquals(expected, RegelsucheDiscovery.countShiftedStripTableaux(rows, width));
                if (rows == 6) {
                    assertEquals(expected, RegelsucheDiscovery.countSixRowTableauxByMoments(width));
                    assertEquals(expected, RegelsucheDiscovery.countSixRowTableauxBySingleSum(width));
                }
                for (int prime : List.of(101, 1_000_000_007, Integer.MAX_VALUE)) {
                    int residue = expected.mod(BigInteger.valueOf(prime)).intValueExact();
                    assertEquals(residue, ShiftedStripTableaux.residues(rows, width, prime)[rows]);
                    if (rows == 6) {
                        assertEquals(residue, RegelsucheDiscovery.sixRowTableauxSingleSumResidue(width, prime));
                    }
                }
            }
        }
        assertThrows(IllegalArgumentException.class, () -> ShiftedStripTableaux.residues(6, 10, 79));
        assertThrows(IllegalArgumentException.class, () -> ShiftedStripTableaux.residues(6, 10, 121));
        assertThrows(IllegalArgumentException.class, () -> ShiftedStripTableaux.count(7, 2));
        assertThrows(IllegalArgumentException.class, () -> ShiftedStripTableaux.singleSumResidue(10, 79));
        assertThrows(IllegalArgumentException.class, () -> ShiftedStripTableaux.singleSumResidue(10, 121));
        assertThrows(IllegalArgumentException.class, () -> ShiftedStripTableaux.countSixBySingleSum(0));
    }

    // Enumerate legal topological orderings, extending one row at a time with no determinants or modular arithmetic.
    private static BigInteger literal(int rows, int width) {
        var states = new HashMap<Long, BigInteger>();
        states.put(0L, BigInteger.ONE);
        for (int size = 0; size < rows * width; size++) {
            var next = new HashMap<Long, BigInteger>();
            for (var entry : states.entrySet()) {
                int above = width;
                for (int row = 0; row < rows; row++) {
                    int filled = (int) ((entry.getKey() >>> (4 * row)) & 15);
                    if (filled < width && above >= Math.min(width, filled + 2)) {
                        next.merge(entry.getKey() + (1L << (4 * row)), entry.getValue(), BigInteger::add);
                    }
                    above = filled;
                }
            }
            states = next;
        }
        return states.values().iterator().next();
    }

    @Test void reconstructsFourRowsAndRejectsDamagedHoldout() throws Exception {
        int[] primes = {1_000_000_007, 1_000_000_009, 998_244_353};
        List<ModularRecurrenceLift.Image> inputs = new ArrayList<>();
        for (int p : primes) {
            var terms = IntStream.rangeClosed(1, 45).map(n -> ShiftedStripTableaux.residues(4, n, p)[4]).boxed().toList();
            inputs.add(new ModularRecurrenceLift.Image(p, 1, terms));
        }
        var found = RegelsucheDiscovery.discoverModularPolynomialRecurrence(2, 9, 6, inputs).orElseThrow();
        assertEquals(operators().get(4), found.coefficients());
        assertTrue(RegelsucheDiscovery.discoverModularPolynomialRecurrence(2, 8, 6, inputs).isEmpty());
        List<Integer> damaged = new ArrayList<>(inputs.getFirst().terms());
        damaged.set(44, (damaged.get(44) + 1) % primes[0]);
        inputs.set(0, new ModularRecurrenceLift.Image(primes[0], 1, damaged));
        assertTrue(RegelsucheDiscovery.discoverModularPolynomialRecurrence(2, 9, 6, inputs).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverModularPolynomialRecurrence(
                2, 9, 6, List.of(inputs.get(1), inputs.get(1))));
    }

    @Test void verifiesTheCompleteFactorizationAndRejectsAWrongOrderOrChangedCoefficient() throws Exception {
        var factors = new ArrayList<RecurrenceFactorization.Factor>();
        Path file = Path.of("..", "docs", "research", "shifted-strip-width", "factors.tsv");
        for (String line : Files.readAllLines(file).stream().skip(1).toList()) {
            String[] cells = line.split("\\t");
            factors.add(new RecurrenceFactorization.Factor(integers(cells[1]), integers(cells[2])));
        }
        var flat = operators().get(6);
        List<List<BigInteger>> operator = IntStream.range(0, 5)
                .mapToObj(lag -> flat.subList(47 * lag, 47 * (lag + 1))).toList();
        assertTrue(RegelsucheDiscovery.verifyRecurrenceFactors(operator, factors));
        assertFalse(RegelsucheDiscovery.verifyRecurrenceFactors(operator, factors.reversed()));
        flat.set(0, flat.getFirst().add(BigInteger.ONE));
        assertFalse(RegelsucheDiscovery.verifyRecurrenceFactors(operator, factors));
    }

    private static List<BigInteger> integers(String csv) {
        return Arrays.stream(csv.split(",")).map(BigInteger::new).toList();
    }

    @Test @EnabledIfSystemProperty(named = "shiftedStripStudy", matches = "true")
    void comparesTheFrozenOneSumAtEverySmallWidthAndTheProspectiveSites() throws Exception {
        var op = operators().get(6);
        for (int prime : List.of(998244353, 1004535809)) {
            var mod = BigInteger.valueOf(prime);
            int[] coefficients = op.stream().mapToInt(x -> x.mod(mod).intValueExact()).toArray();
            int[] window = {1, 1, 32, 5741};
            for (int n = 1; n <= 10007; n++) {
                int expected;
                if (n <= 4) {
                    expected = window[n - 1];
                } else {
                    int[] p = new int[5];
                    for (int lag = 0; lag <= 4; lag++) {
                        long sum = 0;
                        for (int j = 46; j >= 0; j--) sum = (sum * (n - 4) + coefficients[47 * lag + j]) % prime;
                        p[lag] = (int) sum;
                    }
                    long sum = 0;
                    for (int lag = 0; lag < 4; lag++) sum = (sum + (long) p[lag] * window[lag]) % prime;
                    expected = (int) ((prime - sum) * BigInteger.valueOf(p[4]).modInverse(mod).longValueExact() % prime);
                    System.arraycopy(window, 1, window, 0, 3);
                    window[3] = expected;
                }
                if (n <= 1024 || n == 10007) {
                    assertEquals(expected, RegelsucheDiscovery.sixRowTableauxSingleSumResidue(n, prime));
                }
                if (n == 10007) System.out.printf("width=10007 prime=%d source=%d%n", prime, expected);
            }
        }
        var expected = new ArrayList<>(List.of(BigInteger.ONE, BigInteger.ONE, BigInteger.valueOf(32), BigInteger.valueOf(5741)));
        for (int n = 1; n <= 1997; n++) {
            BigInteger sum = BigInteger.ZERO;
            BigInteger last = BigInteger.ZERO;
            for (int lag = 0; lag < 5; lag++) {
                BigInteger polynomial = BigInteger.ZERO;
                for (int j = 46; j >= 0; j--) polynomial = polynomial.multiply(BigInteger.valueOf(n)).add(op.get(47 * lag + j));
                if (lag < 4) sum = sum.subtract(polynomial.multiply(expected.get(lag)));
                else last = polynomial;
            }
            var value = sum.divideAndRemainder(last);
            assertEquals(BigInteger.ZERO, value[1]);
            expected.removeFirst();
            expected.add(value[0]);
        }
        assertEquals(expected.getLast(), RegelsucheDiscovery.countSixRowTableauxBySingleSum(2001));
        System.out.printf("width=2001 exact decimal digits=%d%n", expected.getLast().toString().length());
    }

    @Test @EnabledIfSystemProperty(named = "shiftedStripStudy", matches = "true")
    void recoverAllOperatorsAndCheckDistantExactCounts() throws Exception {
        int[] heights = {4, 5, 6};
        int[] orders = {2, 3, 4};
        int[] degrees = {9, 24, 46};
        Map<Integer, List<ModularRecurrenceLift.Image>> samples = new HashMap<>();
        for (int height : heights) samples.put(height, new ArrayList<>());
        int prime = 1_000_000_007;
        for (int index = 0; index < 13; index++) {
            int p = prime;
            int[][] table = IntStream.rangeClosed(1, 250)
                    .mapToObj(n -> ShiftedStripTableaux.residues(6, n, p)).toArray(int[][]::new);
            for (int height : heights) {
                samples.get(height).add(new ModularRecurrenceLift.Image(p, 1,
                        Arrays.stream(table).map(row -> row[height]).toList()));
            }
            do { prime -= 2; } while (!PrimeField.isPrimeModulus(prime));
        }
        var references = operators();
        for (int i = 0; i < heights.length; i++) {
            int height = heights[i];
            var found = RegelsucheDiscovery.searchModularPolynomialRecurrence(6, 60, 10, samples.get(height)).orElseThrow();
            assertEquals(orders[i], found.order());
            assertEquals(degrees[i], found.indexDegree());
            assertEquals(references.get(height), found.coefficients());
            List<BigInteger> window = new ArrayList<>();
            for (int n = 1; n <= found.order(); n++) window.add(literal(height, n));
            for (int start = 1; start + found.order() <= (height == 6 ? 401 : 340); start++) {
                int n = start + found.order();
                var value = found.predict(start, BigInteger.ZERO, window).value().orElseThrow();
                if (n == 251 || n == 340 || n == 401) {
                    assertEquals(RegelsucheDiscovery.countShiftedStripTableaux(height, n), value);
                    if (height == 6) assertEquals(RegelsucheDiscovery.countSixRowTableauxByMoments(n), value);
                }
                window.removeFirst();
                window.add(value);
            }
            System.out.printf("rows=%d order=%d degree=%d exact source checks at widths 251,340%s%n",
                    height, found.order(), found.indexDegree(), height == 6 ? ",401" : "");
        }
    }

    private static Map<Integer, List<BigInteger>> operators() throws Exception {
        var operators = new HashMap<Integer, List<BigInteger>>();
        Path table = Path.of("..", "docs", "research", "shifted-strip-width", "operators.tsv");
        for (String row : Files.readAllLines(table).stream().skip(1).toList()) {
            String[] cells = row.split("\\t");
            operators.computeIfAbsent(Integer.valueOf(cells[0]), ignored -> new ArrayList<>())
                    .addAll(integers(cells[2]));
        }
        return operators;
    }
}
