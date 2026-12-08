package qualification;

import com.backblaze.erasure.CodingLoopBase;
import com.backblaze.erasure.Galois;
import com.backblaze.erasure.InputOutputByteTableCodingLoop;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk.PackedParity;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk;

/** Drop-in loop for upstream ReedSolomon. Concurrent mutation of caller arrays is unsupported. */
public final class PackedCodingLoop extends CodingLoopBase {
    private final InputOutputByteTableCodingLoop original = new InputOutputByteTableCodingLoop();
    private volatile PackedParity cached;

    @Override public void codeSomeShards(byte[][] matrix, byte[][] inputs, int inputCount,
                                         byte[][] outputs, int outputCount, int offset, int length) {
        byte[][] table = Galois.MULTIPLICATION_TABLE;
        var plan = cached;
        if (plan == null) {
            plan = TableXorReductionSdk.preparePackedParity(table, matrix, inputCount, outputCount).orElse(null);
            cached = plan;
        }
        if (plan != null && plan.matchesSource(table, matrix, inputCount, outputCount)
                && independentDestinations(outputs, outputCount, matrix, table)
                && plan.encode(inputs, outputs, offset, length)) return;
        original.codeSomeShards(matrix, inputs, inputCount, outputs, outputCount, offset, length);
    }

    private static boolean independentDestinations(byte[][] outputs, int count, byte[][] matrix, byte[][] table) {
        if (outputs == null || outputs.length < count) return false;
        for (int i = 0; i < count; i++) {
            for (byte[] row : table) if (outputs[i] == row) return false;
            for (byte[] row : matrix) if (outputs[i] == row) return false;
        }
        return true;
    }
}
