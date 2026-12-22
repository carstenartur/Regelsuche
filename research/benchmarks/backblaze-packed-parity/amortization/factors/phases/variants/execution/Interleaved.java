package qualification;

import com.backblaze.erasure.ReedSolomon;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=320)
@Measurement(iterations=640)
@Threads(1)
@Fork(1)
public class Interleaved {
    @Param("0") public int block;
    private final ThreadMXBean mx = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private final ReedSolomon reference = ReedSolomon.create(17,3);
    private final byte[][] data = new byte[20][4096];
    private final long[] cpu = new long[960], allocated = new long[960];
    private final byte[] check = new byte[4096];
    private final Kernel[] kernels = new Kernel[8];
    private String[] names;
    private int index;
    private Kernel kernel;
    private long start, bytes, measuredFrom;

    @Setup(Level.Trial) public void init() throws Exception {
        if (!mx.isThreadCpuTimeEnabled() || !mx.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException();
        names = Measure.class.getField("variant").getAnnotation(Param.class).value();
        var random = new Random(93217+block);
        for (byte[] row:data) random.nextBytes(row);
        for (int i=0;i<8;i++) {
            kernels[i] = Kernel.create(names[i]);
            kernels[i].encode(data,4096);
            if (!reference.isParityCorrect(data,0,4096,check)) throw new AssertionError(names[i]);
        }
    }

    private int slot(int i) {
        return (3*(i%8)+5*(i/8)+block)%8;
    }

    @Setup(Level.Invocation) public void reset() {
        if (index == 320) measuredFrom = ManagementFactory.getRuntimeMXBean().getUptime();
        kernel = kernels[slot(index)];
        bytes = mx.getCurrentThreadAllocatedBytes();
        start = mx.getCurrentThreadCpuTime();
    }

    @Benchmark public byte[][] encode() {
        data[0][0]++;
        kernel.encode(data,4096);
        return data;
    }

    @TearDown(Level.Invocation) public void checkResult() {
        cpu[index] = mx.getCurrentThreadCpuTime()-start;
        allocated[index] = mx.getCurrentThreadAllocatedBytes()-bytes;
        if (start<0 || bytes<0 || cpu[index]<0 || allocated[index]<0
                || !reference.isParityCorrect(data,0,4096,check)) throw new AssertionError(index);
        data[0][0]--;
        index++;
    }

    @TearDown(Level.Trial) public void save() throws Exception {
        if (index!=960) throw new AssertionError(index);
        var csv = new StringBuilder("iteration,variant,cpu_ns,bytes\n");
        for (int i=320;i<index;i++) csv.append(i).append(',').append(names[slot(i)]).append(',')
                .append(cpu[i]).append(',').append(allocated[i]).append('\n');
        Files.writeString(Path.of(System.getProperty("ledger")),csv);
        Files.writeString(Path.of(System.getProperty("ledger")+".start"), Long.toString(measuredFrom));
    }
}
