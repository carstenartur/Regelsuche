package qualification;

import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** Matching empty harness and mutation-only checks. Do not subtract these scores. */
@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=0)
@Measurement(iterations=322)
@Fork(3)
@Threads(1)
public class Control {
    private final byte[][] rows = new byte[20][4096];
    private int index;
    private int calls;

    @Setup(Level.Invocation) public void choose() {
        int pair = index++ / 2;
        calls = pair==0 ? 1 : pair==1 ? 8191 : 8192;
    }

    @Benchmark public byte[][] empty() { return rows; }

    @Benchmark public byte[][] mutationOnly() {
        for (int i=0;i<calls;i++) rows[0][0]++;
        return rows;
    }

    @TearDown(Level.Invocation) public void restore() {
        rows[0][0]=0;
    }
}
