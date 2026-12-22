package qualification;

import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.openjdk.jmh.annotations.*;

/** The same Series call, reset and validation as in the earlier campaign. */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=5,time=500,timeUnit=TimeUnit.MILLISECONDS)
@Measurement(iterations=6,time=500,timeUnit=TimeUnit.MILLISECONDS)
@Fork(1)
@Threads(1)
public class Fixed {
    @Param({"old","counts","scratch","cache","all","cold","default"}) public String variant;
    @Param("28") public int calls;
    final Series series = new Series();
    AtomicReferenceArray<?> maps;

    @Setup(Level.Trial)
    public void init() throws Exception {
        series.arm = variant.equals("default") ? "default" : "packed";
        series.calls = calls;
        series.init();
        if (variant.equals("cold")) {
            var field = PackedParityPlan.class.getDeclaredField("MAPS");
            field.setAccessible(true);
            maps = (AtomicReferenceArray<?>)field.get(null);
        }
    }

    @Setup(Level.Invocation) public void before() throws Exception {
        if (maps != null) for (int i=0;i<maps.length();i++) maps.set(i,null);
        series.reset();
    }

    @Benchmark public byte[][] series() { return series.series(); }
    @TearDown(Level.Invocation) public void after() throws Exception { series.verify(); }
}
