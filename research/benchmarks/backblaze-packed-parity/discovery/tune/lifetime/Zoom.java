package tuning;

import com.backblaze.erasure.ReedSolomon;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** Diagnostic fork only. Event overhead makes these data unsuitable for the main ranking. */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
@Fork(1)
@Warmup(iterations=0)
@Measurement(iterations=1,batchSize=1)
public class Zoom {
    @Param({"9201"}) public int seed;
    private final Study.Switch loop = new Study.Switch();
    private final byte[][] data = new byte[20][4096];
    private ReedSolomon codec;

    @Setup public void setup() {
        var random = new Random(seed);
        for (byte[] row : data) random.nextBytes(row);
        codec = new ReedSolomon(17,3,loop);
        if (!new Lifetime.Interval().isEnabled()) throw new IllegalStateException("Start JFR");
    }

    @Benchmark public byte[][] firstCalls() {
        for (int i=0;i<512;i++) {
            var event = new Lifetime.Interval();
            event.calls = i+1;
            event.begin();
            if (i==0) loop.active = Choices.make("CompactPREFERRED");
            data[0][i]++;
            codec.encodeParity(data,0,4096);
            event.commit();
        }
        return data;
    }

    @TearDown public void check() {
        if (!(loop.active instanceof Guarded g) || g.executions!=512
            || !ReedSolomon.create(17,3).isParityCorrect(data,0,4096)) throw new AssertionError();
    }
}
