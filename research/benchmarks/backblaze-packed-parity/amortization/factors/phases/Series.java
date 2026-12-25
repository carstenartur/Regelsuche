package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.lang.reflect.Field;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=5,time=300,timeUnit=TimeUnit.MILLISECONDS)
@Measurement(iterations=6,time=300,timeUnit=TimeUnit.MILLISECONDS)
@Fork(5)
@Threads(1)
@State(Scope.Thread)
public class Series {
    @Param({"16","24","28","32","48","64"}) public int calls;
    @Param({"default","packed"}) public String arm;
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon reference = ReedSolomon.create(17,3);
    private final byte[][] data = new byte[20][4096];
    private final byte[] check = new byte[4096];
    private ReedSolomon codec;
    private Field cached;

    @Setup(Level.Trial)
    public void init() throws Exception {
        Random rng = new Random(93217);
        for (byte[] row:data) rng.nextBytes(row);
        cached = PackedCodingLoop.class.getDeclaredField("cached");
        cached.setAccessible(true);
        codec = arm.equals("packed") ? new ReedSolomon(17,3,adapter) : reference;
    }

    @Setup(Level.Invocation)
    public void reset() throws Exception {
        cached.set(adapter,null);
    }

    @Benchmark
    public byte[][] series() {
        for (int i=0;i<calls;i++) {
            data[0][i]++;
            codec.encodeParity(data,0,4096);
        }
        return data;
    }

    @TearDown(Level.Invocation)
    public void verify() throws Exception {
        if (arm.equals("packed") && cached.get(adapter)==null) throw new AssertionError();
        if (!reference.isParityCorrect(data,0,4096,check)) throw new AssertionError();
        for (int i=0;i<calls;i++) data[0][i]--;
    }
}
