package tuning;

import com.backblaze.erasure.ReedSolomon;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@Fork(1)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
public class Field {
    @Param({"Original","Packed","CompactPREFERRED"}) public String name;
    @Param({"1"}) public int slots;
    @Param({"9401"}) public int seed;
    @Param({"1"}) public int batch;
    private byte[][][] ring;
    private final Study.Switch loop = new Study.Switch();
    private ReedSolomon codec;
    private int index;
    private final long[] times = new long[129];

    @Setup public void setup() {
        var random = new Random(seed);
        ring = new byte[slots][20][4096];
        for (var set : ring) for (var row : set) random.nextBytes(row);
        codec = new ReedSolomon(17,3,loop);
    }

    private byte[][] encode() {
        var data = ring[index % slots];
        data[0][(index / slots) % 4096]++;
        index++;
        codec.encodeParity(data,0,4096);
        return data;
    }

    @Benchmark @BenchmarkMode(Mode.SingleShotTime)
    @Warmup(iterations=0) @Measurement(iterations=1)
    public long[] fresh() {
        long start = System.nanoTime();
        loop.active = Choices.make(name);
        for (int step=0; step<times.length; step++) {
            int stop = step==0 ? 1 : step*256;
            while (index<stop) encode();
            times[step] = System.nanoTime()-start;
        }
        return times;
    }

    @Benchmark @BenchmarkMode(Mode.AverageTime)
    @Warmup(iterations=5,time=400,timeUnit=TimeUnit.MILLISECONDS)
    @Measurement(iterations=6,time=400,timeUnit=TimeUnit.MILLISECONDS)
    public byte[][] warm() {
        if (batch>0 || loop.active==null) loop.active = Choices.make(name);
        byte[][] result = encode();
        for (int i=1;i<batch;i++) result = encode();
        return result;
    }

    @TearDown public void check() throws java.io.IOException {
        if (loop.active instanceof Guarded g && g.executions!=(batch>0 && times[0]==0 ? batch : index))
            throw new AssertionError("fallback");
        var reference = ReedSolomon.create(17,3);
        for (int i=0;i<Math.min(index,slots);i++)
            if (!reference.isParityCorrect(ring[i],0,4096)) throw new AssertionError("parity");
        if (times[0]>0) {
            var line = new StringBuilder(seed+","+name);
            for (long t: times) line.append(",").append(t);
            java.nio.file.Files.writeString(java.nio.file.Path.of(System.getProperty("series"),seed+name+".csv"),line+"\n");
        }
    }
}
