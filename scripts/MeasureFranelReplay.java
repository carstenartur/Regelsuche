import com.sun.management.ThreadMXBean;
import de.regelsuche.math.algorithms.sequence.BinomialPowerIdentities;
import de.regelsuche.math.algorithms.sequence.BinomialPowerReplay;
import java.lang.management.ManagementFactory;

/** Measures only public certificate replay after synthesis, using a single warmed-up platform thread. */
public class MeasureFranelReplay {
    private static volatile BinomialPowerReplay.Identity sink;

    public static void main(String[] arguments) {
        var meter = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        if (meter == null || !meter.isThreadAllocatedMemorySupported() || !meter.isThreadAllocatedMemoryEnabled())
            throw new IllegalStateException("current-thread allocation measurement required");
        System.out.println("power,round,replays,bytes,nanoseconds");
        for (int power : new int[]{3, 4}) {
            var example = BinomialPowerIdentities.synthesize(power, new BinomialPowerIdentities.Bounds(6, 5)).orElseThrow();
            var witness = example.proof().witness();
            for (int round = -2; round < 5; round++) {
                long allocated = meter.getCurrentThreadAllocatedBytes();
                long start = System.nanoTime();
                for (int i = 0; i < 32; i++)
                    sink = BinomialPowerReplay.verify(example.denominators(), example.numerators(), witness).orElseThrow();
                long elapsed = System.nanoTime() - start;
                long bytes = meter.getCurrentThreadAllocatedBytes() - allocated;
                if (round >= 0) System.out.printf("%d,%d,32,%d,%d%n", power, round, bytes, elapsed);
            }
        }
    }
}
