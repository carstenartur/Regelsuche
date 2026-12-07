package de.regelsuche.math.algorithms.sequence;

import com.sun.management.ThreadMXBean;
import de.regelsuche.sdk.discovery.SequenceDiscovery;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Measures one thread after warm-up and retains counters for independent execution comparisons. */
public final class SparseLagCost {
    private static final SequenceGenerators.Limits GENERATORS = new SequenceGenerators.Limits(2_000_000, 4096, 4)
            .withStepDifferenceProducts().withSparseImplicitRecurrences();
    private static final PolynomialRecurrences.Limits RECURRENCES = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);

    private record Input(int first, List<BigInteger> prefix) {}
    private record Counts(long work, int models, int fingerprint) {}

    private static List<Input> read(Path path) throws Exception {
        try (var lines = Files.lines(path)) {
            return lines.skip(1).map(line -> {
                var row = line.split("\t");
                return new Input(Integer.parseInt(row[1]), Arrays.stream(row[2].split(",")).map(BigInteger::new).toList());
            }).toList();
        }
    }

    /** Includes input checks, sparse search, and the ordered set of discovered training laws. */
    private static Counts kernel(List<Input> inputs) {
        long work = 0;
        int models = 0, fingerprint = 0;
        for (Input input : inputs) {
            var fit = input.prefix.subList(0, 20);
            var budget = new GeneratorBudget(GENERATORS);
            try {
                fit.forEach(budget::check);
                var laws = SparseLagRecurrences.learn(input.first, fit, GENERATORS, budget);
                models += laws.size();
                fingerprint = 31 * fingerprint + laws.size();
                for (var law : laws) fingerprint = 31 * fingerprint + law.description().hashCode();
            } catch (GeneratorBudget.LimitReached exhausted) {
                fingerprint = 31 * fingerprint + 7;
            }
            work += budget.used();
        }
        return new Counts(work, models, fingerprint);
    }

    /** Times the regular portfolio including discovery, validation and ten-term forecast. */
    private static Counts forecast(List<Input> inputs) {
        int predicted = 0, fingerprint = 0;
        for (Input input : inputs) {
            var result = SequenceDiscovery.discover(input.first, input.prefix, RECURRENCES, GENERATORS).forecast(10);
            if (!result.values().isEmpty()) predicted++;
            fingerprint = 31 * fingerprint + result.values().hashCode();
        }
        return new Counts(0, predicted, fingerprint);
    }

    public static void main(String[] args) throws Exception {
        boolean whole = args[1].equals("sdk");
        if (!whole && !args[1].equals("kernel")) throw new IllegalArgumentException("kernel or sdk expected");
        var inputs = read(Path.of(args[0]));
        var bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        for (int pass = 0; pass < 19; pass++) {
            long cpu = bean.getCurrentThreadCpuTime();
            long allocated = bean.getCurrentThreadAllocatedBytes();
            var counts = whole ? forecast(inputs) : kernel(inputs);
            long elapsed = bean.getCurrentThreadCpuTime() - cpu;
            long bytes = bean.getCurrentThreadAllocatedBytes() - allocated;
            System.out.println(pass + "\t" + elapsed + "\t" + bytes + "\t" + counts.work
                    + "\t" + counts.models + "\t" + counts.fingerprint);
        }
    }
}
