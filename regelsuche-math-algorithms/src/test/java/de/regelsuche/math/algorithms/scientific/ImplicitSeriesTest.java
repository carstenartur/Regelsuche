package de.regelsuche.math.algorithms.scientific;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CancellationException;

import org.junit.jupiter.api.Test;

class ImplicitSeriesTest {
    private static final Runnable CHECK = () -> {};

    @Test void planarSquaresAgainstPermutationEnumeration() throws NoSuchAlgorithmException {
        compare(ImplicitSeries.planarSquares(135, CHECK),
                "caffa8755e8eac13b5a2c3f7eed783240a9b2fe01ab842db73284f7d0a0e6ed7",
                "c024e508c0662803dd81aebdf64eec1296e92dd367af7959d56239effef4cf1c");
    }

    @Test void rootedTreesAgainstMultisetProduct() throws NoSuchAlgorithmException {
        compare(ImplicitSeries.rootedTrees(135, CHECK),
                "54e62cfa9dce17f719ecc6617acfc732b5281c3ec1bdbc5c133538264aeceb7d",
                "0e45a08a0eb484835ac090bbb5a313a7d8f05601919d2b16f5976604137e1b88");
    }

    // Independent integer references and exact ranges described in docs/research/implicit-series.md.
    private static void compare(List<BigInteger> values, String prefix, String extension) throws NoSuchAlgorithmException {
        assertEquals(136, values.size());
        assertEquals(prefix, digest(values.subList(0, 36)));
        assertEquals(extension, digest(values.subList(36, 136)));
    }

    private static String digest(List<BigInteger> values) throws NoSuchAlgorithmException {
        var hash = MessageDigest.getInstance("SHA-256");
        for (var n : values) hash.update((n + "\n").getBytes(StandardCharsets.US_ASCII));
        return HexFormat.of().formatHex(hash.digest());
    }

    @Test void otherEquationsAndOddPolygon() {
        var catalan = ImplicitSeries.solve(5, (b,n) -> n == 0 ? ONE : b.power(2, n-1),
                ImplicitSeries::coefficient, CHECK);
        assertEquals("[1, 1, 2, 5, 14, 42]", catalan.toString());
        var triangles = ImplicitSeries.solve(4, (b,n) -> ONE, (b,n) -> b.dihedral(3, n), CHECK);
        assertEquals("[1, 1, 2, 3, 4]", triangles.toString());
    }

    @Test void causalAndResourceLimits() {
        assertThrows(IllegalArgumentException.class, () -> ImplicitSeries.rootedTrees(-1, CHECK));
        assertThrows(IllegalArgumentException.class, () -> ImplicitSeries.planarSquares(257, CHECK));
        assertThrows(CancellationException.class,
                () -> ImplicitSeries.planarSquares(100, () -> { throw new CancellationException(); }));
        assertThrows(IllegalArgumentException.class, () ->
                ImplicitSeries.solve(2, (b,n) -> b.power(2,n), ImplicitSeries::coefficient, CHECK));
        ImplicitSeries.solve(0, (b,n) -> {
            assertThrows(IllegalArgumentException.class, () -> b.substitute(0, 0));
            assertThrows(IllegalArgumentException.class, () -> b.power(-1, 0));
            assertThrows(IllegalArgumentException.class, () -> b.power(257, 0));
            assertThrows(IllegalArgumentException.class, () -> b.dihedral(2, 0));
            assertThrows(IllegalArgumentException.class, () -> b.dihedral(257, 0));
            assertEquals(ONE, b.power(0, 0));
            return ZERO;
        }, ImplicitSeries::coefficient, CHECK);
    }
}
