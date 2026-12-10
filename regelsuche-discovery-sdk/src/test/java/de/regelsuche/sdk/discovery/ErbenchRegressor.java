package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Fits only the anonymous training matrix. No reference expressions or external test points enter this process. */
public final class ErbenchRegressor {
    private ErbenchRegressor() {}

    public static void main(String[] args) throws Exception {
        var options = options(args[0]);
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
                String prediction = expression(selected);
                if (args.length == 2) {
                    var path = Path.of(args[1]).resolve(Path.of(line).getFileName() + ".tsv");
                    writePortfolio(path, args[0], result.ranked(), selected);
                }
                if (args[0].equals("stable") || args[0].equals("expanded-stable")) {
                    // The competition requires a finite formula even if all screened alternatives fail.
                    String stable = result.extrapolationPrediction().isPresent()
                            ? expression(result.extrapolationPrediction()) : Double.toString(median(y));
                    System.out.println("ERBENCH\t" + stable);
                } else if (args[0].equals("rounded")) {
                    var law = result.roundedRationalLaw().or(result::observedPolynomialLaw).or(() -> selected);
                    System.out.println("ERBENCH\t" + expression(law));
                } else if (args[0].equals("observed")) {
                    var exact = result.observedPolynomialLaw();
                    String ranks = result.observedPolynomials().stream()
                            .map(candidate -> Integer.toString(result.ranked().indexOf(candidate) + 1))
                            .collect(Collectors.joining(","));
                    System.out.println("ERBENCH\t" + expression(exact.or(() -> selected)) + "\t" + prediction
                            + "\t" + result.ranked().size() + "\t" + ranks);
                } else {
                    System.out.println("ERBENCH\t" + prediction);
                }
            } catch (RuntimeException | IOException invalid) {
                System.err.println(invalid);
                System.out.println("ERBENCH\tFIT_ERROR");
            }
        }
    }

    private static EquationSearchOptions options(String profile) {
        return switch (profile) {
            case "baseline" -> EquationSearchOptions.broadSearch().withComposedCoordinateLaws();
            case "multi", "observed" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                    .withExactObservedPolynomials().withExactMultivariatePolynomials();
            case "rounded" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                    .withExactObservedPolynomials().withExactMultivariatePolynomials().withRoundedRationalLaws(1e-8);
            case "exact" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs().withExactObservedPolynomials();
            case "stable" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs().withExtrapolationSelection();
            case "recombined" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses();
            case "expanded", "expanded-stable", "projected", "decimal", "nested", "inner", "shared", "translated", "recovered" -> {
                var expanded = EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                        .withRecombinedResponses().withExpandedCoordinateLaws();
                if (profile.equals("expanded")) yield expanded;
                if (profile.equals("expanded-stable")) yield expanded.withExtrapolationSelection();
                var projected = expanded.withProjectedCoordinateLaws();
                if (profile.equals("projected")) yield projected;
                var decimal = projected.withShortDecimalCoefficients();
                if (profile.equals("decimal")) yield decimal;
                var nested = decimal.withNestedCoordinateLaws();
                if (profile.equals("nested")) yield nested;
                var inner = nested.withInnerCoordinateCoefficients();
                if (profile.equals("inner")) yield inner;
                var shared = inner.withSharedSubexpressions();
                if (profile.equals("shared")) yield shared;
                var translated = shared.withTranslatedResponses();
                yield profile.equals("translated") ? translated : translated.withSymbolicCoefficientRecovery();
            }
            case "joint" -> EquationSearchOptions.broadSearch().withJointCoordinatePairs();
            default -> throw new IllegalArgumentException("unknown profile");
        };
    }

    private static void writePortfolio(Path path, String profile, List<RankedEquation> ranked,
                                       Optional<RankedEquation> selected) throws IOException {
        try (var rows = Files.newBufferedWriter(path, java.nio.charset.StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE)) {
            boolean markChoice = List.of("recombined", "expanded", "projected", "decimal", "nested", "inner", "shared", "translated", "recovered").contains(profile);
            rows.write(markChoice ? "family\texpression\tselected\n" : "family\texpression\n");
            for (var candidate : ranked) {
                rows.write(candidate.model().family() + "\t" + expression(Optional.of(candidate)));
                if (markChoice) rows.write(candidate == selected.orElse(null) ? "\t1" : "\t0");
                rows.newLine();
            }
        }
    }

    private static double median(double[] y) {
        java.util.Arrays.sort(y);
        double lower = y[(y.length - 1) / 2];
        double upper = y[y.length / 2];
        return lower == upper ? lower : lower * 0.5 + upper * 0.5;
    }

    private static String expression(Optional<RankedEquation> selected) {
        return selected.map(candidate -> candidate.model().expression().replaceAll("\\bx([0-9]+)\\b", "x_$1")
                .replace("^", "**").replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1")).orElse("");
    }
}
