package qualification;

import com.backblaze.erasure.Galois;
import com.backblaze.erasure.ReedSolomon;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk;
import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Modifier;
import java.util.*;

/** One fork, fixed geometry. Reflection is limited to untimed benchmark fixtures. */
public final class Crossover {
    private static Instrumentation agent;
    private static final int DATA = 17, PARITY = 3;
    private static final com.sun.management.ThreadMXBean MEMORY =
        (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private final ReedSolomon stock = ReedSolomon.create(DATA, PARITY);
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon packed = new ReedSolomon(DATA, PARITY, adapter);
    private final Random random;
    private byte[][] shards;
    private byte[] check;
    private int size;
    private final int fork;

    public static void premain(String args, Instrumentation inst) { agent = inst; }

    private Crossover(int fork) {
        this.fork = fork;
        random = new Random(4711 + fork);
    }

    private static long footprint(Object node, Set<Object> seen) throws Exception {
        if (node == null || !seen.add(node)) return 0;
        long bytes = agent.getObjectSize(node);
        if (node instanceof Object[] rows) {
            for (Object row : rows) bytes += footprint(row, seen);
        } else if (!node.getClass().isArray()) {
            for (var field : node.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) continue;
                field.setAccessible(true);
                bytes += footprint(field.get(node), seen);
            }
        }
        return bytes;
    }

    private void emit(String test, int n, int trial, long ns, long bytes) {
        System.out.printf(Locale.ROOT,"%d,%d,%d,%s,%d,%d,%d,%d%n",
            Runtime.version().feature(),fork,size,test,n,trial,ns,bytes);
    }

    private static long allocated() { return MEMORY.getCurrentThreadAllocatedBytes(); }

    private long prepare() throws Exception {
        var field = ReedSolomon.class.getDeclaredField("parityRows");
        field.setAccessible(true);
        var matrix = (byte[][]) field.get(stock);
        byte[][] table = Galois.MULTIPLICATION_TABLE;
        long[] times = new long[31];
        for (int i = -600; i < times.length; i++) {
            long bytes = allocated();
            long start = System.nanoTime();
            var plan = TableXorReductionSdk.preparePackedParity(table,matrix,DATA,PARITY).orElseThrow();
            long elapsed = System.nanoTime() - start;
            bytes = allocated() - bytes;
            if (!plan.matchesSource(table,matrix,DATA,PARITY)) throw new AssertionError();
            if (i == -600) emit("first",1,0,elapsed,bytes);
            if (i >= 0) {
                times[i] = elapsed;
                emit("build",1,i,elapsed,bytes);
                if (i == 0) emit("graph",1,0,0,footprint(plan,
                    Collections.newSetFromMap(new IdentityHashMap<>())));
            }
        }
        Arrays.sort(times);
        return times[15];
    }

    private long sample(ReedSolomon[] codecs, int n, String label, int trial) {
        long bytes = allocated();
        long start = System.nanoTime();
        for (int i = 0; i < n; i++) {
            shards[0][i & (size - 1)]++;
            codecs[i & (codecs.length - 1)].encodeParity(shards,0,size);
        }
        long elapsed = System.nanoTime() - start;
        bytes = allocated() - bytes;
        if (trial >= 0) {
            if (!stock.isParityCorrect(shards,0,size,check)) throw new AssertionError("parity mismatch");
            emit(label,n,trial,elapsed,bytes);
        }
        return elapsed;
    }

    private double[] compare(ReedSolomon[] a, ReedSolomon[] b, int n, String label,
                             int trials, boolean reset) throws Exception {
        var cache = PackedCodingLoop.class.getDeclaredField("cached");
        cache.setAccessible(true);
        double[][] times = new double[2][trials];
        for (int i = 0; i < trials; i++) {
            if (reset) cache.set(adapter,null);
            for (int j = 0; j < 2; j++) {
                int k = (i + fork + j) % 2;
                times[k][i] = sample(k == 0 ? a : b,n,label + k,i) / (double)n;
            }
            if (cache.get(adapter) == null) throw new AssertionError("missing plan");
        }
        Arrays.sort(times[0]);
        Arrays.sort(times[1]);
        return new double[]{times[0][trials/2],times[1][trials/2]};
    }

    private void measure(long build) throws Exception {
        var a = new ReedSolomon[]{stock};
        var b = new ReedSolomon[]{packed};
        int count = Math.max(1,1_048_576 / size);
        sample(a,count,"",-1);
        sample(b,count,"",-1);
        var t = compare(a,b,count,"warm",5,false);
        double saving = t[0] - t[1];
        int cross = saving > 0 ? (int)Math.min(4096,1 + Math.floor(build/saving)) : 1;
        var grid = new TreeSet<>(List.of(1, Math.max(1,cross/2), cross, 2*cross));
        if (size == 256) grid.addAll(List.of(256,1024,4096));
        if (size == 1024) grid.addAll(List.of(32,64,128,256,512));
        if (size == 4096) grid.addAll(List.of(2,4,8,12,16,20,24,32,48,64,128));
        if (size == 16384) grid.addAll(List.of(2,3,4,6,8,12,16));
        if (size == 65536) grid.addAll(List.of(2,3,4));
        if (size >= 4194304 && cross == 1) grid.remove(2);
        for (int n : grid) compare(a,b,n,"batch",size >= 4194304 ? 3 : 7,true);
        if (size == 4096) {
            for (int plans : new int[]{1,16,256}) {
                var many = new ReedSolomon[plans];
                for (int i = 0; i < plans; i++)
                    many[i] = new ReedSolomon(DATA,PARITY,new PackedCodingLoop());
                sample(many,256,"",-1);
                compare(b,many,512,"pool" + plans + "_",7,false);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        var test = new Crossover(Integer.parseInt(args[0]));
        long build = test.prepare();
        test.size = 4096;
        test.shards = new byte[20][4096];
        for (int i = 0; i < 10; i++) {
            test.sample(new ReedSolomon[]{test.stock,test.packed},1024,"",-1);
        }
        var sizes = new ArrayList<Integer>();
        for (int s = 256; s <= 16777216; s *= 4) sizes.add(s);
        Collections.shuffle(sizes,test.random);
        for (int s : sizes) {
            test.size = s;
            test.shards = new byte[20][s];
            test.check = new byte[s];
            for (byte[] row : test.shards) test.random.nextBytes(row);
            test.measure(build);
        }
    }
}
