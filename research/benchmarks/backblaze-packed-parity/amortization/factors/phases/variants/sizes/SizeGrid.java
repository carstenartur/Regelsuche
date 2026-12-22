package qualification;

import com.backblaze.erasure.ReedSolomon;
import com.sun.management.ThreadMXBean;
import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=240)
@Measurement(iterations=320)
@Threads(1)
@Fork(1)
public class SizeGrid {
    private static final int[][] GRID = {
        {1,4,8,16,32,64,80,96,112,128,192,256},
        {1,2,4,8,12,16,24,28,32,40,48,64},
        {1,2,3,4,5,6,7,8,12,16},
        {1,2,3,4,6,8}
    };
    @Param({"default","old","counts","scratch","cache","cold","all"}) public String variant;
    @Param("0") public int block;
    private final ThreadMXBean mx = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon reference = ReedSolomon.create(17,3);
    private final byte[][][] buffers = new byte[4][][];
    private final byte[] check = new byte[65536];
    private final long[] bytes = new long[560];
    private final int[] sizes = new int[560], lengths = new int[560];
    private ReedSolomon codec;
    private Field cached;
    private AtomicReferenceArray<?> maps;
    private int index, size, calls;
    private byte[][] data;
    private long before;

    @Setup(Level.Trial) public void init() throws Exception {
        if (!mx.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException("allocation counter unavailable");
        for (int i=0;i<4;i++) {
            var random = new Random(93217+block);
            buffers[i] = new byte[20][1024 << (2*i)];
            for (byte[] row:buffers[i]) random.nextBytes(row);
        }
        cached = PackedCodingLoop.class.getDeclaredField("cached");
        cached.setAccessible(true);
        codec = variant.equals("default") ? reference : new ReedSolomon(17,3,adapter);
        if (variant.equals("cold")) {
            var f = PackedParityPlan.class.getDeclaredField("MAPS");
            f.setAccessible(true);
            maps = (AtomicReferenceArray<?>)f.get(null);
        }
    }

    @Setup(Level.Invocation) public void reset() throws Exception {
        int position = (13*(index%40) + 7*(index/40) + 11*block)%40;
        int which = 0;
        while (position>=GRID[which].length) position-=GRID[which++].length;
        data = buffers[which];
        size = sizes[index] = data[0].length;
        calls = lengths[index] = GRID[which][position];
        if (maps!=null) for (int i=0;i<maps.length();i++) maps.set(i,null);
        cached.set(adapter,null);
        before = mx.getCurrentThreadAllocatedBytes();
    }

    @Benchmark public byte[][] series() {
        for (int i=0;i<calls;i++) {
            data[0][i]++;
            codec.encodeParity(data,0,size);
        }
        return data;
    }

    @TearDown(Level.Invocation) public void verify() throws Exception {
        bytes[index]=mx.getCurrentThreadAllocatedBytes()-before;
        if (before<0 || bytes[index]<0 || (codec!=reference && cached.get(adapter)==null)) throw new AssertionError();
        if (!reference.isParityCorrect(data,0,size,check)) throw new AssertionError();
        for (int i=0;i<calls;i++) data[0][i]--;
        index++;
    }

    @TearDown(Level.Trial) public void dump() throws Exception {
        if (index!=560) throw new AssertionError(index);
        var text=new StringBuilder("iteration,shard_bytes,calls,allocated_bytes\n");
        for (int i=240;i<index;i++) text.append(i).append(',').append(sizes[i]).append(',')
            .append(lengths[i]).append(',').append(bytes[i]).append('\n');
        Files.writeString(Path.of(System.getProperty("study.output")),text);
    }
}
