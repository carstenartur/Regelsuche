package qualification;

import com.backblaze.erasure.ReedSolomon;
import de.regelsuche.benchmarks.BenchmarkTiming;
import java.util.Random;
import java.util.concurrent.Executors;

/** Exercise the shared measurement contract with a real workload and an optional Linux counter. */
public final class Windows {
    private static native long systemNanos();
    private final ReedSolomon packed = new ReedSolomon(17, 3, new PackedCodingLoop());
    private final ReedSolomon stock = ReedSolomon.create(17, 3);
    private final byte[][] buffers = new byte[20][4096];

    private Windows(int seed) {
        Random random = new Random(seed);
        for (byte[] b : buffers) random.nextBytes(b);
        encode(2048);
        verify();
    }

    private void encode(int count) {
        for (int i=0; i<count; i++) {
            buffers[0][i%4096]++;
            packed.encodeParity(buffers, 0, 4096);
        }
    }

    private void verify() {
        if (!stock.isParityCorrect(buffers, 0, 4096)) throw new AssertionError("incorrect parity");
    }

    public static void main(String[] args) {
        System.loadLibrary("window");
        var first = new Windows(24);
        var second = new Windows(25);
        var single = BenchmarkTiming.measure(BenchmarkTiming.Scope.CURRENT_THREAD,
                () -> first.encode(16384), Windows::systemNanos);
        first.verify();
        if (single.linuxThreadSystemNanos() == null) throw new AssertionError("no rusage");
        System.out.println(single);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var parallel = BenchmarkTiming.measure(BenchmarkTiming.Scope.PROCESS, () -> {
                var a = java.util.concurrent.CompletableFuture.runAsync(() -> first.encode(8192), pool);
                var b = java.util.concurrent.CompletableFuture.runAsync(() -> second.encode(8192), pool);
                java.util.concurrent.CompletableFuture.allOf(a, b).join();
            });
            first.verify();
            second.verify();
            if (parallel.threadCpuNanos()!=null || parallel.threadUserNanos()!=null
                    || parallel.processCpuNanos()==null) throw new AssertionError("counter scope");
            System.out.println(parallel);
        }
    }
}
