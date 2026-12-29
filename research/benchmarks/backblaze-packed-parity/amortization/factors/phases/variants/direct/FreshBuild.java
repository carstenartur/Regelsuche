package qualification;

import com.backblaze.erasure.Galois;
import com.backblaze.erasure.ReedSolomon;
import de.regelsuche.math.algorithms.iteration.PackedParityPlan;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReferenceArray;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=4, time=300, timeUnit=TimeUnit.MILLISECONDS)
@Measurement(iterations=6, time=300, timeUnit=TimeUnit.MILLISECONDS)
@Threads(1)
@Fork(1)
public class FreshBuild {
    private byte[][] rows;
    private AtomicReferenceArray<?> maps;

    @Setup(Level.Trial) public void init() throws Exception {
        var f = PackedParityPlan.class.getDeclaredField("MAPS");
        f.setAccessible(true);
        maps = (AtomicReferenceArray<?>) f.get(null);
        var r = ReedSolomon.class.getDeclaredField("parityRows");
        r.setAccessible(true);
        rows = (byte[][])r.get(ReedSolomon.create(17,3));
    }

    @Setup(Level.Invocation) public void reset() {
        for (int i=0;i<maps.length();i++) maps.set(i,null);
    }

    @Benchmark public PackedParityPlan build() {
        return PackedParityPlan.prepare(Galois.MULTIPLICATION_TABLE,rows,17,3).orElseThrow();
    }
}
