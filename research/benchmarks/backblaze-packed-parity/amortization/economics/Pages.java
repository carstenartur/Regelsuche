package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.util.Random;
import java.lang.management.ManagementFactory;

/** Controlled heap pre-touch experiment; one new plan per packed series. */
public final class Pages {
    private static native void snapshot(long[] dest);
    public static void main(String[] args) throws Exception {
        System.loadLibrary("usage");
        var stock = ReedSolomon.create(17,3);
        var adapter = new PackedCodingLoop();
        var packed = new ReedSolomon(17,3,adapter);
        var cache = PackedCodingLoop.class.getDeclaredField("cached");
        cache.setAccessible(true);
        var mx = ManagementFactory.getThreadMXBean();
        mx.setThreadCpuTimeEnabled(true);
        int fork = Integer.parseInt(args[0]);
        Random random = new Random(9821+fork);
        byte[][] data = new byte[20][4096];
        for (byte[] row:data) random.nextBytes(row);
        byte[] check = new byte[4096];
        long[] before = new long[4], after = new long[4];
        StringBuilder out = new StringBuilder();
        for (int i=-2;i<4;i++) for (int j=0;j<2;j++) {
            int arm=(fork+i+j+2)%2;
            var codec=arm==0?stock:packed;
            snapshot(before);
            long user=mx.getCurrentThreadUserTime();
            long cpu=mx.getCurrentThreadCpuTime();
            long wall=System.nanoTime();
            for (int b=0;b<80;b++) {
                if (arm==1) cache.set(adapter,null);
                for (int k=0;k<28;k++) {
                    data[0][k]++;
                    codec.encodeParity(data,0,4096);
                }
            }
            wall=System.nanoTime()-wall;
            cpu=mx.getCurrentThreadCpuTime()-cpu;
            user=mx.getCurrentThreadUserTime()-user;
            snapshot(after);
            if (!stock.isParityCorrect(data,0,4096,check) || after[0]<=before[0]) throw new AssertionError();
            out.append(Runtime.version().feature()).append(',').append(fork).append(',').append(args[1])
               .append(',').append(i).append(',').append(arm).append(',').append(wall)
               .append(',').append(cpu).append(',').append(user);
            for (int k=0;k<4;k++) out.append(',').append(after[k]-before[k]);
            out.append('\n');
        }
        System.out.print(out);
    }
}
