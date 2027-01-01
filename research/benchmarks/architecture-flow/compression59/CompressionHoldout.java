package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.IntStream;

/** Cross-check only the new operation. Identical inputs share a fold. */
public final class CompressionHoldout {
    public static void main(String[] args) throws Exception {
        var flow = SearchFlow.parse("""
                search regions : Search := by
                  budget 37000
                  limit 8192
                  run partition 9000
                  run share 3000
                  run merge 3000
                  run local 5000
                """);
        for (String name : args) {
            var a = Files.readAllLines(Path.of("data/" + name + ".csv")).stream().map(s ->
                    Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
            int p = a[0].length - 1;
            var fold = Files.readAllLines(Path.of("folds/" + name)).stream().mapToInt(Integer::parseInt).toArray();
            double[] predictions = new double[a.length];
            for (int k = 0; k < 5; k++) {
                int held = k;
                int[] train = IntStream.range(0, a.length).filter(i -> fold[i] != held).toArray();
                var x = Arrays.stream(train).mapToObj(i -> Arrays.copyOf(a[i], p)).toArray(double[][]::new);
                var y = Arrays.stream(train).mapToDouble(i -> a[i][p]).toArray();
                var model = flow.fit(x, y).bestKnown().orElseThrow().formula();
                for (int i = 0; i < a.length; i++) {
                    if (fold[i] == held) predictions[i] = model.applyAsDouble(Arrays.copyOf(a[i], p));
                }
            }
            Files.writeString(Path.of("folds/" + name + ".compact"), Arrays.toString(predictions));
        }
    }
}
