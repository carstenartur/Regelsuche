package transfer;

import com.sun.management.ThreadMXBean;
import de.regelsuche.sdk.optimization.algebra.BilinearProgramSdk;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Random;
import java.util.function.BinaryOperator;
import org.bouncycastle.crypto.bls.Fp2Element;

/** Calibrate on one operand batch, then score the frozen choice on two independently generated batches. */
public final class AllocationTransfer {
    private static volatile BigInteger[] sink;
    private static final ThreadMXBean COUNTER = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static final int BATCH = 64;

    record Inputs(BigInteger[] x, BigInteger[] y) {}

    public static void main(String[] args) {
        if (COUNTER == null || !COUNTER.isThreadAllocatedMemorySupported() || !COUNTER.isThreadAllocatedMemoryEnabled())
            throw new IllegalStateException("This run needs an enabled current-thread allocation counter");
        System.out.println("bits\tchoice\tmeasuredPairs\tcalibrationDirect_selected_bytesPerBatch\theldoutSeed\tdirectBytes\tselectedBytes\tchosenBytes\toperands");
        for (int bits : GenerateSelection.CALIBRATION_WIDTHS) compare(bits);
    }

    private static void compare(int bits) {
        boolean field = bits == 381;
        var tensor = field ? GenerateSelection.complex() : GenerateSelection.convolution();
        var selection = GenerateSelection.search(bits, tensor).value().orElseThrow();
        var direct = Pairs.kernel(bits, true);
        var selected = Pairs.kernel(bits, false);
        var training = inputs(bits, 79919L, BATCH);
        checkOutputs(direct, selected, training, field);
        for (int i = 0; i < 8; i++) {
            bytes(direct, training, field);
            bytes(selected, training, field);
        }
        var baseline = selection.direct().orElseThrow();
        var pick = BilinearProgramSdk.chooseByMeasuredAllocation(selection,
            candidate -> bytes(candidate == baseline ? direct : selected, training, field)).orElseThrow();
        boolean keepDirect = pick.candidate() == baseline;
        String samples = String.join(",", pick.samples().stream().map(
            p -> p.directBytes() + "/" + p.selectedBytes()).toList());
        for (long seed : new long[]{91283L, 170141L}) {
            var test = inputs(bits, seed, 2 * BATCH);
            checkOutputs(direct, selected, test, field);
            // Reverse arm order for the second test set.
            long first = bytes(seed == 91283L ? direct : selected, test, field);
            long second = bytes(seed == 91283L ? selected : direct, test, field);
            long d = seed == 91283L ? first : second;
            long s = seed == 91283L ? second : first;
            System.out.printf("%d\t%s\t%d\t%s\t%d\t%d\t%d\t%d\t%d%n", bits,
                keepDirect ? "direct" : "selected", pick.samples().size(), samples, seed, d, s, keepDirect ? d : s, test.length);
        }
    }

    private static long bytes(BinaryOperator<BigInteger[]> kernel, Inputs[] cases, boolean field) {
        long start = COUNTER.getCurrentThreadAllocatedBytes();
        for (var pair : cases) sink = finish(kernel.apply(pair.x(), pair.y()), field);
        long end = COUNTER.getCurrentThreadAllocatedBytes();
        if (start < 0 || end < start) throw new IllegalStateException("allocation counter unavailable");
        return end - start;
    }

    private static BigInteger[] finish(BigInteger[] values, boolean field) {
        if (field) {
            values[0] = values[0].mod(Fp2Element.P);
            values[1] = values[1].mod(Fp2Element.P);
        }
        return values;
    }

    private static Inputs[] inputs(int bits, long seed, int count) {
        var random = new Random(seed);
        var cases = new Inputs[count];
        for (int i = 0; i < count; i++) {
            var x = new BigInteger[]{operand(random, bits), operand(random, bits)};
            var y = new BigInteger[]{operand(random, bits), operand(random, bits)};
            cases[i] = new Inputs(x, y);
        }
        return cases;
    }

    private static BigInteger operand(Random random, int bits) {
        if (bits == 381) {
            BigInteger value;
            do { value = new BigInteger(bits, random); } while (value.compareTo(Fp2Element.P) >= 0);
            return value;
        }
        var value = new BigInteger(bits, random).setBit(bits - 1);
        return random.nextBoolean() ? value : value.negate();
    }

    private static void checkOutputs(BinaryOperator<BigInteger[]> direct, BinaryOperator<BigInteger[]> selected,
                                     Inputs[] cases, boolean field) {
        for (var p : cases) {
            var a = direct.apply(p.x(), p.y());
            var b = selected.apply(p.x(), p.y());
            if (!Arrays.equals(a, b)) throw new AssertionError("unequal raw outputs");
            if (field) {
                var oracle = Fp2Element.of(p.x()[0], p.x()[1]).mul(Fp2Element.of(p.y()[0], p.y()[1]));
                if (!Arrays.equals(new BigInteger[]{oracle.c0(), oracle.c1()}, finish(a, true)))
                    throw new AssertionError("field output differs");
            } else {
                var oracle = new BigInteger[]{BigInteger.ZERO, BigInteger.ZERO, BigInteger.ZERO};
                for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++)
                    oracle[i+j] = oracle[i+j].add(p.x()[i].multiply(p.y()[j]));
                if (!Arrays.equals(oracle, a)) throw new AssertionError("convolution differs");
            }
        }
    }
}
