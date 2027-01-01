import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;

/** The only responses visible to the Java workers are training labels. */
public final class Panel {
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
        var fit = args[4].equals("Adaptive")
                ? AdaptiveFormulaSearch.fit(x, y, groups, domain, 20270101L, 3)
                : GroupedFormulaSearch.fit(x, y, groups, domain, 20270101L);
        try (var out = new PrintWriter(args[2], StandardCharsets.UTF_8)) {
            var f = fit.formula();
            System.err.println("rows=" + fit.refitRows() + " selected=" + fit.selected() + " options=" + fit.scores());
            write(out, args[4], new EquationModel(fit.selected().family(), f.expression(),
                    1 + f.operationCount(), fit::predict), query);
            if (out.checkError()) throw new IOException("Incomplete prediction file");
        }
    }
}
