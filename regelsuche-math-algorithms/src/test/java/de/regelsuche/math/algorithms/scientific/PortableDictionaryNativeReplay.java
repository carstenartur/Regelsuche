package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.SplittableRandom;

/** Frozen pre-change/post-change native regression capture; not a discovery benchmark. */
public final class PortableDictionaryNativeReplay {
    private PortableDictionaryNativeReplay() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("one output TSV path required");
        var records = new ArrayList<String>();
        records.add("columns\tcase\tstage\tmodels\tpredictions\tnonfinite\tsha256");
        for (int columns : new int[]{1, 2, 4, 6}) {
            double[][] x = observations(160, columns, 842317L + columns, 2.5);
            double[][] probes = probes(columns);
            recordDictionary(records, columns, x, probes);
            for (int family = 0; family < 4; family++) {
                double[] y = targets(x, family);
                var sparse = new Fingerprint();
                for (var model : SparseAdditiveSearch.fit(x, y)) sparse.model(model, probes);
                records.add(sparse.row(columns, family, "sparse"));
                var standard = new Fingerprint();
                var found = ScientificEquationSearch.discover(x, y);
                standard.add(found.fitRows() + ":" + found.interiorValidationRows() + ":" + found.edgeValidationRows());
                for (var ranked : found.ranked()) {
                    standard.number(ranked.interiorNmse());
                    standard.number(ranked.edgeNmse());
                    standard.number(ranked.selectionScore());
                    standard.number(ranked.interiorRelativeTailError());
                    standard.number(ranked.edgeRelativeTailError());
                    standard.model(ranked.model(), probes);
                }
                records.add(standard.row(columns, family, "standard"));
            }
        }
        Files.writeString(Path.of(args[0]), String.join("\n", records) + "\n", StandardCharsets.UTF_8);
    }

    private static void recordDictionary(List<String> records, int columns, double[][] x, double[][] probes) {
        var capture = new Fingerprint();
        for (var column : SparseAdditiveSearch.fixedDictionary(x)) {
            capture.models++;
            capture.add(column.expression());
            capture.add(column.complexity() + ":" + column.frequencyAxis());
            capture.number(column.scale());
            for (double value : column.values()) capture.number(value);
            for (double[] probe : probes) capture.prediction(column.evaluate().applyAsDouble(probe));
        }
        records.add(capture.row(columns, -1, "dictionary"));
    }

    private static double[] targets(double[][] rows, int family) {
        var noise = new SplittableRandom(71231L + family);
        double[] target = new double[rows.length];
        for (int i = 0; i < rows.length; i++) {
            double a = rows[i][0], b = rows[i][rows[i].length - 1];
            target[i] = switch (family) {
                case 0 -> 0.3 + 1.7 * a - 0.4 * b * b + 0.2 * a * b;
                case 1 -> -0.5 + 1.3 * Math.atan(a) + 0.7 * Math.signum(b);
                case 2 -> 0.6 + 1.2 * Math.sin(2.3 * a) - 0.8 * b * Math.exp(-b * b);
                default -> noise.nextDouble(-1, 1);
            };
        }
        return target;
    }

    private static double[][] observations(int count, int columns, long seed, double span) {
        var random = new SplittableRandom(seed);
        var rows = new double[count][columns];
        for (var row : rows) for (int j = 0; j < columns; j++) row[j] = span * random.nextDouble(-1, 1);
        return rows;
    }

    private static double[][] probes(int columns) {
        var rows = new ArrayList<double[]>();
        rows.addAll(List.of(observations(64, columns, 913987L + columns, 5)));
        for (double special : new double[]{0.0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
                Double.MIN_NORMAL, -Double.MIN_NORMAL, 0.1, -0.1, 1, -1,
                1e-100, -1e-100, 1e100, -1e100, Double.MAX_VALUE, -Double.MAX_VALUE,
                Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN}) {
            double[] row = new double[columns];
            java.util.Arrays.fill(row, special);
            rows.add(row);
        }
        return rows.toArray(double[][]::new);
    }

    private static final class Fingerprint {
        private final MessageDigest digest = digest();
        private int models;
        private int predictions;
        private int nonfinite;

        private static MessageDigest digest() {
            try { return MessageDigest.getInstance("SHA-256"); }
            catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        }

        private void add(String value) {
            digest.update(value.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) '\n');
        }

        private void number(double value) {
            // Preserve all binary64 bits except unspecified NaN payload/sign.
            add(Long.toHexString(Double.doubleToLongBits(value)));
        }

        private void prediction(double value) {
            predictions++;
            if (!Double.isFinite(value)) nonfinite++;
            number(value);
        }

        private void model(EquationModel model, double[][] probes) {
            models++;
            add(model.family());
            add(model.expression());
            add(model.complexity() + ":" + model.fittedParameterCount());
            for (var probe : probes) prediction(model.predict(probe));
        }

        private String row(int columns, int family, String stage) {
            return columns + "\t" + family + "\t" + stage + "\t" + models + "\t"
                    + predictions + "\t" + nonfinite + "\t" + HexFormat.of().formatHex(digest.digest());
        }
    }
}
