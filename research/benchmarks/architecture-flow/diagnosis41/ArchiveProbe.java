package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** The observed arm. Search, including the trace, runs inside the same CPU allocation as the baseline. */
public final class ArchiveProbe {
    static final SearchFlow PLAN = SearchFlow.parse("""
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
        var library = TransferLibrary.parse(Files.readString(Path.of("library.tsv")));
        var leaders = PLAN.fit(x,y,library);
        var t = Train.read(Path.of("test",name+".csv"));
        try (var out = new PrintWriter("rs/"+name+".tsv",StandardCharsets.UTF_8)) {
            for (var entry : leaders.entries()) {
                var f = entry.formula();
                out.println(entry.stage()+"\t"+entry.knownRmse()+"\t"+f.exactOperationCount()+"\t"+
                        Arrays.toString(Arrays.stream(t).mapToDouble(f::applyAsDouble).toArray())+"\t"+text(f));
            }
            if (out.checkError()) throw new IOException("Incomplete archive");
        }
    }
}
