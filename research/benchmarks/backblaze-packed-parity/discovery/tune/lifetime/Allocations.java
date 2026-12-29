package tuning;

import com.backblaze.erasure.ReedSolomon;
import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.Random;

/** Diagnostic cross-check, outside JMH. Only allocation by this thread is counted. */
public class Allocations {
    public static void main(String[] args) {
        var bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        if (!bean.isThreadAllocatedMemoryEnabled()) throw new UnsupportedOperationException();
        var random = new Random(1785);
        var data = new byte[20][4096];
        for (byte[] row : data) random.nextBytes(row);
        var loop = new Study.Switch();
        var codec = new ReedSolomon(17,3,loop);
        bean.getCurrentThreadAllocatedBytes();
        long before = bean.getCurrentThreadAllocatedBytes();
        loop.active = Choices.make(args[0]);
        codec.encodeParity(data,0,4096);
        long first = bean.getCurrentThreadAllocatedBytes() - before;
        for (int i=0;i<32768;i++) encode(codec,data,i);
        before = bean.getCurrentThreadAllocatedBytes();
        for (int i=0;i<8192;i++) encode(codec,data,i);
        long warm = bean.getCurrentThreadAllocatedBytes() - before;
        if (!ReedSolomon.create(17,3).isParityCorrect(data,0,4096)) throw new AssertionError();
        System.out.println(args[0]+","+first+","+warm);
    }
    private static void encode(ReedSolomon codec, byte[][] data, int i) {
        data[0][i%4096]++;
        codec.encodeParity(data,0,4096);
    }
}
