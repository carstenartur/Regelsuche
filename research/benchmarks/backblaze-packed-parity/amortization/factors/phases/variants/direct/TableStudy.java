package qualification;

import com.backblaze.erasure.Galois;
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
@Warmup(iterations=320)
@Measurement(iterations=480)
@Threads(1)
@Fork(1)
public class TableStudy {
    @Param("0") public int block;
    @Param({"xor","basis","direct","default"}) public String variant;
    private static final int[] LENGTHS = {1,2,4,8,16,24,32,64};
    private final ThreadMXBean mx = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon reference = ReedSolomon.create(17,3);
    private final byte[][][] buffers = new byte[4][][];
    private final byte[] check = new byte[65536];
    private final long[] bytes = new long[800];
    private final int[] tasks = new int[800];
    private ReedSolomon codec;
    private Field cached;
    private AtomicReferenceArray<?> maps;
    private int index, task, size, calls;
    private byte[][] data, rows;
    private long before;
    private PackedParityPlan result;
    private boolean standard;

    private PackedParityPlan prepare() {
        return PackedParityPlan.prepare(Galois.MULTIPLICATION_TABLE,rows,17,3).orElseThrow();
    }

    @Setup(Level.Trial) public void init() throws Exception {
        if (!mx.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException();
        for (int i=0;i<4;i++) {
            var random = new Random(93217+block);
            buffers[i] = new byte[20][1024 << (2*i)];
            for (byte[] row:buffers[i]) random.nextBytes(row);
        }
        standard = variant.equals("default");
        cached = PackedCodingLoop.class.getDeclaredField("cached");
        cached.setAccessible(true);
        codec = standard ? reference : new ReedSolomon(17,3,adapter);
        var f = PackedParityPlan.class.getDeclaredField("MAPS");
        f.setAccessible(true);
        maps = (AtomicReferenceArray<?>) f.get(null);
        var r = ReedSolomon.class.getDeclaredField("parityRows");
        r.setAccessible(true);
        rows = (byte[][])r.get(reference);
        if (!standard) checkPlan();
    }

    private void clearMaps() {
        for (int i=0;i<maps.length();i++) maps.set(i,null);
    }

    private void checkPlan() throws Exception {
        var p = PackedParityPlan.class.getDeclaredField("products");
        p.setAccessible(true);
        int[][] tables = (int[][])p.get(prepare());
        for (int i=0;i<17;i++) for (int x=0;x<256;x++) {
            int word = 0;
            for (int o=0;o<3;o++) word |= (Galois.MULTIPLICATION_TABLE[rows[o][i]&255][x]&255) << (8*o);
            if (tables[i][x]!=word) throw new AssertionError();
        }
        byte[][] bad = Galois.MULTIPLICATION_TABLE.clone();
        int slot = rows[0][0]&255;
        bad[slot] = bad[slot].clone();
        bad[slot][83] ^= 1;
        for (int j=0;j<2;j++) {
            if (j==1) clearMaps();
            if (PackedParityPlan.prepare(bad,rows,17,3).isPresent()) throw new AssertionError();
        }
    }

    @Setup(Level.Invocation) public void reset() throws Exception {
        task = tasks[index] = (5*(index%16)+3*(index/16)+7*block)%16;
        data = buffers[task>=2 && task<6 ? task-2 : 1];
        size = data[0].length;
        calls = task>=6 && task<14 ? LENGTHS[task-6] : task==15 ? 16 : 1;
        if (!standard) {
            cached.set(adapter,null);
            if (task==0 || (task>=6 && task<14)) clearMaps();
            else if (task>=2 && task<6) codec.encodeParity(data,0,size);
        }
        result = null;
        before = mx.getCurrentThreadAllocatedBytes();
    }

    @Benchmark public Object operation() {
        if (task<2 && !standard) return result = prepare();
        for (int i=0;i<calls;i++) {
            data[0][i]++;
            codec.encodeParity(data,0,size);
        }
        return data;
    }

    @TearDown(Level.Invocation) public void verify() throws Exception {
        bytes[index]=mx.getCurrentThreadAllocatedBytes()-before;
        if (before<0 || bytes[index]<0) throw new AssertionError();
        if (task<2 && !standard) {
            if (!result.matchesSource(Galois.MULTIPLICATION_TABLE,rows,17,3)) throw new AssertionError();
        } else {
            if (!standard && cached.get(adapter)==null) throw new AssertionError();
            if (!reference.isParityCorrect(data,0,size,check)) throw new AssertionError();
            for (int i=0;i<calls;i++) data[0][i]--;
        }
        index++;
    }

    @TearDown(Level.Trial) public void dump() throws Exception {
        if (index!=800) throw new AssertionError(index);
        var text=new StringBuilder("iteration,task,allocated_bytes\n");
        for (int i=320;i<index;i++) text.append(i).append(',').append(tasks[i]).append(',')
            .append(bytes[i]).append('\n');
        Files.writeString(Path.of(System.getProperty("study.output")),text);
    }
}
