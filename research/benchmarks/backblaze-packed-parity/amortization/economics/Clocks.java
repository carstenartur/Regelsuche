package qualification;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.Random;
import java.util.function.LongSupplier;
import com.backblaze.erasure.ReedSolomon;

public final class Clocks {
    private static native long clock(boolean thread);
    private static final StringBuilder rows = new StringBuilder();
    private static String key;

    private static void scan(String name,LongSupplier source) {
        long[] gaps = new long[100000];
        long last = source.getAsLong(), t0 = System.nanoTime(), longest=0;
        int same=0, back=0;
        for(int i=0;i<gaps.length;i++) {
            long curr = source.getAsLong(), now = System.nanoTime();
            if(curr<0 && !name.equals("nano")) throw new AssertionError();
            gaps[i] = curr-last;
            if (curr<last) back++;
            if (curr==last) {
                same++;
                longest = Math.max(longest,now-t0);
            } else t0=now;
            last=curr;
        }
        Arrays.sort(gaps);
        rows.append(key).append(name).append(',').append(same).append(',').append(back)
            .append(',').append(longest).append(',').append(gaps[50000]).append(',')
            .append(gaps[99000]).append(',').append(gaps[99999]).append('\n');
    }

    public static void main(String[] args) throws Exception {
        System.loadLibrary("clocks");
        key=Runtime.version().feature()+","+args[0]+",";
        var bean=ManagementFactory.getThreadMXBean();
        bean.setThreadCpuTimeEnabled(true);
        scan("nano",System::nanoTime);
        scan("raw",()->clock(false));
        scan("millis",()->System.currentTimeMillis()*1000000);
        scan("cpu",bean::getCurrentThreadCpuTime);
        scan("user",bean::getCurrentThreadUserTime);
        scan("linuxCPU",()->clock(true));
        var adapter=new PackedCodingLoop();
        var cache=PackedCodingLoop.class.getDeclaredField("cached");
        cache.setAccessible(true);
        var stock=ReedSolomon.create(17,3);
        var plan=new ReedSolomon(17,3,adapter);
        byte[][] data=new byte[20][4096];
        byte[] check=new byte[4096];
        Random rng=new Random(Integer.parseInt(args[0])+900);
        for (byte[] row:data) rng.nextBytes(row);
        for(int r=-32;r<100;r++) for(int j=0;j<2;j++) {
            int a=(r+32+j)%2;
            var codec=a==0?stock:plan;
            cache.set(adapter,null);
            long raw0=clock(false);
            long t0=System.nanoTime();
            long raw1=clock(false);
            for (int i=0;i<28;i++) {
                data[0][i]++;
                codec.encodeParity(data,0,4096);
            }
            long raw2=clock(false);
            long t1=System.nanoTime();
            long raw3=clock(false);
            if (!stock.isParityCorrect(data,0,4096,check)) throw new AssertionError();
            if (r>=0) System.out.println(key+r+","+a+","+(t1-t0)+","+(raw2-raw1)+","+(raw3-raw0));
        }
        System.err.print(rows);
    }
}
