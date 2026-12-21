package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Field;
import java.util.Random;

/** Compare short calls and long windows against Linux per-thread system time. */
public final class ThreadTimes {
    private static native long systemNanos();
    private static final ThreadMXBean BEAN = ManagementFactory.getThreadMXBean();
    private final ReedSolomon stock = ReedSolomon.create(17,3);
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon packed = new ReedSolomon(17,3,adapter);
    private final byte[][] buffers = new byte[20][4096];
    private final byte[] check = new byte[4096];
    private final Field cache;
    private final StringBuilder rows = new StringBuilder();
    private final int fork;

    private ThreadTimes(int fork) throws Exception {
        this.fork = fork;
        cache = PackedCodingLoop.class.getDeclaredField("cached");
        cache.setAccessible(true);
        var random = new Random(9821+fork);
        for (byte[] row:buffers) random.nextBytes(row);
    }

    private void sample(int trial,int n,int count,int arm) throws Exception {
        var codec = arm==0 ? stock : packed;
        long kernel = systemNanos();
        long user = BEAN.getCurrentThreadUserTime();
        long cpu = BEAN.getCurrentThreadCpuTime();
        long wall = System.nanoTime();
        for (int batch=0;batch<count;batch++) {
            if (arm==1) cache.set(adapter,null);
            for (int i=0;i<n;i++) {
                buffers[0][i]++;
                codec.encodeParity(buffers,0,4096);
            }
        }
        wall = System.nanoTime()-wall;
        cpu = BEAN.getCurrentThreadCpuTime()-cpu;
        user = BEAN.getCurrentThreadUserTime()-user;
        kernel = systemNanos()-kernel;
        if (!stock.isParityCorrect(buffers,0,4096,check)) throw new AssertionError();
        if (trial>=0) rows.append(Runtime.version().feature()).append(',').append(fork)
                .append(',').append(trial).append(',').append(n).append(',').append(count)
                .append(',').append(arm).append(',').append(wall).append(',').append(cpu)
                .append(',').append(user).append(',').append(cpu-user).append(',').append(kernel).append('\n');
    }

    public static void main(String[] args) throws Exception {
        System.loadLibrary("usage");
        if (!BEAN.isCurrentThreadCpuTimeSupported()) throw new UnsupportedOperationException();
        BEAN.setThreadCpuTimeEnabled(true);
        if (BEAN.getCurrentThreadUserTime()<0 || systemNanos()<0) throw new IllegalStateException();
        int fork = Integer.parseInt(args[0]);
        var study = new ThreadTimes(fork);
        for (int i=0;i<240;i++) study.sample(-1,28,1,i%2);
        for (int i=0;i<30;i++) for (int n:new int[]{24,28,32,64}) {
            int first = (fork+i)%2;
            study.sample(i,n,1,first);
            study.sample(i,n,1,1-first);
        }
        for (int j=0;j<2;j++) study.sample(0,28,256,(fork+j)%2);
        System.out.print(study.rows);
    }
}
