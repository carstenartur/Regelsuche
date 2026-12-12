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

/** Constructed pre/post compatibility capture. Uses only the old public/package API; no quality benchmark. */
public final class NativeEvaluationCompatibilityReplay {
    private NativeEvaluationCompatibilityReplay() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("one output TSV path required");
        var records = new ArrayList<String>();
        records.add("case\tstage\tmodels\tportable_seeds\tpredictions\tnonfinite\tsha256");
        for (int kind = 0; kind < 8; kind++) {
            double[][] x = observations(kind);
            double[] y = targets(x, kind);
            var power = PowerProductSearch.fit(x, y);
            var elementary = PowerProductSearch.fitElementary(x, y);
            var simple = PowerProductSearch.fitSimplePowers(x, y);
            var forward = ForwardEquationSearch.fit(x, y, 1e-12, 10, 3);
            var outer = OuterFunctionSearch.fit(x, y, new EquationSearchOptions.ForwardSearch(10, 1e-12));
            capture(records, kind, "power", power);
            capture(records, kind, "elementary", elementary);
            capture(records, kind, "simple", simple);
            capture(records, kind, "forward", forward.path());
            capture(records, kind, "beam", forward.alternatives().stream().map(ForwardEquationSearch.Stage::model).toList());
            capture(records, kind, "outer", outer);
            capture(records, kind, "coupled", CoupledTermSearch.fit(x, y));
            capture(records, kind, "rational", SparseRationalSearch.fit(x, y));
            var sources = new ArrayList<>(power);
            sources.addAll(elementary);
            sources.addAll(outer);
            capture(records, kind, "residual", ResidualEquationSearch.fit(x, y, sources, null));
            captureRanked(records, kind, ScientificEquationSearch.discoverWithOptions(x, y, EquationSearchOptions.broadSearch()));
        }
        Files.writeString(Path.of(args[0]), String.join("\n", records) + "\n", StandardCharsets.UTF_8);
    }

    static double[][] observations(int kind) {
        var random = new SplittableRandom(910512L + kind);
        double[][] x = new double[96][2];
        for (double[] row : x) for (int j = 0; j < row.length; j++) {
            row[j] = kind == 0 ? random.nextDouble(0.3, 3) : random.nextDouble(-3, 3);
        }
        return x;
    }

    static double[] targets(double[][] x, int kind) {
        var random = new SplittableRandom(18731L + kind);
        return Arrays.stream(x).mapToDouble(row -> {
            double a = row[0], b = row[1];
            return switch (kind) {
                case 0 -> 1.3 * a / Math.sqrt(b);
                case 1 -> -Math.exp(0.7 * a - 0.3 * b);
                case 2 -> (a + 2 * b / 3) / (1 + b * b);
                case 3 -> -2 * Math.sqrt((4 + b) / (1 + a * a));
                case 4 -> 0.4 + 1.3 * Math.cbrt(Math.abs(a)) - 0.5 * b * Math.log1p(Math.abs(a)) + 0.2 * Math.exp(-Math.abs(b));
                case 5 -> Math.exp(a) / (1 + b * b) + 0.3 * Math.sin(a / b);
                case 6 -> 0;
                default -> random.nextDouble(-1, 1);
            };
        }).toArray();
    }

    static double[][] probes() {
        var random = new SplittableRandom(71839);
        var values = new ArrayList<double[]>();
        for (int i = 0; i < 32; i++) values.add(new double[] {random.nextDouble(-10, 10), random.nextDouble(-10, 10)});
        for (double special : new double[] {0, -0.0, Double.MIN_VALUE, -Double.MIN_VALUE,
                Double.MIN_NORMAL, -Double.MIN_NORMAL, 1, -1, 1e-200, -1e-200, 1e200, -1e200,
                Double.MAX_VALUE, -Double.MAX_VALUE, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN}) {
            values.add(new double[] {special, special});
            values.add(new double[] {special, 1});
            values.add(new double[] {1, special});
        }
        return values.toArray(double[][]::new);
    }

    private static void capture(List<String> rows, int kind, String stage, List<EquationModel> models) {
        var fingerprint = new Fingerprint();
        double[][] probes = probes();
        for (var model : models) fingerprint.model(model, probes);
        rows.add(fingerprint.row(kind, stage));
    }

    private static void captureRanked(List<String> rows, int kind, EquationSearchResult result) {
        var fingerprint = new Fingerprint();
        fingerprint.add(result.fitRows() + ":" + result.interiorValidationRows() + ":" + result.edgeValidationRows());
        double[][] probes = probes();
        for (var ranked : result.ranked()) {
            fingerprint.number(ranked.interiorNmse());
            fingerprint.number(ranked.edgeNmse());
            fingerprint.number(ranked.selectionScore());
            fingerprint.number(ranked.interiorRelativeTailError());
            fingerprint.number(ranked.edgeRelativeTailError());
            fingerprint.model(ranked.model(), probes);
        }
        fingerprint.add(result.best().map(r -> r.model().expression()).orElse("missing"));
        fingerprint.add(result.parsimonious().map(r -> r.model().expression()).orElse("missing"));
        fingerprint.add(result.validatedSimpleConstants().map(r -> r.model().expression()).orElse("missing"));
        rows.add(fingerprint.row(kind, "broad"));
    }

    private static final class Fingerprint {
        private final MessageDigest digest = digest();
        private int models;
        private int portable;
        private int predictions;
        private int nonfinite;

        private static MessageDigest digest() {
            try { return MessageDigest.getInstance("SHA-256"); }
            catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
        }

        void add(String value) {
            digest.update(value.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) '\n');
        }

        void number(double value) { add(Long.toHexString(Double.doubleToLongBits(value))); }

        void model(EquationModel model, double[][] probes) {
            models++;
            add(model.family());
            add(model.expression());
            add(model.complexity() + ":" + model.fittedParameterCount());
            add(Boolean.toString(model.formula().isPresent()));
            var tree = model.archiveFormula().flatMap(ScientificFormula::portableTree);
            if (tree.isPresent()) { portable++; add(tree.orElseThrow().toString()); }
            else add("opaque");
            for (double[] row : probes) {
                double value = model.predict(row);
                predictions++;
                if (!Double.isFinite(value)) nonfinite++;
                number(value);
            }
        }

        String row(int kind, String stage) {
            return kind + "\t" + stage + "\t" + models + "\t" + portable + "\t" + predictions + "\t"
                    + nonfinite + "\t" + HexFormat.of().formatHex(digest.digest());
        }
    }
}
