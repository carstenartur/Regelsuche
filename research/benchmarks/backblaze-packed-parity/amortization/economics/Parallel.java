package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.lang.management.ManagementFactory;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;

public final class Parallel {
    private static final java.lang.management.ThreadMXBean T = ManagementFactory.getThreadMXBean();
    private static final com.sun.management.OperatingSystemMXBean OS =
            (com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean();

    private static long[] work(CountDownLatch ready,CountDownLatch start) throws Exception {
        var codec = ReedSolomon.create(17,3);
        byte[][] data = new byte[20][4096];
        Random rng = new Random(992);
        for (byte[] row:data) rng.nextBytes(row);
        for (int i=0;i<1200;i++) codec.encodeParity(data,0,4096);
        ready.countDown();
        start.await();
        long neg=0,zeros=0,cpu=0,user=0;
        for(int i=0;i<150;i++) {
            long u = T.getCurrentThreadUserTime();
            long c = T.getCurrentThreadCpuTime();
            for (int j=0;j<28;j++) {
                data[0][j]++;
                codec.encodeParity(data,0,4096);
            }
            c = T.getCurrentThreadCpuTime()-c;
            u = T.getCurrentThreadUserTime()-u;
            neg += u>c ? 1 : 0;
            zeros += u==0 ? 1 : 0;
            user += u;
            cpu += c;
        }
        if(!codec.isParityCorrect(data,0,4096)) throw new AssertionError();
        return new long[]{neg,zeros,cpu,user};
    }

    public static void main(String[] args) throws Exception {
        T.setThreadCpuTimeEnabled(true);
        int workers=Integer.parseInt(args[0]);
        var ready=new CountDownLatch(workers);
        var start=new CountDownLatch(1);
        var jobs=new java.util.ArrayList<FutureTask<long[]>>();
        for(int i=0;i<workers;i++) {
            var task=new FutureTask<long[]>(()->work(ready,start));
            jobs.add(task);
            new Thread(task).start();
        }
        ready.await();
        long process=OS.getProcessCpuTime();
        long wall=System.nanoTime();
        start.countDown();
        long[] totals=new long[4];
        for (var job:jobs) {
            var row=job.get();
            for(int i=0;i<4;i++) totals[i]+=row[i];
        }
        wall=System.nanoTime()-wall;
        process=OS.getProcessCpuTime()-process;
        System.out.println(Runtime.version().feature()+","+args[1]+","+workers+","+wall+","+process+
                ","+totals[0]+","+totals[1]+","+totals[2]+","+totals[3]);
    }
}
