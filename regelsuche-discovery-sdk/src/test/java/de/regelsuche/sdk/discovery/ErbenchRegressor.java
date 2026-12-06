package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Fits only the anonymous training matrix. No reference expressions or external test points enter this process. */
public final class ErbenchRegressor {
    private ErbenchRegressor() {}

    public static void main(String[] args) throws Exception {
        var options = switch (args[0]) {
            case "baseline" -> EquationSearchOptions.broadSearch().withComposedCoordinateLaws();
            case "multi" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                    .withExactObservedPolynomials().withExactMultivariatePolynomials();
            case "exact" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs().withExactObservedPolynomials();
            case "joint" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs();
            default -> throw new IllegalArgumentException("unknown profile");
        };
        var input = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("ERBENCH\tREADY");
        for (String line; (line = input.readLine()) != null;) {
            try (var data = new DataInputStream(Files.newInputStream(Path.of(line)))) {
                int n = data.readInt(), d = data.readInt();
                if (n < 8 || d < 1 || Files.size(Path.of(line)) != 8L + 8L * n * (d + 1L)) {
                    throw new IllegalArgumentException("invalid training matrix");
                }
                double[][] x = new double[n][d];
                double[] y = new double[n];
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < d; j++) x[i][j] = data.readDouble();
                    y[i] = data.readDouble();
                }
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
                var selected = result.parsimonious().or(result::best);
                String formula = selected.map(r -> r.model().expression()).orElse("");
                System.out.println("ERBENCH\t" + formula.replaceAll("\\bx([0-9]+)\\b", "x_$1").replace("^", "**")
                        .replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1"));
            } catch (RuntimeException | java.io.IOException invalid) {
                System.err.println(invalid);
                System.out.println("ERBENCH\tFIT_ERROR");
            }
        }
    }
}
