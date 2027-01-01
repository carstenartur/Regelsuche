package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class DecisionProbe {
    public static void main(String[] args) throws Exception {
        var lib = TransferLibrary.parse(Files.readString(Path.of("library.tsv")));
        System.out.println("dataset\tindex\tdecision\tvalidation_sse\trecipe\tfolds");
        try (var files = Files.list(Path.of("data"))) {
            for (var f : files.sorted().toList()) {
                var rows = Train.read(f);
                var t = Train.read(Path.of("test").resolve(f.getFileName()));
                int p = rows[0].length-1;
                var x = Arrays.stream(rows).map(r -> Arrays.copyOf(r,p)).toArray(double[][]::new);
                var y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
                var report = lib.explainPrediction(x,y);
                String old = Files.readAllLines(Path.of("prior",f.getFileName()+".tsv")).get(1).split("\t")[1];
                var values = Arrays.stream(t).mapToDouble(report.model()::applyAsDouble).toArray();
                if (!Arrays.toString(values).equals(old)) throw new AssertionError(f);
                int i = 0;
                for (var c : report.candidates()) {
                    System.out.println(f.getFileName().toString().replace(".csv","")+"\t"+(i++)+"\t"+c.decision()
                            +"\t"+c.squaredError()+"\t"+c.recipe()+"\t"+c.folds());
                }
            }
        }
    }
}
