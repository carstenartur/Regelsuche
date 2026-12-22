package qualification;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** Diagnostic replica. Never pool these forks with the uninstrumented trials. */
@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=0)
@Measurement(iterations=322)
@Fork(1)
@Threads(1)
public class Worker {
    @Param({"20","21"}) public int block;
    private static native void start();
    private static native void snapshot(long[] values);
    private static native void stop();
    private final Life life = new Life();
    private final long[] before = new long[9];
    private final long[] after = new long[9];
    private final StringBuilder rows = new StringBuilder(50000);
    private int index;

    @Setup(Level.Trial) public void init() {
        System.load(System.getProperty("diagnostic.lib"));
        life.kib = 4;
        life.block = block;
        life.init();
        start();
        snapshot(before);
        rows.append("block,pair,variant,calls,task_ns,cycles,instructions,cache_misses,ref_cycles,")
                .append("voluntary,involuntary,minor_faults,major_faults\n");
    }

    @Setup(Level.Invocation) public void begin() {
        life.choose();
        snapshot(before);
    }

    @Benchmark public byte[][] measure() throws ReflectiveOperationException {
        return life.chunk();
    }

    @TearDown(Level.Invocation) public void end() {
        snapshot(after);
        life.verify();
        int pair = index/2;
        rows.append(block).append(',').append(pair).append(',')
                .append((pair+block+index%2)%2==0 ? "table" : "vector").append(',')
                .append(pair==0 ? 1 : pair==1 ? 8191 : 8192);
        for (int i=0;i<before.length;i++) {
            rows.append(',');
            if (before[i]>=0 && after[i]>=before[i]) rows.append(after[i]-before[i]);
        }
        rows.append('\n');
        index++;
    }

    @TearDown(Level.Trial) public void finish() throws IOException {
        stop();
        Files.writeString(Path.of(System.getProperty("diagnostic.dir"),block+".csv"),rows);
    }
}
