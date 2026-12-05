package de.regelsuche.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class EffectiveResistanceTest {
    private static final int[][] K4 = {{0,1},{0,2},{0,3},{1,2},{1,3},{2,3}};

    @Test void terminalsCanBeUnorderedAndOtherComponentsAreIrrelevant() {
        int[][] graph = {{2,-2,0,0,0},{-2,5,-3,0,0},{0,-3,3,0,0},{0,0,0,1,-1},{0,0,0,-1,1}};
        assertEquals("5/6", EffectiveResistance.maximum(graph, new int[]{2,1,0}).toString());
        assertEquals("5/6", EffectiveResistance.maximum(graph, new int[]{1,2,0}).toString());
        assertEquals("1/3", EffectiveResistance.maximum(graph, new int[]{2,1}).toString());
        assertEquals("0", EffectiveResistance.maximum(graph, new int[]{3}).toString());
        assertThrows(IllegalArgumentException.class, () -> EffectiveResistance.maximum(graph, new int[]{0,3}));
        assertEquals("1/2147483647", EffectiveResistance.maximum(new int[][]{
                {Integer.MAX_VALUE, -Integer.MAX_VALUE},{-Integer.MAX_VALUE, Integer.MAX_VALUE}
        }, new int[]{0,1}).toString());
    }

    @Test void rejectsInvalidTerminalsAndLaplacians() {
        int[][] simple = {{1,-1},{-1,1}};
        for (int[] bad : new int[][]{{0,0}, {}, {-1}, {2}}) {
            assertThrows(IllegalArgumentException.class, () -> EffectiveResistance.maximum(simple,bad));
        }
        for (int[][] invalid : new int[][][]{{}, {{1}}, {{1,-1},{0,0}}, {{-1,1},{1,-1}}, {{1,-1},{-1}},
                new int[EffectiveResistance.MAX_VERTICES+1][0]}) {
            assertThrows(IllegalArgumentException.class, () -> EffectiveResistance.maximum(invalid,new int[]{0}));
        }
    }

    /** Independent oracle: R(a,b) = separating two-component spanning forests / spanning trees. */
    @Test void agreesWithForestEnumerationOnEveryConnectedSimpleFourVertexGraph() {
        int connected = 0;
        for (int graphMask = 1; graphMask < 1 << K4.length; graphMask++) {
            int trees = 0;
            int[][] separatingForests = new int[4][4];
            for (int mask = graphMask; mask != 0; mask = (mask-1) & graphMask) {
                int[] colors = components(mask);
                long count = Arrays.stream(colors).distinct().count();
                if (Integer.bitCount(mask) == 3 && count == 1) trees++;
                if (Integer.bitCount(mask) == 2 && count == 2) countSeparated(colors, separatingForests);
            }
            if (trees == 0) continue;
            connected++;
            int[][] laplacian = laplacian(graphMask);
            for (int[] pair : K4) {
                var expected = new Fraction(BigInteger.valueOf(separatingForests[pair[0]][pair[1]]),
                        BigInteger.valueOf(trees));
                assertEquals(expected, EffectiveResistance.maximum(laplacian,pair), "graph mask " + graphMask);
            }
        }
        assertEquals(38, connected);
    }

    private static int[][] laplacian(int mask) {
        int[][] matrix = new int[4][4];
        for (int i = 0; i < K4.length; i++) {
            if ((mask & (1 << i)) == 0) continue;
            int a = K4[i][0], b = K4[i][1];
            matrix[a][a]++; matrix[b][b]++; matrix[a][b]--; matrix[b][a]--;
        }
        return matrix;
    }

    private static int[] components(int mask) {
        int[] colors = {0,1,2,3};
        for (int i = 0; i < K4.length; i++) {
            if ((mask & (1 << i)) == 0) continue;
            int from = colors[K4[i][0]], to = colors[K4[i][1]];
            for (int v = 0; v < colors.length; v++) if (colors[v] == from) colors[v] = to;
        }
        return colors;
    }

    private static void countSeparated(int[] colors, int[][] counts) {
        for (int[] pair : K4) if (colors[pair[0]] != colors[pair[1]]) counts[pair[0]][pair[1]]++;
    }
}
