package transfer;

import com.sun.management.ThreadMXBean;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.sdk.optimization.OptimizationBudget;
import de.regelsuche.sdk.optimization.CancellationToken;
import de.regelsuche.math.algorithms.power.CompiledPower;
import de.regelsuche.sdk.optimization.power.FixedPowerOptimizer;
import de.regelsuche.sdk.optimization.power.FixedPowerPlan;
import de.regelsuche.sdk.optimization.power.FixedPowerProfile;
import de.regelsuche.sdk.optimization.power.FixedPowerVerifier;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import org.bouncycastle.crypto.bls.Fp2Element;

/** Complete, single-threaded consumer for powers with public fixed exponents. */
public final class PowerTrial {
    private static final BigInteger FIRST = Fp2Element.P.subtract(BigInteger.valueOf(3)).shiftRight(2);
    private static final BigInteger SECOND = Fp2Element.P.subtract(BigInteger.ONE).shiftRight(1);
    private static final OptimizationBudget BUDGET = new OptimizationBudget(200_000, 2_000, 1, 5_000);
    // The existing search bound counts steps. Compilation counts all six bounded index arrays.
    private static final OptimizationBudget COMPILE_BUDGET = new OptimizationBudget(BUDGET.maximumWork(),
            6 * BUDGET.maximumStates() + 6, BUDGET.maximumCandidates(), BUDGET.timeoutMillis());
    private static final IterationLimits LIMITS = new IterationLimits(BUDGET.maximumWork(), BUDGET.maximumStates(), BUDGET.timeoutMillis());
    private static final int[] WIDTHS = {0, 1, 3, 4, 5, 6};
    private static final ThreadMXBean COUNTER = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private static Pair active;
    private static volatile Object sink;
    private record Pair(Schedule first, Schedule second) {}
    private record Input(Fp2Element direct, PowerField planned) {}
    private record Cost(long nanos, long bytes) {}

    private record Schedule(CompiledPower compiled) {
        static Schedule compile(BigInteger exponent, int width) {
            var plan = new FixedPowerOptimizer().searchWindowed(exponent, width, BUDGET, CancellationToken.NONE)
                    .plan().orElseThrow();
            var compilation = new FixedPowerVerifier().compile(exponent, plan, true, COMPILE_BUDGET, CancellationToken.NONE);
            return new Schedule(compilation.schedule().orElseThrow());
        }

        PowerField run(PowerField base) {
            return compiled.execute(PowerField.ONE, base, PowerField::mul, PowerField::square,
                    LIMITS, () -> false).value().orElseThrow();
        }
    }

    static PowerField raise(PowerField base, BigInteger exponent) {
        if (FIRST.equals(exponent)) return active.first.run(base);
        if (SECOND.equals(exponent)) return active.second.run(base);
        throw new AssertionError("unexpected consumer exponent");
    }

    private static Pair compile(int width) {
        return width == 0 ? null : new Pair(Schedule.compile(FIRST, width), Schedule.compile(SECOND, width));
    }

    private static Input[] inputs(long seed, int size) {
        var random = new Random(seed);
        var result = new Input[size];
        for (int i = 0; i < size; i++) {
            var value = Fp2Element.of(new BigInteger(381, random), new BigInteger(381, random));
            if (i % 2 == 0) value = value.square();
            result[i] = new Input(value, PowerField.of(value.c0(), value.c1()));
        }
        return result;
    }

    private static void verify(Input[] inputs) {
        for (var input : inputs) {
            var expected = input.direct.sqrtOrNull();
            var actual = input.planned.sqrtOrNull();
            if (expected == null ? actual != null : actual == null || !expected.c0().equals(actual.c0())
                    || !expected.c1().equals(actual.c1()) || !actual.square().equals(input.planned))
                throw new AssertionError("square-root mismatch");
        }
    }

    private static Cost measure(Input[] inputs, Pair pair) {
        active = pair;
        long before = COUNTER.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        if (pair == null) {
            for (var input : inputs) sink = input.direct.sqrtOrNull();
        } else {
            for (var input : inputs) sink = input.planned.sqrtOrNull();
        }
        return new Cost(System.nanoTime() - start, COUNTER.getCurrentThreadAllocatedBytes() - before);
    }

    private static String identity(String backend) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        for (var part : new String[]{backend, Runtime.version().toString(), System.getProperty("java.vm.vendor"),
                System.getProperty("os.arch"), ManagementFactory.getRuntimeMXBean().getInputArguments().toString(),
                Arrays.toString(WIDTHS)}) {
            digest.update(part.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
        }
        for (Class<?> type : new Class<?>[]{PowerTrial.class, Schedule.class, PowerField.class, CompiledPower.class,
                FixedPowerOptimizer.class, FixedPowerPlan.class, FixedPowerProfile.class, FixedPowerVerifier.class,
                de.regelsuche.math.algorithms.power.FixedPowerOptimizer.class,
                de.regelsuche.math.algorithms.power.FixedPowerVerifier.class,
                de.regelsuche.math.algorithms.power.FixedPowerPlan.class,
                Class.forName("de.regelsuche.math.algorithms.power.PowerWork")}) {
            try (var stream = type.getResourceAsStream("/" + type.getName().replace('.', '/') + ".class")) {
                digest.update(stream.readAllBytes());
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static int train(Input[] training, Pair[] candidates) {
        long[][] bytes = new long[WIDTHS.length][3];
        for (int i = 0; i < WIDTHS.length; i++) {
            int width = WIDTHS[i];
            candidates[i] = compile(width);
            measure(training, candidates[i]);
        }
        for (int round = 0; round < 3; round++) {
            for (int j = 0; j < WIDTHS.length; j++) {
                int i = (j + round * 2) % WIDTHS.length;
                bytes[i][round] = measure(training, candidates[i]).bytes;
            }
        }
        int best = 0;
        for (int i = 0; i < WIDTHS.length; i++) {
            Arrays.sort(bytes[i]);
            System.out.printf("train\t%d\t%d\t%d\t0\t%d%n", WIDTHS[i], 0, training.length, bytes[i][1]);
            if (bytes[i][1] < bytes[best][1]) best = i;
        }
        return WIDTHS[best];
    }

    private static void warm(Input[] heldOut, Pair pair) {
        active = pair;
        if (active != null) {
            verify(heldOut);
            verify(new Input[]{new Input(Fp2Element.ZERO, PowerField.ZERO), new Input(Fp2Element.ONE, PowerField.ONE),
                    new Input(Fp2Element.of(-1, 0), PowerField.of(-1, 0)), new Input(Fp2Element.of(0, 1), PowerField.of(0, 1))});
        }
        measure(heldOut, pair);
    }

    private static void compare(Input[] heldOut, int width, Pair binary, Pair selected) {
        Pair[] arms = {null, binary, selected};
        String[] names = {"original", "binary", "selected"};
        int[] widths = {0, 1, width};
        for (var pair : arms) warm(heldOut, pair);
        for (int round = 0; round < 6; round++) {
            for (int i = 0; i < arms.length; i++) {
                int arm = (round + (round < 3 ? i : 2 - i)) % arms.length;
                var cost = measure(heldOut, arms[arm]);
                System.out.printf("%s\t%d\t%d\t%d\t%d\t%d%n", names[arm], widths[arm],
                        round + 1, heldOut.length, cost.nanos, cost.bytes);
            }
        }
    }

    private static int load(Path profile, String binding, Pair[] candidates) throws Exception {
        int width = FixedPowerProfile.restore(Files.readString(profile), binding, List.of(FIRST, SECOND))
                .orElseThrow(() -> new IllegalArgumentException("profile mismatch")).width();
        int index = Arrays.binarySearch(WIDTHS, width);
        if (index < 0) throw new IllegalArgumentException("unknown profile width");
        candidates[index] = compile(width);
        return width;
    }

    public static void main(String[] args) throws Exception {
        if (COUNTER == null || !COUNTER.isThreadAllocatedMemoryEnabled()) throw new IllegalStateException("allocation counter required");
        long before = COUNTER.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        Path profile = Path.of(args[1]);
        String binding = identity(args[2]);
        var candidates = new Pair[WIDTHS.length];
        int width;
        int calls = 0;
        System.out.println("stage\twidth\tround\tcalls\tns\tbytes");
        switch (args[0]) {
            case "train" -> {
                width = train(inputs(758893L, 12), candidates);
                Files.writeString(profile, new FixedPowerProfile(binding, List.of(FIRST, SECOND), width).encode());
                calls = 12 * 4 * WIDTHS.length;
            }
            case "replay" -> width = load(profile, binding, candidates);
            default -> throw new IllegalArgumentException("expected train or replay");
        }
        System.out.printf("setup\t%d\t0\t%d\t%d\t%d%n", width, calls,
                System.nanoTime() - start, COUNTER.getCurrentThreadAllocatedBytes() - before);
        Pair selected = candidates[Arrays.binarySearch(WIDTHS, width)];
        var binary = candidates[1] == null ? compile(1) : candidates[1];
        compare(inputs(Long.parseLong(args[3]), 64), width, binary, selected);
    }
}
