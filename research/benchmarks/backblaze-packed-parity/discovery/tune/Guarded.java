package tuning;

import com.backblaze.erasure.*;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk.PackedParity;
import java.util.Arrays;

/** Trial-local, single-worker adapter. No sharing between workers or concurrent mutation. */
abstract class Guarded extends CodingLoopBase {
    private final CodingLoop fallback = new InputOutputByteTableCodingLoop();
    private PackedParity plan;
    int executions;
    abstract void build(byte[][] table, byte[][] matrix);
    abstract void run(byte[][] x, byte[][] y, int start, int end);

    @Override public final void codeSomeShards(byte[][] m, byte[][] x, int n, byte[][] y,
            int k, int start, int count) {
        byte[][] table = Galois.MULTIPLICATION_TABLE;
        if (n == 17 && k == 3 && start >= 0 && count >= 0 && start <= Integer.MAX_VALUE - count
                && valid(x, y, m, table, start + count)) {
            if (plan == null && Arrays.deepEquals(m, Choices.MATRIX)) {
                var ready = TableXorReductionSdk.preparePackedParity(table, m, n, k).orElse(null);
                if (ready != null) {
                    build(table, m);
                    plan = ready;
                }
            }
            if (plan != null && plan.matchesSource(table, m, n, k)) {
                run(x, y, start, start + count);
                executions++;
                return;
            }
        }
        fallback.codeSomeShards(m, x, n, y, k, start, count);
    }

    private static boolean valid(byte[][] x, byte[][] y, byte[][] m, byte[][] t, int end) {
        if (x == null || y == null || m == null || t == null || x.length < 17 || y.length < 3) return false;
        for (int i = 0; i < 17; i++) if (x[i] == null || x[i].length < end) return false;
        for (int o = 0; o < 3; o++) {
            var a = y[o];
            if (a == null || a.length < end) return false;
            for (int i = 0; i < 17; i++) if (a == x[i]) return false;
            for (int b = 0; b < o; b++) if (a == y[b]) return false;
            for (var b : t) if (a == b) return false;
            for (var b : m) if (a == b) return false;
        }
        return true;
    }

    final void tail(byte[][] x, byte[][] y, int j, int end) {
        if (j < end && !plan.encode(x, y, j, end - j)) throw new AssertionError();
    }
}
