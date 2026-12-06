package transfer;

import com.sun.management.ThreadMXBean;
import de.regelsuche.sdk.optimization.algebra.BilinearProgramSdk;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.util.Random;
import org.bouncycastle.crypto.bls.Fp2Element;

/** Measures the complete Bouncy Castle square-root caller on independently generated field elements. */
public final class ConsumerBench {
    private static final ThreadMXBean COUNTER = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static volatile Object sink;
    private record Input(Fp2Element direct, TrialField generated) {}
    private record Cost(long nanos, long bytes) {}

    private static Input[] inputs(long seed, int length) {
        var r = new Random(seed);
        var inputs = new Input[length];
        for (int i = 0; i < length; i++) {
            var value = Fp2Element.of(new BigInteger(381, r), new BigInteger(381, r));
            if (i % 2 == 0) value = value.square();
            inputs[i] = new Input(value, TrialField.of(value.c0(), value.c1()));
        }
        return inputs;
    }

    private static void verify(Input[] inputs) {
        for (var input : inputs) {
            var a = input.direct().sqrtOrNull();
            var b = input.generated().sqrtOrNull();
            if (a == null ? b != null : b == null || !a.c0().equals(b.c0()) || !a.c1().equals(b.c1())
                    || !a.square().equals(input.direct())) throw new AssertionError("different field square roots");
        }
    }

    private static Cost run(Input[] inputs, boolean generated) {
        long bytes = COUNTER.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        if (generated) {
            for (var input : inputs) sink = input.generated().sqrtOrNull();
        } else {
            for (var input : inputs) sink = input.direct().sqrtOrNull();
        }
        return new Cost(System.nanoTime() - start, COUNTER.getCurrentThreadAllocatedBytes() - bytes);
    }

    private static long mulBytes(Input[] inputs, boolean generated) {
        long start = COUNTER.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < inputs.length; i++) {
            var a = inputs[i];
            var b = inputs[(i + 1) % inputs.length];
            sink = generated ? a.generated().mul(b.generated()) : a.direct().mul(b.direct());
        }
        return COUNTER.getCurrentThreadAllocatedBytes() - start;
    }

    public static void main(String[] args) {
        if (COUNTER == null || !COUNTER.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException("allocation counter required");
        var warmup = inputs(73217, 64);
        verify(warmup);
        for (int i = 0; i < 6; i++) {
            run(warmup, false);
            run(warmup, true);
        }
        long setupBytes = COUNTER.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        var training = inputs(79919, 64);
        var selection = GenerateSelection.search(381, GenerateSelection.complex()).value().orElseThrow();
        var direct = selection.direct().orElseThrow();
        var choice = BilinearProgramSdk.chooseByMeasuredAllocation(selection,
                candidate -> mulBytes(training, candidate != direct)).orElseThrow();
        boolean calibrated = choice.candidate() != direct;
        var setup = new Cost(System.nanoTime() - start, COUNTER.getCurrentThreadAllocatedBytes() - setupBytes);
        var heldOut = inputs(193643, 64);
        verify(heldOut);
        System.out.println("round\tarm\tgenerated\tcalls\tns\tbytes");
        System.out.printf("0\tsearch+calibrate\t%b\t%d\t%d\t%d%n", calibrated,
                choice.samples().size() * 2 * training.length, setup.nanos(), setup.bytes());
        String[] arms = {"direct", "static", "calibrated"};
        for (int round = 0; round < 6; round++) {
            for (int i = 0; i < arms.length; i++) {
                int arm = (round + (round < 3 ? i : 2 - i)) % arms.length;
                boolean generated = arm == 1 || (arm == 2 && calibrated);
                var cost = run(heldOut, generated);
                System.out.printf("%d\t%s\t%b\t%d\t%d\t%d%n", round + 1, arms[arm],
                        generated, heldOut.length, cost.nanos(), cost.bytes());
            }
        }
    }
}
