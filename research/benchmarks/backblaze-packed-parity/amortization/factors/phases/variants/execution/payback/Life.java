package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.SingleShotTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=0)
@Measurement(iterations=66)
@Threads(1)
@Fork(1)
public class Life {
    @Param({"1","4","16","64","256","1024"}) public int kib;
    @Param("0") public int block;
    private final HotKernel[] kernels = new HotKernel[2];
    private final ReedSolomon reference = ReedSolomon.create(17,3);
    private int index, arm, n, calls;
    private byte[][] data;
    private byte[] check;

    @Setup(Level.Trial) public void init() {
        n = kib*1024;
        data = new byte[20][n];
        var random = new Random(93217+block);
        for (byte[] row:data) random.nextBytes(row);
        check = new byte[n];
    }

    @Setup(Level.Invocation) public void choose() {
        int pair = index/2;
        arm = (pair+block+index%2)%2;
        calls = pair==0 ? 1 : (32768/kib)-(pair==1 ? 1 : 0);
    }

    @Benchmark public byte[][] chunk() throws ReflectiveOperationException {
        var kernel = kernels[arm];
        if (kernel==null) kernels[arm] = kernel = HotKernel.open(arm==1);
        for (int i=0;i<calls;i++) {
            data[0][0]++;
            kernel.encode(data,n);
        }
        return data;
    }

    @TearDown(Level.Invocation) public void verify() {
        if (!reference.isParityCorrect(data,0,n,check)) throw new AssertionError(index);
        data[0][0] -= (byte)calls;
        index++;
    }
}
