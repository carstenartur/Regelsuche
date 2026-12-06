package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Post hoc inspection of the already frozen search on a development sample of training prefixes. */
public final class SparseLagDiagnostics {
    private SparseLagDiagnostics() {}

    public static void main(String[] args) throws Exception {
        try (var input = Files.newBufferedReader(Path.of(args[0]))) {
            if (!"case\tfirst_index\tprefix".equals(input.readLine())) throw new IllegalArgumentException("input header");
            System.out.println("case\tstage\ttraining_relations\tvalidation_relations\trelations");
            String line;
            while ((line = input.readLine()) != null) {
                var row = line.split("\t", -1);
                diagnose(row[0], Integer.parseInt(row[1]), Arrays.stream(row[2].split(",")).map(BigInteger::new).toList());
            }
        }
    }

    private static void diagnose(String key, int first, List<BigInteger> terms) {
        var fit = terms.subList(0, 20);
        var limits = new SequenceGenerators.Limits(2_000_000, 4096, 4).withSparseImplicitRecurrences();
        var budget = new GeneratorBudget(limits);
        try {
            budget.buffer(terms.size());
            terms.forEach(budget::check);
            var candidates = SparseLagRecurrences.learn(first, fit, limits, budget);
            int undefined = 0;
            int validated = 0;
            var confirmed = new java.util.ArrayList<String>();
            for (var law : candidates) {
                var next = law.generate((long) first + 20, 5, fit.getLast(), budget);
                if (next.isEmpty()) undefined++;
                if (next.equals(terms.subList(20, 25))) {
                    validated++;
                    confirmed.add(law.description());
                }
            }
            String stage;
            if (fit.stream().distinct().count() < 6) stage = "insufficient_distinct_values";
            else if (candidates.isEmpty()) stage = "no_training_relation";
            else if (undefined == candidates.size()) stage = "no_unique_validation_rollout";
            else if (validated == 0) stage = "wrong_validation_values";
            else stage = "passed_validation";
            System.out.println(String.join("\t", key, stage, Integer.toString(candidates.size()),
                    Integer.toString(validated), confirmed.isEmpty() ? "-" : String.join(" | ", confirmed)));
        } catch (GeneratorBudget.LimitReached limit) {
            System.out.println(key + "\twork_or_magnitude_limit\t-\t-\t-");
        }
    }
}
