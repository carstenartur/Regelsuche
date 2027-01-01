package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Verify exported portable winners on all rows. */
public final class ParameterReplay {
    public static void main(String[] args) throws Exception {
        System.out.println("dataset,replayed");
        try (var files = Files.list(Path.of("data"))) {
            for (var file : files.sorted().toList()) {
                var name = file.getFileName().toString().replace(".csv", "");
                var a = Files.readAllLines(file).stream().map(s ->
                        Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
                int p = a[0].length - 1;
                var x = Arrays.stream(a).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
                var y = Arrays.stream(a).mapToDouble(r -> r[p]).toArray();
                var source = Path.of("new/rs/" + name + ".search");
                if (!Files.exists(source)) throw new AssertionError(name);
                var original = SearchFlow.parse(Files.readString(Path.of("base/rs/" + name + ".search")));
                String exported = Files.readString(source);
                var compiled = SearchFlow.parse(exported);
                var old = original.bindings().getFirst().formula();
                String discovered = ParameterDiscovery.discover(old, EquationSearchDeadline.unlimited());
                if (!exported.equals(discovered == null ? old.searchSource() : discovered))
                    throw new AssertionError("Different program " + name);
                if (!compiled.bindings().getFirst().formula().tree().equals(original.bindings().getFirst().formula().tree()))
                    throw new AssertionError("Different expression " + name);
                var replay = compiled.fit(x,y);
                var f = replay.entries().get(1).formula();
                if (!Files.readString(Path.of("new/rs/" + name + ".pred")).equals(
                        Arrays.toString(Arrays.stream(x).mapToDouble(f::applyAsDouble).toArray())))
                    throw new AssertionError(name);
                System.out.println(name + "," + Files.exists(source));
            }
        }
    }
}
