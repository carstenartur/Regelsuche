package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.SplittableRandom;

/** Constructed pre/post source compatibility capture; no historical benchmark data. */
public final class NativeCoverageReplay {
    private NativeCoverageReplay() {}

    public static void main(String[] args) throws IOException, NoSuchAlgorithmException {
        if (args.length != 1) throw new IllegalArgumentException("one output TSV path required");
        var rows = new ArrayList<String>();
        rows.add("case\tmodels\tnative\tpredictions\tsha256");
        for (int kind = 0; kind < 10; kind++) {
            var models = models(kind);
            var digest = MessageDigest.getInstance("SHA-256");
            int nativeCount = 0, predictions = 0;
            for (var model : models) {
                if (model.nativeProgram().isPresent()) nativeCount++;
                String identity = model.family() + ":" + model.expression() + ":" + model.complexity()
                        + ":" + model.fittedParameterCount() + ":" + model.formula().isPresent()
                        + ":" + model.archiveFormula().flatMap(ScientificFormula::portableTree)
                        + ":" + model.signalComponent() + ":" + model.tones();
                digest.update(identity.getBytes(StandardCharsets.UTF_8));
                for (double[] probe : probes(kind)) {
                    digest.update(Long.toHexString(Double.doubleToLongBits(model.predict(probe))).getBytes(StandardCharsets.US_ASCII));
                    digest.update((byte) '\n');
                    predictions++;
                }
            }
            rows.add(kind + "\t" + models.size() + "\t" + nativeCount + "\t" + predictions + "\t"
                    + HexFormat.of().formatHex(digest.digest()));
        }
        Files.writeString(Path.of(args[0]), String.join("\n", rows) + "\n", StandardCharsets.UTF_8);
    }

    static int dimensions(int kind) { return kind % 5 == 0 ? 4 : kind % 5 < 3 ? 1 : 2; }

    static List<EquationModel> models(int kind) {
        int sourceKind = kind % 5;
        var random = new SplittableRandom(294193 + sourceKind);
        double[][] x = new double[96][dimensions(kind)];
        for (double[] row : x) for (int j = 0; j < row.length; j++) row[j] = random.nextDouble(.3, 3);
        double[] y = Arrays.stream(x).mapToDouble(row -> switch (sourceKind) {
            case 0 -> 0.73 + 1.8 * Math.exp(row[0] - row[1]) - 2.3 * Math.log(row[2] + row[3]);
            case 1 -> 6.5 - 2.75 * Math.exp(.43 * row[0]);
            case 2 -> 3.1 - 1.4 * Math.pow(row[0], 2.35);
            case 3 -> row[0] * (.7 + 1.3 * Math.sin(7 * row[1]) + .2 * Math.cos(7 * row[1]) + .4 * Math.exp(.3 * row[1]));
            default -> .8 + .3 * row[1] - .17 * row[1] * row[1] + 1.3 * Math.sin(7 * row[1]) - .4 * Math.cos(7 * row[1]);
        }).toArray();
        var sources = switch (sourceKind) {
            case 0 -> SeparableEquationSearch.fit(x, y);
            case 1, 2 -> GrowthProfileSearch.fit(x, y);
            case 3 -> FactoredResponseSearch.fit(x, y);
            default -> {
                var axis = ResidualSpectrumSearch.Axis.from(x, 1);
                var fitted = new ResidualSpectrumSearch.Fit(new double[] {7, 13},
                        new double[] {.3, -.17, 1.3, -.4, .7, .2}, .8, new double[x.length], 0);
                yield List.of(fitted.model(axis, 2.1));
            }
        };
        if (kind < 5) return sources;
        for (int i = 0; i < y.length; i++) y[i] += .017 * x[i][0];
        return ResidualEquationSearch.fit(x, y, sources, null);
    }

    static double[][] probes(int kind) {
        int width = dimensions(kind);
        var random = new SplittableRandom(104827);
        var rows = new ArrayList<double[]>();
        for (int i = 0; i < 32; i++) {
            double[] row = new double[width];
            for (int j = 0; j < width; j++) row[j] = random.nextDouble(-10, 10);
            rows.add(row);
        }
        for (double value : new double[] {0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE, Double.MIN_NORMAL,
                -Double.MIN_NORMAL, 1, -1, 1e-200, -1e-200, 1e200, -1e200, Double.MAX_VALUE,
                -Double.MAX_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN}) {
            for (int axis = 0; axis < width; axis++) {
                double[] row = new double[width];
                Arrays.fill(row, 1);
                row[axis] = value;
                rows.add(row);
            }
        }
        return rows.toArray(double[][]::new);
    }
}
