package de.regelsuche.sdk.discovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/** One training-only fit, frozen selection, then native prediction on target-free inputs. */
public final class StableSelectionStudy {
    private static final ObjectMapper JSON = new ObjectMapper();
    private record Data(double[][] x, double[] y) {}

    private StableSelectionStudy() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 3 || !List.of("translated", "translated-stable", "underflow", "underflow-stable").contains(args[0])) {
            throw new IllegalArgumentException("ARM TRAINING_MATRIX NEW_OUTPUT_DIRECTORY");
        }
        var commands = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        System.out.println("STABILITY\tREADY");
        if (!"FIT".equals(commands.readLine())) throw new IllegalArgumentException("expected FIT");
        Path training = Path.of(args[1]), output = Path.of(args[2]);
        Files.createDirectories(output);
        var data = training(training);
        var options = translatedOptions();
        if (args[0].endsWith("-stable")) options = options.withStableFormulaCandidates();
        long start = System.nanoTime();
        var run = RegelsucheDiscovery.discoverConfiguredEquations(data.x(), data.y(), options,
                EquationProviderConfiguration.none());
        var result = run.result();
        var selected = result.parsimonious().or(result::best).orElse(null);
        long fitNanos = System.nanoTime() - start;
        int selectedRank = 0, stableCount = 0;
        var ranked = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < result.ranked().size(); i++) {
            var candidate = result.ranked().get(i);
            boolean chosen = candidate == selected;
            if (chosen) selectedRank = i + 1;
            if (candidate.model().family().startsWith("stable_")) stableCount++;
            ranked.add(metadata(candidate, i + 1, chosen, data.x()));
        }
        writeGzip(output.resolve("ranked.json.gz"), ranked);
        var frozen = new LinkedHashMap<String, Object>();
        frozen.put("arm", args[0]);
        frozen.put("status", selected == null ? "abstain" : "ok");
        frozen.put("training_sha256", digest(Files.readAllBytes(training)));
        frozen.put("fit_nanos", fitNanos);
        frozen.put("fit_and_freeze_nanos", System.nanoTime() - start);
        frozen.put("ranked", ranked.size());
        frozen.put("stable_ranked", stableCount);
        frozen.put("fit_rows", result.fitRows());
        frozen.put("interior_rows", result.interiorValidationRows());
        frozen.put("edge_rows", result.edgeValidationRows());
        frozen.put("selected", selected == null ? null : ranked.get(selectedRank - 1));
        frozen.put("termination", result.diagnostics().termination().name());
        Files.writeString(output.resolve("selection.json"), JSON.writeValueAsString(frozen) + "\n",
                StandardOpenOption.CREATE_NEW);
        // No external input or target has been opened before this durable selection record.
        System.out.println("STABILITY\tFIT_FROZEN");
        String externalPath = commands.readLine();
        if (externalPath == null) throw new IllegalArgumentException("expected target-free input matrix");
        double[][] external = inputs(Path.of(externalPath), data.x()[0].length);
        var predictions = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < result.ranked().size(); i++) {
            var candidate = result.ranked().get(i);
            boolean chosen = candidate == selected;
            if (!chosen && !candidate.model().family().startsWith("stable_")) continue;
            var row = new LinkedHashMap<String, Object>();
            row.put("rank", i + 1);
            row.put("selected", chosen);
            row.put("family", candidate.model().family());
            row.put("expression", expression(candidate.model()));
            double[] values = new double[external.length];
            for (int j = 0; j < values.length; j++) values[j] = predict(candidate.model(), external[j]);
            row.put("values", values);
            predictions.add(row);
        }
        writeGzip(output.resolve("predictions.json.gz"), predictions);
        System.out.println("STABILITY\tPREDICTED");
    }

    private static EquationSearchOptions translatedOptions() {
        return EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses();
    }

    private static Map<String, Object> metadata(RankedEquation candidate, int rank, boolean selected,
                                                double[][] training) throws Exception {
        var model = candidate.model();
        var row = new LinkedHashMap<String, Object>();
        row.put("rank", rank);
        row.put("selected", selected);
        row.put("family", model.family());
        row.put("expression", expression(model));
        row.put("complexity", model.complexity());
        row.put("parameters", model.fittedParameterCount());
        row.put("interior_nmse", candidate.interiorNmse());
        row.put("edge_nmse", candidate.edgeNmse());
        row.put("selection_score", candidate.selectionScore());
        var bytes = ByteBuffer.allocate(8 * training.length);
        for (double[] input : training) bytes.putLong(Double.doubleToRawLongBits(predict(model, input)));
        row.put("training_prediction_sha256", digest(bytes.array()));
        return row;
    }

    private static double predict(EquationModel model, double[] row) {
        try { return model.predict(row); }
        catch (ArithmeticException invalid) { return Double.NaN; }
    }

    private static Data training(Path path) throws Exception {
        try (var in = new DataInputStream(Files.newInputStream(path))) {
            int n = in.readInt(), d = in.readInt();
            if (n < 1 || n > 1_000_000 || d < 1 || d > 64 || Files.size(path) != 8L + 8L*n*(d+1L)) {
                throw new IllegalArgumentException("invalid training matrix");
            }
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < d; j++) x[i][j] = in.readDouble();
                y[i] = in.readDouble();
            }
            return new Data(x, y);
        }
    }

    private static double[][] inputs(Path path, int expectedWidth) throws Exception {
        try (var in = new DataInputStream(Files.newInputStream(path))) {
            int n = in.readInt(), d = in.readInt();
            if (n < 1 || n > 1_000_000 || d != expectedWidth || Files.size(path) != 8L + 8L*n*d) {
                throw new IllegalArgumentException("expected target-free input matrix");
            }
            double[][] rows = new double[n][d];
            for (int i = 0; i < n; i++) for (int j = 0; j < d; j++) rows[i][j] = in.readDouble();
            return rows;
        }
    }

    private static String expression(EquationModel model) {
        return model.expression().replaceAll("\\bx([0-9]+)\\b", "x_$1").replace("^", "**")
                .replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1");
    }

    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static void writeGzip(Path path, Object value) throws Exception {
        try (var gzip = new GZIPOutputStream(Files.newOutputStream(path, StandardOpenOption.CREATE_NEW))) {
            JSON.writeValue(gzip, value);
        }
    }
}
