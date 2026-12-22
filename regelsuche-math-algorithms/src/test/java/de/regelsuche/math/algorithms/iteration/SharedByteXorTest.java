package de.regelsuche.math.algorithms.iteration;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SharedByteXorTest {
    @Test void reusedCountersClearEveryActivePrefixAfterGrowthAndShrinkage() {
        var workspace = new SharedByteXor.Workspace();
        var grown = workspace.cleared(37);
        Arrays.fill(grown,(byte)32);
        assertSame(grown,workspace.cleared(8));
        assertEquals(0,grown[63]);
        assertSame(grown,workspace.cleared(36));
        assertEquals(0,grown[36*36-1]);
    }

    @Test void everyPossibleInputMatchesDirectXorWithOneWorkspace() {
        var workspace = new SharedByteXor.Workspace();
        var rng = new Random(19872);
        for (int round = 0; round < 80; round++) {
            int outputs = 4 - round % 4;
            int[] basis = new int[8];
            int mask = -1 >>> (32 - 8*outputs);
            for (int i = 0; i < basis.length; i++) {
                // All 32 output bits can request the same pair.
                basis[i] = round == 0 ? -1 : rng.nextInt() & mask;
            }
            int[] expected = new int[256];
            for (int value = 0; value < expected.length; value++) {
                for (int i = 0; i < basis.length; i++) {
                    if ((value & (1 << i)) != 0) expected[value] ^= basis[i];
                }
            }
            assertArrayEquals(expected,SharedByteXor.compile(basis,outputs,workspace));
        }
    }
}
