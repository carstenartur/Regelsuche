package qualification;

import com.backblaze.erasure.Galois;
import com.backblaze.erasure.ReedSolomon;
import de.regelsuche.sdk.optimization.iteration.TableXorReductionSdk;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Prospective, paired calibration and validation on the same hot encoder. */
public final class Prediction {
    private static final java.lang.management.ThreadMXBean CPU = ManagementFactory.getThreadMXBean();
    private static final List<java.lang.management.GarbageCollectorMXBean> GC =
            ManagementFactory.getGarbageCollectorMXBeans();
    private final ReedSolomon stock = ReedSolomon.create(17, 3);
    private final PackedCodingLoop adapter = new PackedCodingLoop();
    private final ReedSolomon packed = new ReedSolomon(17, 3, adapter);
    private final Field cache;
    private final byte[][] matrix;
    private final int fork;
    private final Random random;
    private byte[][] data;
    private byte[] check;
    private int size;

    private Prediction(int fork) throws Exception {
        this.fork = fork;
        random = new Random(Long.getLong("study.seed", 93177L) + fork);
        cache = PackedCodingLoop.class.getDeclaredField("cached");
        cache.setAccessible(true);
        var field = ReedSolomon.class.getDeclaredField("parityRows");
        field.setAccessible(true);
        matrix = (byte[][]) field.get(packed);
        if (!CPU.isCurrentThreadCpuTimeSupported()) throw new IllegalStateException();
        CPU.setThreadCpuTimeEnabled(true);
    }

    private static long gcCount() {
        long value = 0;
        for (var collector : GC) value += collector.getCollectionCount();
        return value;
    }

    private void run(String phase, int trial, int n, int arm, int position) throws Exception {
        if (arm == 2) cache.set(adapter, null);
        long gc = gcCount();
        long cpu = CPU.getCurrentThreadCpuTime();
        long start = System.nanoTime();
        if (arm == 3) {
            var plan = TableXorReductionSdk.preparePackedParity(
                    Galois.MULTIPLICATION_TABLE, matrix, 17, 3).orElseThrow();
            long elapsed = System.nanoTime() - start;
            if (!plan.matchesSource(Galois.MULTIPLICATION_TABLE, matrix, 17, 3)) throw new AssertionError();
            if (trial >= 0) emit(phase, trial, n, arm, position, elapsed, -1, gcCount()-gc);
            return;
        }
        var codec = arm == 0 ? stock : packed;
        for (int i = 0; i < n; i++) {
            data[0][i & (size-1)]++;
            codec.encodeParity(data, 0, size);
        }
        long elapsed = System.nanoTime() - start;
        cpu = CPU.getCurrentThreadCpuTime() - cpu;
        gc = gcCount() - gc;
        if (trial >= 0) {
            if (!stock.isParityCorrect(data, 0, size, check)) throw new AssertionError("parity");
            if (arm != 0 && cache.get(adapter) == null) throw new AssertionError("missing plan");
            emit(phase, trial, n, arm, position, elapsed, cpu, gc);
        }
    }

    private void emit(String phase, int trial, int n, int arm, int position, long ns, long cpu, long gc) {
        System.out.println(Runtime.version().feature()+","+fork+","+size+","+phase+","+trial+","
                +n+","+arm+","+position+","+ns+","+cpu+","+gc);
    }

    private void buffers(int bytes) {
        size = bytes;
        data = new byte[20][size];
        for (byte[] row : data) random.nextBytes(row);
        check = new byte[size];
    }

    private void pairs(String phase, List<Integer> grid, int rounds, int other) throws Exception {
        var order = new ArrayList<>(grid);
        for (int trial = 0; trial < rounds; trial++) {
            Collections.shuffle(order, random);
            for (int n : order) {
                int first = (fork + trial + grid.indexOf(n)) % 2;
                run(phase, trial, n, first * other, 0);
                run(phase, trial, n, (1-first) * other, 1);
            }
        }
    }

    private void study() throws Exception {
        for (int i = -600; i < 31; i++) run("early", i, 1, 3, 0);
        buffers(4096);
        for (int i = 0; i < 20; i++) run("init", -1, 512, i%2, 0);
        var sizes = new ArrayList<>(List.of(1024, 4096, 16384));
        Collections.shuffle(sizes, random);
        for (int bytes : sizes) {
            buffers(bytes);
            int window = 1048576 / size;
            for (int arm = 0; arm < 2; arm++) run("init", -1, window, arm, 0);
            pairs("warm", List.of(window), 5, 1);
            for (int i = 0; i < 15; i++) run("local", i, 1, 3, 0);
            int step = 16384 / size;
            pairs("fit", List.of(1, 4*step, 8*step, 16*step), 7, 2);
            var grid = new ArrayList<Integer>();
            for (int k = 2; k <= 20; k++) grid.add(k*step);
            grid.add(24*step);
            grid.add(32*step);
            pairs("test", grid, 7, 2);
        }
    }

    public static void main(String[] args) throws Exception {
        new Prediction(Integer.parseInt(args[0])).study();
    }
}
