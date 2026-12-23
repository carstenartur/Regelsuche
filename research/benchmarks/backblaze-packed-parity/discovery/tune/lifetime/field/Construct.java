package tuning;

import com.backblaze.erasure.CodingLoop;
import com.backblaze.erasure.ReedSolomon;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** Include matrix construction and one encoding in an already warm JVM. */
@State(Scope.Thread)
@Fork(1)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=5,time=400,timeUnit=TimeUnit.MILLISECONDS)
@Measurement(iterations=6,time=400,timeUnit=TimeUnit.MILLISECONDS)
public class Construct {
    @Param({"Original","Packed","CompactPREFERRED"}) public String name;
    @Param({"9501"}) public int seed;
    private byte[][] data;
    private CodingLoop loop;
    private int i;

    @Setup public void setup() {
        var random = new Random(seed);
        data = new byte[20][4096];
        for (var row:data) random.nextBytes(row);
    }

    @Benchmark public byte[][] createAndEncode() {
        loop = Choices.make(name);
        var codec = new ReedSolomon(17,3,loop);
        data[0][i++ % 4096]++;
        codec.encodeParity(data,0,4096);
        return data;
    }

    @TearDown(Level.Iteration) public void check() {
        if (loop instanceof Guarded g && g.executions!=1) throw new AssertionError("fallback");
        if (!ReedSolomon.create(17,3).isParityCorrect(data,0,4096)) throw new AssertionError("parity");
    }
}
