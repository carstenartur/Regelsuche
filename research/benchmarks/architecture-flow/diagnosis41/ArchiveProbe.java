package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** The observed arm. Search, including the trace, runs inside the same CPU allocation as the baseline. */
public final class ArchiveProbe {
    static final SearchFlow PLAN = SearchScript.archive().asFlow().orElseThrow().withOperationLimit(8192);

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
