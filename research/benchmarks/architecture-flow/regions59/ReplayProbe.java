package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Verify the size ablation with an independent default-limit fit and replay every exported winner. */
public final class ReplayProbe {
    public static void main(String[] args) throws Exception {
        var flow = SearchFlow.parse("search small : Search := by\nbudget 37000\nrun partition 9000");
        System.out.println("dataset,restricted,replayed");
        try (var files = Files.list(Path.of("data"))) {
            for (var file : files.sorted().toList()) {
                var name = file.getFileName().toString().replace(".csv", "");
                var a = Files.readAllLines(file).stream().map(s ->
                        Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
                int p = a[0].length - 1;
                var x = Arrays.stream(a).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
                var y = Arrays.stream(a).mapToDouble(r -> r[p]).toArray();
                var small = flow.fit(x,y).bestKnown().orElseThrow();
                var source = Path.of("new/rs/" + name + ".search");
                if (Files.exists(source)) {
                    var replay = SearchFlow.parse(Files.readString(source)).fit(x,y);
                    var f = replay.entries().get(1).formula();
                    if (!Files.readString(Path.of("new/rs/" + name + ".pred")).equals(
                            Arrays.toString(Arrays.stream(x).mapToDouble(f::applyAsDouble).toArray())))
                        throw new AssertionError(name);
                }
                System.out.println(name + "," + small.knownRmse() + "," + Files.exists(source));
            }
        }
    }
}
