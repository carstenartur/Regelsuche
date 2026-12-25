package tuning;

import com.backblaze.erasure.ReedSolomon;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** Exactly one batch per new JVM. No warmup or previous parity call. */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
@Fork(1)
@Warmup(iterations=0)
@Measurement(iterations=1,batchSize=1)
public class Cold {
    @Param({"Packed"}) public String name;
    @Param({"1","256","4096","32768"}) public int calls;
    @Param({"0"}) public int seed;
    private byte[][] data;
    private ReedSolomon codec;
    private Study.Switch loop;

    @Setup public void setup() {
        var random = new Random(seed);
        data = new byte[20][4096];
        for (byte[] row:data) random.nextBytes(row);
        loop = new Study.Switch();
        codec = new ReedSolomon(17,3,loop);
    }

    @Benchmark public byte[][] firstBatch() {
        loop.active = Choices.make(name);
        for (int i=0; i<calls; i++) {
            data[0][i%4096]++;
            codec.encodeParity(data,0,4096);
        }
        return data;
    }

    @TearDown public void check() {
        if (loop.active instanceof Guarded g && g.executions != calls) throw new AssertionError();
        if (!ReedSolomon.create(17,3).isParityCorrect(data,0,4096)) throw new AssertionError();
    }
}
