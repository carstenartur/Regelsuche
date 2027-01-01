package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class Probe {
    private static double[][] read(String path) throws Exception {
        try (var rows = Files.lines(Path.of(path))) {
            return rows.map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble)
                    .toArray()).toArray(double[][]::new);
        }
    }

    public static void main(String[] args) throws Exception {
        var rows = read(args[0]);
        int p = rows[0].length - 2;
        double[][] x = Arrays.stream(rows).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
        double[] y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
        long[] g = Arrays.stream(rows).mapToLong(r -> (long)r[p+1]).toArray();
        double[] low = new double[p], high = new double[p];
        Arrays.fill(low, -1e8);
        Arrays.fill(high, 1e8);
        var box = new GroupedFormulaSearch.Domain(low, high);
        var search = LearnedStructureSearch.discover(x, y, g, box, 20270101L,
                LearnedStructureSearch.Routing.valueOf(args[2]), EquationSearchDeadline.unlimited());
        var best = search.best().orElseThrow();
        System.out.println(search.attempted() + "," + search.certified() + "," + best.depth());
        System.out.println(best.structure());
        System.out.println(best.formula().expression());
        for (var row : read(args[1])) System.out.println(best.formula().applyAsDouble(row));
    }
}
