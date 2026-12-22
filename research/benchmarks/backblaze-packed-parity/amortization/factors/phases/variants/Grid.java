package qualification;

import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=140)
@Measurement(iterations=168)
@Threads(1)
@Fork(1)
public class Grid {
    private static final int[] LENGTHS = {1,2,3,4,6,8,12,16,24,28,32,40,48,64};
    @Param({"old","counts","scratch","cache","all","cold","default"}) public String variant;
    @Param("0") public int block;
    private Series series;
    private AtomicReferenceArray<?> maps;
    private int index;

    @Setup(Level.Trial)
    public void init() throws Exception {
        series = new Series();
        series.arm = variant.equals("default") ? "default" : "packed";
        series.init();
        if (variant.equals("cold")) {
            var field = PackedParityPlan.class.getDeclaredField("MAPS");
            field.setAccessible(true);
            maps = (AtomicReferenceArray<?>)field.get(null);
        }
    }

    @Setup(Level.Invocation)
    public void before() throws Exception {
        // Step five visits every length exactly once per sweep of fourteen.
        int pos = (5 * (index % LENGTHS.length) + index / LENGTHS.length + block) % LENGTHS.length;
        series.calls = LENGTHS[pos];
        index++;
        if (maps != null) for (int i=0;i<maps.length();i++) maps.set(i,null);
        series.reset();
    }

    @Benchmark public byte[][] series() { return series.series(); }
    @TearDown(Level.Invocation) public void after() throws Exception { series.verify(); }
    @TearDown(Level.Trial) public void check() {
        if (index != 308) throw new AssertionError("Unexpected series count " + index);
    }
}
