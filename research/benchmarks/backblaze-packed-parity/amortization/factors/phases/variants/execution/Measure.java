package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations=4, time=350, timeUnit=TimeUnit.MILLISECONDS)
@Measurement(iterations=5, time=300, timeUnit=TimeUnit.MILLISECONDS)
@Threads(1)
@Fork(1)
public class Measure {
    @Param({"Backblaze","Packed","ScalarPlain","ScalarShared","SlicePlain","SliceShared","VectorPlain","VectorShared"})
    public String variant;
    @Param("0") public int block;
    @Param("4096") public int size;
    private Kernel kernel;
    private byte[][] data;
    private final ReedSolomon reference = ReedSolomon.create(17,3);

    @Setup(Level.Trial) public void init() {
        kernel = Kernel.create(variant);
        data = new byte[20][size];
        var random = new Random(93217+block);
        for (byte[] row:data) random.nextBytes(row);
        kernel.encode(data,size);
        verify();
    }

    @Benchmark public byte[][] encode() {
        data[0][0]++;
        kernel.encode(data,size);
        return data;
    }

    @TearDown(Level.Iteration) public void verify() {
        if (!reference.isParityCorrect(data,0,size)) throw new AssertionError(variant);
    }

    /** Exercise every single-column contribution and input byte, plus mixed windows and tails. */
    public static void main(String[] args) throws Exception {
        System.out.println("Preferred byte lanes: "+Kernel.SPECIES.length());
        for (String name:Measure.class.getField("variant").getAnnotation(Param.class).value()) {
            var kernel = Kernel.create(name);
            var expected = ReedSolomon.create(17,3);
            int tested=0;
            for (int input=0;input<17;input++) {
                byte[][] rows=new byte[20][256];
                for (int x=0;x<256;x++) rows[input][x]=(byte)x;
                compare(kernel, expected, rows, 256);
                tested++;
            }
            var random=new Random(1729);
            for (int n:new int[]{1,31,63,64,65,127,128,255,257,511,512,513,1024,4096,16384,65536}) {
                byte[][] rows=new byte[20][n+11];
                for (byte[] row:rows) random.nextBytes(row);
                compare(kernel,expected,rows,n);
                compare(kernel,expected,rows,n);
                tested+=2;
            }
            System.out.println(name+" "+tested+" checks passed");
        }
    }

    private static void compare(Kernel kernel, ReedSolomon ref, byte[][] rows, int n) {
        var copy=Arrays.stream(rows).map(byte[]::clone).toArray(byte[][]::new);
        ref.encodeParity(copy,0,n);
        kernel.encode(rows,n);
        if (!Arrays.deepEquals(rows,copy)) throw new AssertionError(kernel.getClass()+" "+n);
    }
}
