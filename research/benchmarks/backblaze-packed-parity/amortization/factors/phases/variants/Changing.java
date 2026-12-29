package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** Rotate triples of actual parity rows from a larger systematic matrix.
 * Only encode and parity verification use these rows. No decoding here. */
@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=140)
@Measurement(iterations=168)
@Threads(1)
@Fork(1)
public class Changing {
    @Param({"default","old","all"}) public String variant;
    @Param("0") public int block;
    private final Grid grid = new Grid();
    private byte[][] source;
    private byte[][] reference;
    private byte[][] target;
    private int index;

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        var f = owner.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(owner);
    }

    @Setup(Level.Trial)
    public void init() throws Exception {
        grid.variant = variant;
        grid.block = block;
        grid.init();
        source = (byte[][])field(ReedSolomon.create(17,96),"parityRows");
        Object series = field(grid,"series");
        reference = (byte[][])field(field(series,"reference"),"parityRows");
        target = (byte[][])field(field(series,"codec"),"parityRows");
    }

    @Setup(Level.Invocation) public void before() throws Exception {
        grid.before();
        int start = 3*((block+index++)%32);
        System.arraycopy(source,start,reference,0,3);
        System.arraycopy(source,start,target,0,3);
    }

    @Benchmark public byte[][] series() { return grid.series(); }
    @TearDown(Level.Invocation) public void after() throws Exception { grid.after(); }
    @TearDown(Level.Trial) public void check() { grid.check(); }
}
