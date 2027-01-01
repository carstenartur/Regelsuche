package de.regelsuche.math.algorithms.scientific;

import java.util.*;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;

/** Only training and validation labels are visible to the worker. */
public final class Compare {
    private static double[][] read(String file) throws IOException {
        try (var stream = Files.lines(Path.of(file), StandardCharsets.UTF_8)) {
            return stream.map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble)
                    .toArray()).toArray(double[][]::new);
        }
    }
    private static void write(PrintWriter out, String name, EquationModel m, double[][] query) {
        out.print(name + "\t" + m.family() + "\t" + m.expression().replaceAll("\\s+", " ") + "\t");
        for (int i = 0; i < query.length; i++) {
            if (i != 0) out.print(',');
            out.print(m.predict(query[i]));
        }
        out.println();
    }
    public static void main(String[] args) throws IOException {
        var os = (com.sun.management.OperatingSystemMXBean)java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        var limit = new EquationSearchDeadline(39000, os::getProcessCpuTime);
        double[][] rows = read(args[0]), query = read(args[1]);
        int n = rows.length, p = query[0].length;
        double[][] x = new double[n][];
        double[] y = new double[n];
        long[] groups = new long[n];
        for (int i=0; i<n; i++) {
            x[i] = Arrays.copyOf(rows[i], p);
            y[i] = rows[i][p];
            groups[i] = (long)rows[i][p+1];
        }
        double[] lower = new double[p], upper = new double[p];
        Arrays.fill(lower, -1e8);
        Arrays.fill(upper, 1e8);
        // Declare strictly positive sensor channels by physical semantics, never by test extrema.
        int[] positive = switch (args[3]) {
            case "airfoil" -> new int[] {0, 2, 3, 4};
            case "cnc" -> new int[] {0, 1, 2, 3, 4};
            case "concrete" -> new int[] {0, 3, 7};
            case "gas" -> new int[] {1, 3, 4, 5, 6, 7, 8};
            case "power" -> new int[] {1, 2};
            case "auto" -> new int[] {0, 1, 2, 3, 4};
            case "yacht" -> new int[] {1, 2, 3, 4, 5};
            default -> new int[0];
        };
        for (int j : positive) lower[j] = 1e-8;
        var domain = new GroupedFormulaSearch.Domain(lower, upper);

        if (args[3].equals("law")) {
            Arrays.fill(lower, -2);
            Arrays.fill(upper, 2);
            domain = new GroupedFormulaSearch.Domain(lower, upper);
        }
        var v = read(args[5]);
        var vx = Arrays.stream(v).map(t -> Arrays.copyOf(t,p)).toArray(double[][]::new);
        var vy = Arrays.stream(v).mapToDouble(t -> t[p]).toArray();
        GroupedFormulaSearch.Result fit;
        if (args[4].equals("old")) {
            fit = AdaptiveFormulaSearch.fit(x,y,groups,domain,20270101L,3);
        } else {
            var choice = PredictivePortfolio.fit(x,y,groups,domain,20270101L,vx,vy,
                    args[3].equals("battery") ? z -> Math.pow(10,Math.clamp(z,0,6)) : z -> z,
                    limit,true,!args[4].equals("new") ? List.of(
                        ScientificSearch.builder().profile(SearchProfile.SYMBOLIC_REGRESSION)
                            .cpuBudget(java.time.Duration.ofSeconds(2)).cpuScope(SearchBudget.CpuScope.PROCESS).build())
                        : List.of());
            fit = choice.selected();
            System.err.println("stopped=" + choice.stopped() + " baseline=" + choice.baseline().selected());
        }
        try (var out = new PrintWriter(args[2], StandardCharsets.UTF_8)) {
            var f = fit.formula();
            System.err.println("rows=" + fit.refitRows() + " selected=" + fit.selected() + " options=" + fit.scores());
            write(out, args[4], new EquationModel(fit.selected().family(), f.expression(),
                    1 + f.operationCount(), fit::predict), query);
            if (out.checkError()) throw new IOException("Incomplete prediction file");
        }
    }
}
