package de.regelsuche.math.algorithms.iteration;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class BinaryFieldPackingTest {
    private static final IterationLimits LIMITS = new IterationLimits(200_000, 32, 5000);

    @Test void allScalarsAndByteInputsAcrossEveryCapacity() {
        for (int modulus : new int[] {0x11b, 0x11d, 0x13}) {
            var field = BinaryFieldArithmetic.prepare(modulus, LIMITS, () -> false).verified().orElseThrow();
            for (int lanes = 1; lanes <= 8; lanes++) {
                var packed = BinaryFieldPacking.prepare(field, lanes, LIMITS, () -> false).verified().orElseThrow();
                for (int scalar = 0; scalar <= field.mask(); scalar++) for (int value = 0; value < 256; value++) {
                    long input = 0, expected = 0;
                    for (int lane = 0; lane < lanes; lane++) {
                        int element = (value + lane * 37) & 255;
                        input |= (long) element << (8 * lane);
                        expected |= (long) product(scalar, element & field.mask(), modulus) << (8 * lane);
                    }
                    assertEquals(expected, packed.multiply(scalar, input));
                    assertEquals(expected, packed.multiply(scalar - 256, input));
                }
            }
        }
    }

    @Test void layoutAndSourceMutationsCannotAuthorizePacking() {
        var field = BinaryFieldArithmetic.prepare(0x11b, LIMITS, () -> false).verified().orElseThrow();
        for (var invalid : List.of(new BinaryFieldPacking.Plan(0x11d, List.of(0, 8), 0x101),
                new BinaryFieldPacking.Plan(0x11b, List.of(0, 8), 0x103),
                new BinaryFieldPacking.Plan(0x11b, List.of(8, 0), 0x101),
                new BinaryFieldPacking.Plan(0x11b, List.of(0, 7), 0x81),
                new BinaryFieldPacking.Plan(0x11b, List.of(0, 64), 1),
                new BinaryFieldPacking.Plan(0x11b, List.of(), 0)))
            assertTrue(BinaryFieldPacking.verify(field, invalid, LIMITS, () -> false).verified().isEmpty());
        assertTrue(BinaryFieldPacking.prepare(field, 9, LIMITS, () -> false).verified().isEmpty());
        assertTrue(BinaryFieldPacking.prepare(field, 8, new IterationLimits(12, 32, 5000), () -> false).verified().isEmpty());
        assertTrue(BinaryFieldPacking.prepare(field, 8, new IterationLimits(200_000, 7, 5000), () -> false).verified().isEmpty());
        assertEquals("CANCELLED", BinaryFieldPacking.prepare(field, 8, LIMITS, () -> true).reason());
    }

    private static int product(int x, int y, int modulus) {
        int value = 0;
        for (int bit = 0; bit < 8; bit++) if ((x & (1 << bit)) != 0) value ^= y << bit;
        int degree = 31 - Integer.numberOfLeadingZeros(modulus);
        for (int bit = 15; bit >= degree; bit--) if ((value & (1 << bit)) != 0) value ^= modulus << (bit - degree);
        return value;
    }
}
