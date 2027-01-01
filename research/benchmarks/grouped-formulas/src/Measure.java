import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.time.Duration;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;

/** The only responses visible to the Java workers are training labels. */
public final class Measure {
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
        try (var out = new PrintWriter(args[2], StandardCharsets.UTF_8)) {
            for (var profile : List.of(SearchProfile.SYMBOLIC_REGRESSION,
                    SearchProfile.SYSTEM_IDENTIFICATION, SearchProfile.EXPERIMENTAL)) {
                var search = ScientificSearch.builder().profile(profile)
                        .cpuScope(SearchBudget.CpuScope.PROCESS).cpuBudget(Duration.ofSeconds(6)).build();
                var result = search.discover(x, y, groups);
                var r = result.run().result();
                System.err.println(profile+" "+r.diagnostics().termination()+" "+r.ranked().size()+" "+r.fitRows());
                int count = 0;
                for (var e : r.ranked()) {
                    if (count >= 32) break;
                    write(out, profile + "/" + count++, e.model(), query);
                }
                if (result.bestFormula().isPresent()) {
                    var f = result.bestFormula().orElseThrow();
                    write(out, profile + "/formula", new EquationModel("refined", f.toString(), 1, f), query);
                }
            }
            for (var e : RegularizedResponseSurfaces.fit(x,y).entrySet()) {
                write(out, "response/"+e.getKey(),e.getValue(),query);
            }
            if (out.checkError()) throw new IOException("Incomplete prediction file");
        }
    }
}
