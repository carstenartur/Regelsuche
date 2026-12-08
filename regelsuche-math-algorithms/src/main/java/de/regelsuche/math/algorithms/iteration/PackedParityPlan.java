package de.regelsuche.math.algorithms.iteration;

import java.util.Arrays;
import java.util.Optional;

/** Compiles up to four simultaneous linear byte outputs into verified packed lookup words. */
public final class PackedParityPlan {
    private static final int ALPHABET = 256;
    private static final int BLOCK = 512;
    private final int[][] products;
    private final byte[][] coefficients;
    private final byte[][] selectedRows;

    private PackedParityPlan(int[][] products, byte[][] coefficients, byte[][] selectedRows) {
        this.products = products;
        this.coefficients = coefficients;
        this.selectedRows = selectedRows;
    }

    /**
     * Reads the first outputs by inputs coefficients. Each selected byte map must be GF(2)-linear.
     * Zero and repeated coefficients are permitted. Binds all 256 values to the source independently
     * of the circuit search. The bounded geometry fits four outputs per int.
     */
    public static Optional<PackedParityPlan> prepare(byte[][] table, byte[][] matrix, int inputs, int outputs) {
        if (inputs < 1 || inputs > ALPHABET || outputs < 1 || outputs > Integer.BYTES
                || table == null || table.length != ALPHABET || matrix == null || matrix.length < outputs) {
            return Optional.empty();
        }
        byte[][] coefficients = new byte[outputs][];
        byte[][] selected = new byte[ALPHABET][];
        for (int out = 0; out < outputs; out++) {
            if (matrix[out] == null || matrix[out].length < inputs) return Optional.empty();
            coefficients[out] = Arrays.copyOf(matrix[out], inputs);
            for (byte coefficient : coefficients[out]) {
                int index = Byte.toUnsignedInt(coefficient);
                if (table[index] == null || table[index].length != ALPHABET) return Optional.empty();
                if (selected[index] == null) selected[index] = table[index].clone();
            }
        }
        int[][] products = new int[inputs][];
        for (int input = 0; input < inputs; input++) {
            int[] basis = new int[Byte.SIZE];
            for (int bit = 0; bit < Byte.SIZE; bit++) {
                basis[bit] = packedSource(selected, coefficients, input, 1 << bit);
            }
            int[] compiled = SharedByteXor.compile(basis, outputs);
            for (int value = 0; value < ALPHABET; value++) {
                if (compiled[value] != packedSource(selected, coefficients, input, value)) return Optional.empty();
            }
            products[input] = compiled;
        }
        return Optional.of(new PackedParityPlan(products, coefficients, selected));
    }

    private static int packedSource(byte[][] table, byte[][] matrix, int input, int value) {
        int packed = 0;
        for (int out = 0; out < matrix.length; out++) {
            int coefficient = Byte.toUnsignedInt(matrix[out][input]);
            packed |= Byte.toUnsignedInt(table[coefficient][value]) << (Byte.SIZE * out);
        }
        return packed;
    }

    /**
     * Use in adapters with mutable source tables. Source arrays must be stable for the duration
     * of a call, as must any live coefficient/table rows that can also occur in the output.
     */
    public boolean matchesSource(byte[][] table, byte[][] matrix, int inputs, int outputs) {
        if (inputs != products.length || outputs != coefficients.length || table == null
                || table.length != ALPHABET || matrix == null || matrix.length < outputs) return false;
        for (int out = 0; out < outputs; out++) {
            if (matrix[out] == null || matrix[out].length < inputs
                    || !Arrays.equals(matrix[out], 0, inputs, coefficients[out], 0, inputs)) return false;
        }
        for (int i = 0; i < selectedRows.length; i++) {
            if (selectedRows[i] != null && !Arrays.equals(selectedRows[i], table[i])) return false;
        }
        return true;
    }

    /**
     * Evaluate the immutable snapshot on valid disjoint output rows. Returns false without writing
     * on an invalid window or input/output alias. Readers may share input rows.
     */
    public boolean encode(byte[][] inputs, byte[][] outputs, int offset, int length) {
        if (!validWindow(inputs, outputs, offset, length)) return false;
        int[] scratch = new int[Math.min(BLOCK, length)];
        int end = offset + length;
        for (int start = offset; start < end;) {
            int count = Math.min(end - start, BLOCK);
            int[] firstTable = products[0];
            byte[] firstRow = inputs[0];
            for (int j = 0; j < count; j++) scratch[j] = firstTable[Byte.toUnsignedInt(firstRow[start + j])];
            for (int i = 1; i < products.length; i++) {
                int[] table = products[i];
                byte[] row = inputs[i];
                for (int j = 0; j < count; j++) scratch[j] ^= table[Byte.toUnsignedInt(row[start + j])];
            }
            for (int out = 0; out < coefficients.length; out++) {
                byte[] row = outputs[out];
                int shift = Byte.SIZE * out;
                for (int j = 0; j < count; j++) row[start + j] = (byte) (scratch[j] >>> shift);
            }
            start += count;
        }
        return true;
    }

    private boolean validWindow(byte[][] inputs, byte[][] outputs, int offset, int length) {
        if (offset < 0 || length < 0 || inputs == null || inputs.length < products.length
                || outputs == null || outputs.length < coefficients.length) return false;
        for (int i = 0; i < products.length; i++) {
            if (!fits(inputs[i], offset, length)) return false;
        }
        for (int out = 0; out < coefficients.length; out++) {
            byte[] row = outputs[out];
            if (!fits(row, offset, length) || containsRow(inputs, products.length, row)
                    || containsRow(outputs, out, row)) return false;
        }
        return true;
    }

    private static boolean containsRow(byte[][] rows, int count, byte[] target) {
        for (int i = 0; i < count; i++) {
            if (rows[i] == target) return true;
        }
        return false;
    }

    private static boolean fits(byte[] row, int offset, int length) {
        return row != null && offset <= row.length && length <= row.length - offset;
    }
}
