package qualification;

import com.backblaze.erasure.ReedSolomon;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.*;

public final class Factors {
    static { System.loadLibrary("factors"); }
    private static native long chain(long x);
    private static native boolean touch(int[] row, boolean evict);
    private static volatile long sink;
    private static final java.lang.management.ThreadMXBean CPU = ManagementFactory.getThreadMXBean();
    private static final java.lang.management.CompilationMXBean JIT = ManagementFactory.getCompilationMXBean();
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon[] codecs = { ReedSolomon.create(17,3), new ReedSolomon(17,3,adapter) };
    private final byte[][] data = new byte[20][4096];
    private final byte[] check = new byte[4096];
    private final Field cache, plan, products;
    private final int[][] dummy;
    private final Random rng;
    private final String prefix;
    final StringBuilder log = new StringBuilder();

    static Field field(Object obj, String name) throws Exception {
        Field f = obj.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    Factors(int fork, String mode) throws Exception {
        prefix = fork+","+mode+",";
        rng = new Random(93217+fork);
        for (byte[] row:data) rng.nextBytes(row);
        codecs[1].encodeParity(data,0,4096);
        cache = field(adapter,"cached");
        Object c = cache.get(adapter);
        plan = field(c,"plan");
        products = field(plan.get(c),"products");
        dummy = Arrays.stream(table()).map(int[]::clone).toArray(int[][]::new);
        if (!CPU.isThreadCpuTimeEnabled()) throw new IllegalStateException();
    }

    int[][] table() throws Exception {
        return (int[][])products.get(plan.get(cache.get(adapter)));
    }

    static void visit(int[][] a, boolean flush) {
        for (int[] row:a) if (!touch(row,flush)) throw new IllegalStateException("JNI copy");
    }

    static long pulse() {
        long best = Long.MAX_VALUE;
        for (int i=0;i<3;i++) {
            long t = System.nanoTime();
            sink = chain(t);
            best = Math.min(best,System.nanoTime()-t);
        }
        return best;
    }

    long time(int arm, int from, int to) {
        ReedSolomon codec = codecs[arm];
        long t = System.nanoTime();
        for (int i=from;i<to;i++) {
            data[0][i]++;
            codec.encodeParity(data,0,4096);
        }
        return System.nanoTime()-t;
    }

    void pair(String condition, int trial, int n, int first) throws Exception {
        cache.set(adapter,null);
        for (int pos=0;pos<2;pos++) {
            int arm = first^pos;
            long pre = pulse();
            long jit = JIT.getTotalCompilationTime();
            long cpu = CPU.getCurrentThreadCpuTime();
            long ns;
            if (condition.equals("flush") || condition.equals("sham")) {
                ns = time(arm,0,1);
                if (arm==1) {
                    int[][] a = table();
                    visit(dummy,false);
                    visit(a,false);
                    visit(condition.equals("flush") ? a : dummy,true);
                }
                ns += time(arm,1,n);
            } else ns = time(arm,0,n);
            cpu = CPU.getCurrentThreadCpuTime()-cpu;
            jit = JIT.getTotalCompilationTime()-jit;
            long post = pulse();
            if (arm==1 && cache.get(adapter)==null) throw new AssertionError();
            if (!codecs[0].isParityCorrect(data,0,4096,check)) throw new AssertionError();
            for (int i=0;i<n;i++) data[0][i]--;
            log.append(prefix).append(condition).append(',').append(trial).append(',').append(n)
                .append(',').append(pos).append(',').append(arm).append(',').append(ns)
                .append(',').append(cpu).append(',').append(jit).append(',').append(pre)
                .append(',').append(post).append('\n');
        }
    }

    void run(String mode, String load) throws Exception {
        for (int i=0;i<240;i++) time(1,0,1);
        for (int i=0;i<80;i++) pair(i%2==0?"sham":"flush",-1,24,i%2);
        log.setLength(0);
        List<String> conditions = new ArrayList<>(List.of("base"));
        if (mode.equals("tiered")) conditions.addAll(List.of("sham","flush","load"));
        List<Integer> grid = Arrays.asList(4,8,16,24,28,32,40,48,64,96);
        for (int trial=0;trial<6;trial++) {
            Collections.shuffle(conditions,rng);
            for (String condition:conditions) {
                Process p = condition.equals("load") ? new ProcessBuilder(load).start() : null;
                try {
                    Thread.sleep(25);
                    Collections.shuffle(grid,rng);
                    for (int n:grid) pair(condition,trial,n,trial%2);
                    if (p!=null && !p.isAlive()) throw new AssertionError();
                } finally {
                    if (p!=null) { p.destroyForcibly(); p.waitFor(); }
                }
            }
        }
        System.out.print(log);
    }

    void repeat(String mode, String load) throws Exception {
        for (int i=0;i<80;i++) pair(i%2==0?"sham":"flush",-1,24,i%2);
        log.setLength(0);
        List<Integer> grid = Arrays.asList(8,16,24,28,32,40,48,80);
        for (int trial=0;trial<8;trial++) {
            Collections.shuffle(grid,rng);
            for (int n:grid) pair("base",trial,n,trial%2);
        }
        if (mode.equals("tiered")) {
            repeatCachePairs(grid);
            repeatLoadPairs(grid, load);
        }
        System.out.print(log);
    }

    private void repeatCachePairs(List<Integer> grid) throws Exception {
        for (int trial=0;trial<8;trial++) {
            Collections.shuffle(grid,rng);
            for (int n:grid) {
                boolean flush = rng.nextBoolean();
                pair(flush?"flush":"sham",trial,n,trial%2);
                pair(flush?"sham":"flush",trial,n,trial%2);
            }
        }
    }

    private void repeatLoadPairs(List<Integer> grid, String load) throws Exception {
        for (int trial=0;trial<8;trial++) {
            Collections.shuffle(grid,rng);
            for (int i=0;i<2;i++) {
                boolean busy = (trial+i)%2==0;
                Process p = busy ? new ProcessBuilder(load).start() : null;
                try {
                    Thread.sleep(25);
                    for (int n:grid) pair(busy?"load":"idle",trial,n,trial%2);
                    if (p!=null && !p.isAlive()) throw new AssertionError();
                } finally {
                    if (p!=null) { p.destroyForcibly(); p.waitFor(); }
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length==4) new Factors(Integer.parseInt(args[0])+100,args[1]).repeat(args[1],args[2]);
        else new Factors(Integer.parseInt(args[0]),args[1]).run(args[1],args[2]);
    }
}
