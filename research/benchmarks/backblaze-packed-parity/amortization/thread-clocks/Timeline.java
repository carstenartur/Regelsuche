import java.lang.management.ManagementFactory;
import java.util.Random;

/** Fixed wall-time sampling grid. Store the readings before formatting. */
public final class Timeline {
    private static volatile long sink;
    public static void main(String[] args) {
        var clock = ManagementFactory.getThreadMXBean();
        if (!clock.isCurrentThreadCpuTimeSupported()) throw new UnsupportedOperationException();
        clock.setThreadCpuTimeEnabled(true);
        long state = new Random(175).nextLong();
        for (int pass=0; pass<4; pass++) {
            long[][] rows = new long[801][3];
            long user = clock.getCurrentThreadUserTime();
            long cpu = clock.getCurrentThreadCpuTime();
            long start = System.nanoTime();
            for (int i=0; i<rows.length; i++) {
                long t;
                do {
                    for (int k=0;k<256;k++) state = state*123456791L+11;
                    t = System.nanoTime()-start;
                } while (t < i*100000L);
                rows[i][0] = t;
                rows[i][1] = clock.getCurrentThreadCpuTime()-cpu;
                rows[i][2] = clock.getCurrentThreadUserTime()-user;
            }
            sink = state;
            if (pass>0) for (long[] row:rows) {
                System.out.println(Runtime.version().feature()+","+pass+","+row[0]+","+row[1]+","+row[2]);
            }
        }
    }
}
