package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** The observed arm. Search, including the trace, runs inside the same CPU allocation as the baseline. */
public final class TransferProbe {
    private static final SearchFlow PLAN = SearchFlow.parse("""
            search full : Search := by
            budget 37000
            limit 8192
            run adaptive 12500
            run refit 1000
            run combine 3000
            run expand 7000
            run structure 5500
            run learned 7000
            run symbolic 10000
            run polynomial 9000
            run partition 9000
            run share 3000
            run merge 3000
            run local 5000
            run transfer 3000
            run rewrite 4000
            run abstract 6000
            """);

    private static String text(ScientificFormula f) {
        return f.expression().replaceAll("\\s+", " ");
    }

    public static void main(String[] args) throws IOException {
        var name = args[0];
        var rows = Files.readAllLines(Path.of("data/" + name + ".csv")).stream().map(line ->
                Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
        int p = rows[0].length - 1;
        double[][] x = Arrays.stream(rows).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
        double[] y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
        var library = TransferLibrary.parse(Files.readString(Path.of("../library.tsv")));
        var trace = new SearchTrace();
        var leaders = trace.run(() -> PLAN.fit(x, y, library));
        String path = "rs/" + name;
        try (var pool = new PrintWriter(path + ".tsv", StandardCharsets.UTF_8);
             var ids = new PrintWriter(path + ".ids", StandardCharsets.UTF_8);
             var log = new PrintWriter(path + ".events", StandardCharsets.UTF_8)) {
            for (var e : leaders.entries()) {
                pool.println(e.stage() + "\t" + e.knownRmse() + "\t" + e.formula().operationCount() + "\t" + text(e.formula()));
            }
            int max = 0;
            for (var e : trace.events()) {
                max = Math.max(max, Math.max(e.id(), e.parent()));
                log.println(e.step() + "\t" + e.stage() + "\t" + e.reason() + "\t" + e.id() + "\t" + e.parent() + "\t" + e.score());
            }
            for (int i = 1; i <= max; i++) ids.println(i + "\t" + text(trace.formula(i)));
            if (pool.checkError() || log.checkError() || ids.checkError()) throw new IOException("Incomplete export");
        }
        try (var costs = new PrintWriter(path + ".cost", StandardCharsets.UTF_8)) {
            for (var e : leaders.entries()) costs.println(e.formula().directOperationCount());
            if (costs.checkError()) throw new IOException("Incomplete cost export");
        }
        var best = leaders.bestKnown().orElseThrow();
        if (trace.decisions().size() != leaders.entries().size()) throw new AssertionError();
        if (best.formula().portableTree().isPresent() && best.formula().depth() <= 128 && best.formula().operationCount() <= 8192) Files.writeString(Path.of(path + ".search"), best.formula().searchSource());
        Files.writeString(Path.of(path + ".pred"), Arrays.toString(Arrays.stream(x)
                .mapToDouble(best.formula()::applyAsDouble).toArray()));
        System.out.println(name + " " + best.knownRmse() + " " + best.formula().operationCount());
    }
}
