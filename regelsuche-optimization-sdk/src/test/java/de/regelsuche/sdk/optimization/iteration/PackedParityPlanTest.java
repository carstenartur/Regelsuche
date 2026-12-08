package de.regelsuche.sdk.optimization.iteration;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Random;
import org.junit.jupiter.api.Test;

class PackedParityPlanTest {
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
