package qualification;

import com.backblaze.erasure.CodingLoop;
import com.backblaze.erasure.Galois;
import com.backblaze.erasure.InputOutputByteTableCodingLoop;
import java.util.Arrays;

/** Adversarial calls against the exact upstream fallback, including partial writes and state changes. */
public final class AdapterChecks {
    private AdapterChecks() {}

    public static void main(String[] args) {
        var candidate = new PackedCodingLoop();
        var source = new InputOutputByteTableCodingLoop();
        byte[][] matrix = {{1,2},{3,4}};
        byte[][] input = {{1,2,3,4},{5,6,7,8}};
        same(candidate, source, matrix, input, 0);
        byte saved = Galois.MULTIPLICATION_TABLE[2][5];
        try {
            Galois.MULTIPLICATION_TABLE[2][5] ^= 0x33;
            same(candidate, source, matrix, input, 0);
        } finally {
            Galois.MULTIPLICATION_TABLE[2][5] = saved;
        }
        matrix[1][0] = 93;
        same(candidate, source, matrix, input, 0);
        matrix[1][0] = 3;
        for (int layout = 1; layout <= 4; layout++) same(candidate, source, matrix, input, layout);
    }

    private static void same(CodingLoop candidate, CodingLoop source, byte[][] matrix, byte[][] input, int layout) {
        byte[][] actual = run(candidate, matrix, input, layout);
        byte[][] expected = run(source, matrix, input, layout);
        if (!Arrays.deepEquals(actual, expected)) throw new AssertionError("Adapter mismatch for layout " + layout);
    }

    private static byte[][] run(CodingLoop loop, byte[][] matrix, byte[][] inputs, int layout) {
        byte[][] data = {inputs[0].clone(),inputs[1].clone()};
        byte[][] coefficients = {matrix[0].clone(),matrix[1].clone()};
        byte[][] parity = {new byte[4],new byte[4]};
        switch (layout) {
            case 1 -> parity[1] = data[1];
            case 2 -> parity[1] = parity[0];
            case 3 -> parity[1] = new byte[2];
            case 4 -> parity[0] = coefficients[1];
            default -> { }
        }
        Class<?> thrown = null;
        try {
            loop.codeSomeShards(coefficients,data,2,parity,2,0,4);
        } catch (IndexOutOfBoundsException failure) {
            thrown = failure.getClass();
        }
        boolean valid = layout < 3;
        if (valid ? thrown != null : thrown != ArrayIndexOutOfBoundsException.class) {
            throw new AssertionError("Unexpected exception for layout " + layout + ": " + thrown);
        }
        return new byte[][] {data[0],data[1],coefficients[0],coefficients[1],parity[0],parity[1]};
    }
}
