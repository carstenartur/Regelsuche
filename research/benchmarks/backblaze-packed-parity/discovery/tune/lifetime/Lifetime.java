package tuning;

import com.backblaze.erasure.ReedSolomon;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import jdk.jfr.Event;
import jdk.jfr.Name;
import org.openjdk.jmh.annotations.*;

/** One uninterrupted lifetime per fork. Keep I/O and parity checking outside it. */
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
@Fork(1)
@Warmup(iterations=0)
@Measurement(iterations=1,batchSize=1)
public class Lifetime {
    @Param({"Packed","CompactPREFERRED"}) public String name;
    @Param({"1024","4096","16384","65536"}) public int size;
    @Param({"9001"}) public int seed;
    private static final int MIB = 1 << 20;
    private final long[] elapsed = new long[129];
    private final Study.Switch loop = new Study.Switch();
    private ReedSolomon codec;
    private byte[][] data;
    private final boolean profile = Boolean.getBoolean("trace.events");

    @Name("study.Interval")
    static class Interval extends Event {
        int calls;
    }

    @Setup public void setup() {
        var random = new Random(seed);
        data = new byte[20][size];
        for (byte[] row : data) random.nextBytes(row);
        codec = new ReedSolomon(17,3,loop);
        if (profile) new Interval().isEnabled();
    }

    @Benchmark public byte[][] firstBatch() {
        long start = System.nanoTime();
        int i = 0;
        for (int step=0; step<elapsed.length; step++) {
            int stop = step == 0 ? 1 : step * MIB / size;
            Interval event = null;
            if (profile) {
                event = new Interval();
                event.calls = stop;
                event.begin();
            }
            if (step == 0) loop.active = Choices.make(name);
            for (; i<stop; i++) {
                data[0][i%size]++;
                codec.encodeParity(data,0,size);
            }
            elapsed[step] = System.nanoTime() - start;
            if (profile) event.commit();
        }
        return data;
    }

    @TearDown public void check() throws IOException {
        if (loop.active instanceof Guarded g && g.executions != 128*MIB/size)
            throw new AssertionError("unexpected fallback");
        if (!ReedSolomon.create(17,3).isParityCorrect(data,0,size)) throw new AssertionError();
        StringBuilder text = new StringBuilder();
        for (long t : elapsed) text.append(t).append('\n');
        Files.writeString(Path.of(System.getProperty("trace.dir"),seed+"-"+name+"-"+size+".ns"),text);
    }
}
