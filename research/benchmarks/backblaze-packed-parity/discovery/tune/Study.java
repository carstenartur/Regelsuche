package tuning;

import com.backblaze.erasure.*;
import org.openjdk.jmh.annotations.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
public class Study {
    @Param({"Packed"}) public String name;
    @Param({"4096"}) public int size;
    @Param({"0"}) public int calls;
    @Param({"1785"}) public int seed;
    private byte[][] data;
    private ReedSolomon codec;
    private final Switch loop = new Switch();

    static final class Switch extends CodingLoopBase {
        CodingLoop active;
        @Override public void codeSomeShards(byte[][] rows, byte[][] x, int n,
                byte[][] y, int k, int start, int count) {
            active.codeSomeShards(rows,x,n,y,k,start,count);
        }
    }

    private static byte[][] makeData(int size, int seed) {
        var random = new Random(seed);
        var data = new byte[20][size];
        for (byte[] row : data) random.nextBytes(row);
        return data;
    }

    @Setup public void setup() {
        data = makeData(size,seed);
        loop.active = Choices.make(name);
        codec = new ReedSolomon(17,3,loop);
        codec.encodeParity(data,0,size);
        verify();
    }

    @Benchmark public byte[][] workload() {
        if (calls > 0) loop.active = Choices.make(name);
        int repeat = calls == 0 ? 1 : calls;
        for (int i = 0; i < repeat; i++) {
            data[0][i % size]++;
            codec.encodeParity(data,0,size);
        }
        return data;
    }

    @TearDown(Level.Iteration) public void verify() {
        if (loop.active instanceof Guarded g && g.executions == 0)
            throw new AssertionError("unexpected fallback");
        if (!ReedSolomon.create(17,3).isParityCorrect(data,0,size))
            throw new AssertionError(name);
    }

    public static void main(String[] args) {
        for (String id : args) {
            var impl = Choices.make(id);
            var test = new ReedSolomon(17,3,impl);
            var ref = ReedSolomon.create(17,3);
            int runs = 0;
            for (int offset : new int[]{0,5}) {
                for (int n : new int[]{0,1,2,15,16,31,32,63,64,65,127,128,511,512,513,1024,2049,4096,65536}) {
                    var x = makeData(n+11,1785+n);
                    var y = makeData(n+11,1785+n);
                    ref.encodeParity(x,offset,n);
                    test.encodeParity(y,offset,n);
                    if (!Arrays.deepEquals(x,y)) throw new AssertionError(id+" "+n);
                    runs++;
                }
            }
            if (impl instanceof Guarded g && g.executions != runs) throw new AssertionError("fallback");
            System.out.println("PASS "+id+" windows="+runs);
        }
        System.out.println("Preferred byte lanes "+jdk.incubator.vector.ByteVector.SPECIES_PREFERRED.length());
    }
}
