package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/** Diagnostic only. Replace the time cut by a breakpoint after a specified number of successful proposals.
 * No expression, coefficient, target score or retained ID from a previous run is supplied. */
public final class ReplayCut {
    public static void main(String[] args) throws Exception {
        var rows = Files.readAllLines(Path.of(args[0])).stream().map(line ->
                Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
        int p = rows[0].length - 1;
        double[][] x = Arrays.stream(rows).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
        double[] y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
        var operation = SearchFlow.Operation.valueOf(args[1]);
        var plan = SearchFlow.parse("fit all 180000\nadaptive 180000\nlearned 180000").only(operation);
        var remaining = new AtomicInteger(Integer.parseInt(args[2]));
        var trace = new SearchTrace();
        var deadline = EquationSearchDeadline.unlimited();
        trace.breakAt(e -> (operation == SearchFlow.Operation.ADAPTIVE ? e.reason().equals("RANKED")
                        : e.reason().equals("ARCHIVED") && e.stage().startsWith("layer/"))
                && remaining.decrementAndGet() == 0, events -> deadline.cancel());
        var result = trace.run(() -> plan.fit(x, y, deadline));
        if (!deadline.stopRequested() || result.entries().size() != 1 + Integer.parseInt(args[2]))
            throw new IllegalStateException("Breakpoint not reproduced");
        for (var entry : result.entries().stream().skip(1).toList()) {
            var f = entry.formula();
            System.out.println(entry.stage() + "\t" + entry.knownRmse() + "\t" + f.operationCount() + "\t"
                    + f.expression().replaceAll("\\s+", " "));
        }
    }
}
