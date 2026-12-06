package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Writes every budget stop, amount charged and learned law for comparing two SDK class paths. */
public final class SparseLagBudgetReplay {
    private record Outcome(boolean completed, long work, List<String> laws) {}

    private static Outcome run(List<BigInteger> inputs, int bits, long allowance) {
        var limits = new SequenceGenerators.Limits(allowance, bits, 4);
        var budget = new GeneratorBudget(limits);
        try {
            inputs.forEach(budget::check);
            var laws = SparseLagRecurrences.learn(-9, inputs, limits, budget);
            return new Outcome(true, budget.used(), laws.stream().map(SequenceGenerators.Law::description).toList());
        } catch (GeneratorBudget.LimitReached limit) {
            return new Outcome(false, budget.used(), List.of());
        }
    }

    public static void main(String[] args) throws Exception {
        var fixtures = new ArrayList<List<BigInteger>>();
        try (var rows = Files.lines(Path.of(args[0]))) {
            rows.skip(1).limit(24).forEach(row -> fixtures.add(Arrays.stream(row.split("\t")[2].split(","))
                    .limit(20).map(BigInteger::new).toList()));
        }
        var prime = BigInteger.valueOf(65_521);
        for (var center : List.of(prime, BigInteger.ONE.shiftLeft(63), BigInteger.ONE.shiftLeft(127))) {
            var crossings = new ArrayList<BigInteger>();
            var multiples = new ArrayList<BigInteger>();
            for (int i = -10; i < 10; i++) {
                var value = center.add(BigInteger.valueOf(i));
                crossings.add((i & 1) == 0 ? value.negate() : value);
                multiples.add(value.multiply(prime));
            }
            fixtures.add(crossings);
            fixtures.add(multiples);
        }
        System.out.println("case\tbits\tallowance\tcompleted\twork\tlaws");
        for (int c = 0; c < fixtures.size(); c++) {
            var values = fixtures.get(c);
            for (int bits : new int[]{4, 16, 63, 64, 65, 127, 128, 129, 4096}) {
                long full = run(values, bits, 2_000_000).work();
                for (long allowed : new long[]{1, 20, Math.max(1, full - 1), full, full + 1, 2_000_000}) {
                    var out = run(values, bits, allowed);
                    System.out.println(c + "\t" + bits + "\t" + allowed + "\t" + out.completed()
                            + "\t" + out.work() + "\t" + String.join(" | ", out.laws()));
                }
            }
        }
    }
}
