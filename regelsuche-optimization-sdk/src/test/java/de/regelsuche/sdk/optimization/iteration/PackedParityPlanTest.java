package de.regelsuche.sdk.optimization.iteration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class PackedParityPlanTest {
    @Test void directAndSearchedPlansAgreeOnEveryByteForEachOutputCount() {
        var table = multiplication();
        byte[][] inputs = new byte[3][256];
        for (int i = 0; i < 256; i++) inputs[1][i] = (byte)i;
        for (int count = 1; count <= 4; count++) {
            byte[][] coefficients = new byte[count][3];
            for (int row = 0; row < count; row++) coefficients[row][1] = (byte)(173 + row);
            var direct = TableXorReductionSdk.preparePackedParity(table, coefficients, 3, count).orElseThrow();
            var searched = TableXorReductionSdk.preparePackedParityWithXorSearch(table, coefficients, 3, count).orElseThrow();
            byte[][] a = new byte[count][256];
            byte[][] b = new byte[count][256];
            assertTrue(direct.encode(inputs, a, 0, 256));
            assertTrue(searched.encode(inputs, b, 0, 256));
            assertTrue(Arrays.deepEquals(a, b));
            for (int row = 0; row < count; row++) {
                for (int i = 0; i < 256; i++) assertEquals((byte)multiply(173 + row, i), a[row][i]);
            }
        }
    }

    @Test void bothBuildersRejectNonlinearMapsWithAndWithoutCachedBasis() {
        var table = multiplication();
        byte[][] matrix = {{43}};
        for (int x : new int[]{0, 3, 83, 255}) {
            // Change the basis on each pass so that checking does not rely on a previous hit.
            for (int v = 0; v < 256; v++) table[43][v] = (byte)multiply((83 + x) & 255, v);
            table[43][x] ^= 1;
            assertTrue(TableXorReductionSdk.preparePackedParity(table, matrix, 1, 1).isEmpty());
            assertTrue(TableXorReductionSdk.preparePackedParityWithXorSearch(table, matrix, 1, 1).isEmpty());
            table[43][x] ^= 1;
            assertTrue(TableXorReductionSdk.preparePackedParity(table, matrix, 1, 1).isPresent());
            table[43][x] ^= 1;
            assertTrue(TableXorReductionSdk.preparePackedParity(table, matrix, 1, 1).isEmpty());
            assertTrue(TableXorReductionSdk.preparePackedParityWithXorSearch(table, matrix, 1, 1).isEmpty());
            table[43][x] ^= 1;
        }
    }

    @Test void packedOutputsMatchDirectIndependentByteMultiplicationIncludingPartialBlocks() {
        var random = new Random(9283);
        byte[][] table = multiplication();
        for (int outputs = 1; outputs <= 4; outputs++) {
            byte[][] matrix = new byte[outputs][17];
            byte[][] inputs = new byte[17][1042];
            byte[][] actual = new byte[outputs][1042];
            byte[][] expected = new byte[outputs][1042];
            for (byte[] row : matrix) random.nextBytes(row);
            for (byte[] row : inputs) random.nextBytes(row);
            for (int i = 0; i < outputs; i++) {
                random.nextBytes(actual[i]);
                expected[i] = actual[i].clone();
                for (int j = 7; j < 1034; j++) {
                    int sum = 0;
                    for (int k = 0; k < inputs.length; k++) {
                        sum ^= multiply(matrix[i][k] & 255, inputs[k][j] & 255);
                    }
                    expected[i][j] = (byte) sum;
                }
            }
            var plan = TableXorReductionSdk.preparePackedParity(table,matrix,inputs.length,outputs).orElseThrow();
            assertTrue(plan.matchesSource(table,matrix,inputs.length,outputs));
            assertTrue(plan.encode(inputs,actual,7,1027));
            assertTrue(Arrays.deepEquals(expected,actual));
            assertTrue(plan.encode(inputs,actual,1042,0));
        }
    }

    @Test void admissionChecksEverySelectedSourceValueAndBindsSnapshot() {
        byte[][] table = multiplication();
        byte[][] matrix = {{0,1},{4,1}};
        var plan = TableXorReductionSdk.preparePackedParity(table,matrix,2,2).orElseThrow();
        table[4][255]++;
        assertFalse(plan.matchesSource(table,matrix,2,2));
        assertTrue(TableXorReductionSdk.preparePackedParity(table,matrix,2,2).isEmpty());
        byte[][] output = new byte[2][1];
        assertTrue(plan.encode(new byte[][] {{(byte)255},{9}},output,0,1));
        assertEquals((byte)(multiply(4,255) ^ 9),output[1][0]);
        table[4][255]--;
        table[22][255]++;
        assertTrue(plan.matchesSource(table,matrix,2,2));
        matrix[0][0] = 1;
        assertFalse(plan.matchesSource(table,matrix,2,2));
    }

    @Test void invalidRangeAndAliasNeverPartiallyWrite() {
        byte[][] table = multiplication();
        byte[][] matrix = {{1},{2}};
        var plan = TableXorReductionSdk.preparePackedParity(table,matrix,1,2).orElseThrow();
        byte[] input = {7,8};
        byte[] target = {91,92};
        byte[][] inputs = {input};
        assertFalse(plan.encode(inputs,new byte[][] {target,input},0,2));
        assertFalse(plan.encode(inputs,new byte[][] {target,target},0,2));
        assertFalse(plan.encode(inputs,new byte[][] {target,new byte[1]},0,2));
        assertFalse(plan.encode(inputs,new byte[][] {target,new byte[2]},1,Integer.MAX_VALUE));
        assertFalse(plan.encode(inputs,new byte[][] {target,null},-1,1));
        assertArrayEquals(new byte[] {91,92},target);
        assertArrayEquals(new byte[] {7,8},input);
        assertTrue(TableXorReductionSdk.preparePackedParity(table,matrix,1,5).isEmpty());
        assertTrue(TableXorReductionSdk.preparePackedParity(table,matrix,0,2).isEmpty());
    }

    @Test void repeatedCoefficientsRespectActualSourceBytesAndFullValidation() {
        byte[][] table = multiplication();
        byte[][] matrix = {{7,7,7},{7,7,7}};
        byte[][] input = {{1,2,3},{4,5,6},{7,8,9}};
        byte[][] result = new byte[2][3];
        for (int factor : new int[]{7, 19, 0, 7}) {
            for (int v = 0; v < 256; v++) table[7][v] = (byte)multiply(factor, v);
            var plan = TableXorReductionSdk.preparePackedParity(table,matrix,3,2).orElseThrow();
            assertTrue(plan.encode(input,result,0,3));
            for (int i = 0; i < 3; i++) {
                byte expected = (byte)multiply(factor,input[0][i]^input[1][i]^input[2][i]);
                assertEquals(expected,result[0][i]);
                assertEquals(expected,result[1][i]);
            }
            // A non-basis mutation must be rejected even on a hit.
            table[7][213] ^= 1;
            assertTrue(TableXorReductionSdk.preparePackedParity(table,matrix,3,2).isEmpty());
        }
    }

    @Test void concurrentEncodersAndEvictionsDoNotChangeAnExistingPlan() throws Exception {
        byte[][] table = multiplication();
        byte[][] matrix = {{1,2,3},{19,37,93},{0,0,0},{-1,4,0}};
        var shared = TableXorReductionSdk.preparePackedParity(table,matrix,3,4).orElseThrow();
        var go = new CountDownLatch(1);
        var tasks = new ArrayList<Future<Void>>();
        try (var pool = Executors.newFixedThreadPool(8)) {
            for (int worker = 0; worker < 8; worker++) {
                int seed = worker;
                tasks.add(pool.submit(() -> {
                    var random = new Random(139 + seed);
                    byte[][] inputs = new byte[3][1032];
                    byte[][] output = new byte[4][1032];
                    go.await();
                    for (int turn = 0; turn < 48; turn++) {
                        for (byte[] row : inputs) random.nextBytes(row);
                        byte[][] other = new byte[4][3];
                        for (byte[] row : other) random.nextBytes(row);
                        var transientPlan = TableXorReductionSdk.preparePackedParity(table,other,3,4).orElseThrow();
                        int length = switch (turn % 4) {
                            case 0 -> 1;
                            case 1 -> 511;
                            case 2 -> 512;
                            default -> 1027;
                        };
                        for (int which = 0; which < 2; which++) {
                            var plan = which == 0 ? shared : transientPlan;
                            var coefficients = which == 0 ? matrix : other;
                            for (byte[] row : output) Arrays.fill(row,(byte)88);
                            assertTrue(plan.encode(inputs,output,3,length));
                            for (int r = 0; r < 4; r++) {
                                assertEquals(88,output[r][2]);
                                assertEquals(88,output[r][3+length]);
                                for (int j = 3; j < length+3; j++) {
                                    int expected = 0;
                                    for (int i = 0; i < 3; i++) {
                                        expected ^= multiply(coefficients[r][i]&255,inputs[i][j]&255);
                                    }
                                    assertEquals((byte)expected,output[r][j]);
                                }
                            }
                        }
                    }
                    return null;
                }));
            }
            go.countDown();
            for (var task : tasks) task.get();
        }
    }

    private static byte[][] multiplication() {
        byte[][] table = new byte[256][256];
        for (int i = 0; i < 256; i++) {
            for (int j = 0; j < 256; j++) table[i][j] = (byte) multiply(i,j);
        }
        return table;
    }

    private static int multiply(int coefficient, int input) {
        int product = 0;
        for (int bit = 0; bit < 8; bit++) {
            if ((input & (1 << bit)) != 0) product ^= coefficient;
            coefficient <<= 1;
            if ((coefficient & 256) != 0) coefficient ^= 0x11d;
        }
        return product;
    }
}
