package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Linux x86-64. All validation and fresh-plan resets are outside codec timings. */
public final class Payback {
    private static final java.lang.management.CompilationMXBean JIT = ManagementFactory.getCompilationMXBean();
    private static final java.lang.management.ThreadMXBean CPU = ManagementFactory.getThreadMXBean();
    private static final StringBuilder LOG = new StringBuilder(80000);
    private static native long chain(long value);
    private static volatile long sink;
    private final ReedSolomon reference = ReedSolomon.create(17,3);
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon packed = new ReedSolomon(17,3,adapter);
    private final Field cache;
    private final Random rng;
    private final int fork;
    private final String prefix;
    private byte[][][] buffers;
    private byte[] check;
    private int size;

    Payback(int fork,String mode) throws Exception {
        this.fork = fork;
        prefix = Runtime.version().feature()+","+fork+","+mode+",";
        rng = new Random(50719+fork);
        cache = PackedCodingLoop.class.getDeclaredField("cached");
        cache.setAccessible(true);
        CPU.setThreadCpuTimeEnabled(true);
    }

    private static long probe() {
        long best = Long.MAX_VALUE;
        for (int i=0;i<3;i++) {
            long t = System.nanoTime();
            sink = chain(t);
            best = Math.min(best,System.nanoTime()-t);
        }
        return best;
    }

    private void init(int bytes) {
        size = bytes;
        check = new byte[size];
        buffers = new byte[size==4096 ? 128 : 1][20][size];
        for (var set:buffers) for (var row:set) rng.nextBytes(row);
    }

    private long time(int arm,int n,int mask) {
        var encoder = arm==0 ? reference : packed;
        long start = System.nanoTime();
        for (int i=0;i<n;i++) {
            var set = buffers[i & mask];
            set[0][i & (size-1)]++;
            encoder.encodeParity(set,0,size);
        }
        return System.nanoTime()-start;
    }

    private long pair(String phase,int trial,int n,int mask,int first) throws Exception {
        cache.set(adapter,null);
        long net = 0;
        for (int pos=0;pos<2;pos++) {
            int arm = first ^ pos;
            long pulse = probe();
            long jit = JIT.getTotalCompilationTime();
            long cpu = CPU.getCurrentThreadCpuTime();
            long elapsed = time(arm,n,mask);
            cpu = CPU.getCurrentThreadCpuTime()-cpu;
            jit = JIT.getTotalCompilationTime()-jit;
            long after = probe();
            if (arm==1 && cache.get(adapter)==null) throw new AssertionError();
            if (!reference.isParityCorrect(buffers[(n-1)&mask],0,size,check)) throw new AssertionError();
            LOG.append(prefix).append(size).append(',').append(phase).append(',').append(trial)
                .append(',').append(n).append(',').append(mask+1).append(',').append(arm)
                .append(',').append(pos).append(',').append(elapsed).append(',').append(cpu)
                .append(',').append(jit).append(',').append(pulse).append(',').append(after).append('\n');
            net += arm==0 ? elapsed : -elapsed;
        }
        return net;
    }

    private static double median(double[] a) {
        Arrays.sort(a);
        return (a[(a.length-1)/2]+a[a.length/2])/2;
    }

    private void study(int bytes) throws Exception {
        init(bytes);
        int step = 16384/size;
        for (int i=0;i<4;i++) pair("start",i,7*step,0,(fork+i)%2);
        // Establish a warm service before charging any additional calibration.
        for(int i=0;i<180;i++) {
            cache.set(adapter,null);
            time(1,1,0);
        }
        for (int i=0;i<16;i++) time(i%2,128*step,0);
        long begin = System.nanoTime();
        int[] grid = {1,4*step,8*step,16*step};
        double[][] samples = new double[4][7];
        var order = new ArrayList<>(List.of(0,1,2,3));
        for (int r=0;r<7;r++) {
            Collections.shuffle(order,rng);
            for (int i:order) samples[i][r] = pair("fit",r,grid[i],0,(fork+r+i)%2);
        }
        double[] d = Arrays.stream(samples).mapToDouble(Payback::median).toArray();
        double[] slopes = new double[6];
        int k = 0;
        for (int i=0;i<4;i++) for (int j=0;j<i;j++)
            slopes[k++] = (d[i]-d[j])/(grid[i]-grid[j]);
        double rate = median(slopes);
        for (int i=0;i<4;i++) d[i] = rate*grid[i]-d[i];
        double cost = median(d);
        int cutoff = rate>0 ? Math.max(1,(int)Math.floor(cost/rate)+1) : Integer.MAX_VALUE;
        long wall = System.nanoTime()-begin;
        System.err.println(prefix+size+","+wall+","+cutoff+","+cost+","+rate);
        var lengths = new ArrayList<Integer>();
        for(int i:new int[]{2,4,5,6,7,8,9,10,12,14,16,20,24,32}) lengths.add(i*step);
        for(int r=0;r<6;r++) {
            Collections.shuffle(lengths,rng);
            for (int n:lengths) {
                int first=(fork+r+n/step)%2;
                int rotation=(fork+r/2+n/step)%2;
                if (size==4096) pair("test",r,n,rotation*127,first);
                pair("test",r,n,size==4096 ? (1-rotation)*127 : 0,first);
            }
        }
        if (size==4096) {
            for (int i=0;i<128;i++) if (!reference.isParityCorrect(buffers[i],0,size,check))
                throw new AssertionError("rotating buffers");
        }
    }

    public static void main(String[] args) throws Exception {
        System.loadLibrary("chain");
        var p = new Payback(Integer.parseInt(args[0]),args[1]);
        var sizes = new ArrayList<>(List.of(4096,1024,16384));
        if (!args[1].equals("normal") || args[2].equals("focus")) sizes.subList(1,3).clear();
        for (int size:sizes) p.study(size);
        System.out.print(LOG);
    }
}
