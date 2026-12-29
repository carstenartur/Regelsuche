import com.backblaze.erasure.*;
import java.nio.file.*;

/** Pass the actual AST-derived layout and the upstream matrix to the source emitter. */
public final class Extract extends CodingLoopBase {
    public static void main(String[] args) throws Exception {
        var match = LoopReader.read(Files.readString(Path.of(args[0])), "codeSomeShards").orElseThrow();
        var c = Discovery.propose(match, 17, 3, 17408).orElseThrow();
        if (match.transposed() || c.merge() != Discovery.Op.OR || c.fold() != Discovery.Op.XOR)
            throw new IllegalStateException("unsupported lowering");
        for (int shift : c.proof().shifts()) System.out.print(shift + " ");
        System.out.println();
        new ReedSolomon(17, 3, new Extract()).encodeParity(new byte[20][1], 0, 1);
    }

    @Override public void codeSomeShards(byte[][] matrix, byte[][] data, int n,
            byte[][] outputs, int k, int start, int count) {
        for (int o = 0; o < k; o++) {
            for (int i = 0; i < n; i++) System.out.print((matrix[o][i] & 255) + " ");
            System.out.println();
        }
    }
}
