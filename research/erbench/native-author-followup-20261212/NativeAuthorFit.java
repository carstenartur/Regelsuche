package de.regelsuche.sdk.discovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificExpressionExport;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.zip.GZIPOutputStream;

/** A training-only, single-attempt SDK call; external observations are never arguments. */
public final class NativeAuthorFit {
    private NativeAuthorFit() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("TRAINING_MATRIX OUTPUT_DIRECTORY");
        var training = Path.of(args[0]);
        var output = Path.of(args[1]);
        if (!training.getFileName().toString().matches("[0-9a-f]{24}\\.bin")) {
            throw new IllegalArgumentException("anonymous training matrix required");
        }
        double[][] x;
        double[] y;
        try (var input = new DataInputStream(Files.newInputStream(training))) {
            int rows = input.readInt(), columns = input.readInt();
            if (rows < 8 || rows > 1_000_000 || columns < 1 || columns > 64
                    || Files.size(training) != 8L + 8L * rows * (columns + 1)) {
                throw new IllegalArgumentException("invalid training matrix");
            }
            x = new double[rows][columns];
            y = new double[rows];
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < columns; j++) x[i][j] = input.readDouble();
                y[i] = input.readDouble();
            }
        }
        // Exactly the original translated arm, including diagnostics; no new provider or seed.
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses();
        long start = System.nanoTime();
        var run = RegelsucheDiscovery.discoverConfiguredEquations(x, y,
                new EquationSearchConfiguration(options, EquationProviderConfiguration.none()));
        var result = run.result();
        var selected = result.parsimonious().or(result::best);
        Files.createDirectories(output);
        var portfolio = new ArrayList<Map<String, Object>>();
        int selectedRank = 0;
        for (int i = 0; i < result.ranked().size(); i++) {
            var candidate = result.ranked().get(i);
            var model = candidate.model();
            var row = new LinkedHashMap<String, Object>();
            boolean chosen = candidate == selected.orElse(null);
            if (chosen) selectedRank = i + 1;
            row.put("rank", i + 1);
            row.put("family", model.family());
            row.put("expression", model.expression());
            row.put("selected", chosen);
            row.put("complexity", model.complexity());
            row.put("parameters", model.fittedParameterCount());
            row.put("interior_nmse", Double.toString(candidate.interiorNmse()));
            row.put("edge_nmse", Double.toString(candidate.edgeNmse()));
            row.put("training_prediction_sha256", digest(predictions(model::predict, x)));
            portfolio.add(row);
        }
        var json = new ObjectMapper();
        try (var gzip = new GZIPOutputStream(Files.newOutputStream(output.resolve("portfolio.json.gz"),
                StandardOpenOption.CREATE_NEW))) {
            gzip.write(json.writeValueAsBytes(portfolio));
        }
        var report = new LinkedHashMap<String, Object>();
        report.put("status", selected.isPresent() ? "ok" : "abstain");
        report.put("selected_rank", selectedRank);
        report.put("ranked", portfolio.size());
        report.put("profile", "translated");
        report.put("selection", "parsimonious().or(best)");
        report.put("provider", "none");
        report.put("training_sha256", digest(Files.readAllBytes(training)));
        report.put("training_rows", x.length);
        report.put("columns", x[0].length);
        report.put("termination", result.diagnostics().termination().name());
        report.put("configuration", run.evidence().configuration().orElseGet(
                EquationProviderConfiguration.none()::canonical));
        if (selected.isPresent()) {
            var model = selected.orElseThrow().model();
            byte[] nativeTraining = predictions(model::predict, x);
            Files.write(output.resolve("training-native.bin"), nativeTraining, StandardOpenOption.CREATE_NEW);
            report.put("expression", model.expression());
            report.put("family", model.family());
            report.put("complexity", model.complexity());
            report.put("parameters", model.fittedParameterCount());
            report.put("training_prediction_sha256", digest(nativeTraining));
            var program = model.nativeProgram();
            var projection = program.map(ScientificNativeProgram::expressionExport)
                    .orElseGet(() -> ScientificExpressionExport.inspect(model));
            report.put("native_status", program.isPresent() ? "available" : "unavailable");
            report.put("native_limitations", projection.limitations().stream().map(Enum::name).sorted().toList());
            projection.orderedFormula().ifPresent(formula -> report.put("ordered_formula", formula.expression()));
            if (program.isPresent()) {
                byte[] encoded = RegelsucheDiscovery.encodeNativeProgram(program.orElseThrow(), x[0].length);
                var decoded = RegelsucheDiscovery.decodeNativeProgram(encoded);
                byte[] restored = predictions(decoded.program(), x);
                Files.write(output.resolve("predictor.rnp"), encoded, StandardOpenOption.CREATE_NEW);
                Files.write(output.resolve("training-replay.bin"), restored, StandardOpenOption.CREATE_NEW);
                report.put("native_semantics", ScientificNativeProgram.SEMANTICS);
                report.put("native_program_sha256", digest(encoded));
                report.put("replayed_training_prediction_sha256", digest(restored));
                report.put("training_transport_equal", java.util.Arrays.equals(nativeTraining, restored));
                if (!java.util.Arrays.equals(nativeTraining, restored)) report.put("status", "native_training_mismatch");
            }
        }
        report.put("fit_export_nanos", System.nanoTime() - start);
        Files.writeString(output.resolve("fit.json"), json.writeValueAsString(report) + "\n",
                StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }

    private static byte[] predictions(ToDoubleFunction<double[]> function, double[][] x) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(x.length);
            for (double[] row : x) out.writeLong(Double.doubleToLongBits(function.applyAsDouble(row)));
        }
        return bytes.toByteArray();
    }

    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
