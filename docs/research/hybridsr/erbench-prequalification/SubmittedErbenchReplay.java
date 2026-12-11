package de.regelsuche.sdk.discovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Research-only bridge compiled against the unchanged submitted b5b450a source.
 * Archival and numeric accounting follow AdaptiveErbenchStudy. No new solver is implemented.
 */
public final class SubmittedErbenchReplay {
    private static final ObjectMapper JSON = new ObjectMapper();
    private record Data(double[][] x, double[] y) {}
    private SubmittedErbenchReplay() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 3 || !List.of("fit", "native").contains(args[0])) throw new IllegalArgumentException("mode arm directory");
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        System.out.println("ERBENCH\tREADY");
        for (String line; (line = input.readLine()) != null;) {
            try {
                var result = args[0].equals("fit") ? fit(Path.of(args[2]), Path.of(line)) : replay(Path.of(args[2]), line);
                System.out.println("ERBENCH\t" + JSON.writeValueAsString(result));
            } catch (RuntimeException | IOException error) {
                System.out.println("ERBENCH\t" + JSON.writeValueAsString(Map.of("status", "error", "diagnostic", error.toString())));
            }
        }
    }

    private static Map<String, Object> fit(Path output, Path input) throws IOException {
        var train = matrix(input);
        long start = System.nanoTime();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(),
                EquationSearchOptions.broadSearch().withJointCoordinatePairs());
        var chosen = result.parsimonious().or(result::best);
        String id = input.getFileName().toString().replaceFirst("\\.bin$", "");
        Files.createDirectories(output.resolve("portfolio"));
        Files.createDirectories(output.resolve("trace"));
        int selected = 0;
        try (var writer = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(
                output.resolve("portfolio/" + id + ".tsv.gz"), StandardOpenOption.CREATE_NEW)), StandardCharsets.UTF_8))) {
            writer.write("family\texpression\tselected\tcomplexity\tparameters\tinterior_nmse\tedge_nmse\ttrain_prediction_sha256\tnative_status\ttree\n");
            int rank = 0;
            for (var candidate : result.ranked()) {
                rank++;
                boolean selectedCandidate = candidate == chosen.orElse(null);
                if (selectedCandidate) selected = rank;
                writer.write(row(candidate, selectedCandidate, train));
                writer.newLine();
            }
        }
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("status", chosen.isPresent() ? "ok" : "abstain");
        metadata.put("expression", chosen.map(c -> expression(c.model())).orElse(""));
        metadata.put("selected_rank", selected);
        metadata.put("ranked", result.ranked().size());
        metadata.put("complexity", chosen.map(c -> c.model().complexity()).orElse(0));
        metadata.put("parameters", chosen.map(c -> c.model().fittedParameterCount()).orElse(0));
        metadata.put("nonportable_candidates", result.ranked().size());
        metadata.put("termination", "UNINSTRUMENTED_HISTORICAL");
        metadata.put("fallback", "none");
        metadata.put("fit_export_nanos", System.nanoTime() - start);
        var trace = new LinkedHashMap<String, Object>(metadata);
        trace.put("id", id);
        trace.put("solver", "submitted-joint");
        trace.put("training_sha256", digest(Files.readAllBytes(input)));
        trace.put("algorithmic_work", "unavailable_in_submitted_source");
        Files.writeString(output.resolve("trace/" + id + ".json"), JSON.writeValueAsString(trace) + "\n", StandardOpenOption.CREATE_NEW);
        return metadata;
    }

    private static Map<String, Object> replay(Path work, String id) throws IOException {
        if (!id.matches("[0-9a-f]{24}")) throw new IllegalArgumentException("invalid ID");
        Path portfolio = work.resolve("submitted-joint/portfolio/" + id + ".tsv.gz");
        if (!Files.isRegularFile(portfolio)) return Map.of("status", "ok", "unavailable_candidates", 0, "unavailable_selected", 0);
        var train = matrix(work.resolve("panel/train/" + id + ".bin"));
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(),
                EquationSearchOptions.broadSearch().withJointCoordinatePairs());
        var selected = result.parsimonious().or(result::best);
        // Check the entire frozen ranking and prediction fingerprints before opening external data.
        verifyPortfolio(portfolio, result.ranked(), selected.orElse(null), train);
        var external = matrix(work.resolve("panel/scoring/" + id + ".bin"));
        double[] sorted = train.y().clone();
        Arrays.sort(sorted);
        double median = sorted[(sorted.length - 1) / 2] * .5 + sorted[sorted.length / 2] * .5;
        double scale = 1e-12;
        for (double y : train.y()) scale = Math.max(scale, Math.abs(y - median));
        boolean half = !Double.isFinite(scale);
        if (half) {
            scale = 5e-13;
            for (double y : train.y()) scale = Math.max(scale, Math.abs(y * .5 - median * .5));
        }
        Path output = work.resolve("native/submitted-joint");
        Files.createDirectories(output);
        double[] chosen = new double[external.y().length];
        Arrays.fill(chosen, Double.NaN);
        try (var writer = Files.newBufferedWriter(output.resolve(id + ".tsv"), StandardOpenOption.CREATE_NEW)) {
            writer.write("rank\tstatus\tstrict\tnonfinite\tscaled_rmse\tsource\n");
            int rank = 0;
            for (var candidate : result.ranked()) {
                rank++;
                writer.write(scoreCandidate(rank, candidate, candidate == selected.orElse(null), external, scale, half, chosen));
            }
        }
        try (var stream = new DataOutputStream(Files.newOutputStream(output.resolve(id + ".selected.bin"), StandardOpenOption.CREATE_NEW))) {
            stream.writeInt(chosen.length);
            for (double value : chosen) stream.writeDouble(value);
        }
        return Map.of("status", "ok", "unavailable_candidates", 0, "unavailable_selected", 0);
    }

    private static void verifyPortfolio(Path portfolio, List<RankedEquation> ranked, RankedEquation selected, Data train) throws IOException {
        try (var reader = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(portfolio)), StandardCharsets.UTF_8))) {
            reader.readLine();
            for (var candidate : ranked) {
                if (!row(candidate, candidate == selected, train).equals(reader.readLine())) {
                    throw new IllegalArgumentException("historical native replay differs from frozen portfolio");
                }
            }
            if (reader.readLine() != null) throw new IllegalArgumentException("historical ranking length changed");
        }
    }

    private static String scoreCandidate(int rank, RankedEquation candidate, boolean selected, Data external,
                                         double scale, boolean half, double[] chosen) {
        boolean strict = true;
        int nonfinite = 0;
        double errorScale = 0, sumSquares = 1;
        for (int i = 0; i < external.y().length; i++) {
            double value = predict(candidate.model(), external.x()[i]);
            if (selected) chosen[i] = value;
            if (!Double.isFinite(value)) { nonfinite++; strict = false; continue; }
            double target = external.y()[i], difference = value - target;
            strict &= Math.abs(difference) <= 1e-8 + 1e-6 * Math.abs(target);
            double residual = half ? Math.abs(Double.isFinite(difference) ? (difference / scale) * .5
                    : (value * .5 - target * .5) / scale)
                    : Math.abs(Double.isFinite(difference) ? difference / scale : value / scale - target / scale);
            if (residual != 0) {
                if (errorScale < residual) { sumSquares = 1 + sumSquares * Math.pow(errorScale / residual, 2); errorScale = residual; }
                else sumSquares += Math.pow(residual / errorScale, 2);
            }
        }
        double rmse = nonfinite == 0 ? errorScale * Math.sqrt(sumSquares / external.y().length) : Double.POSITIVE_INFINITY;
        if (!Double.isFinite(rmse)) rmse = Double.POSITIVE_INFINITY;
        return rank + "\tok\t" + (strict ? "1" : "0") + "\t" + nonfinite + "\t" + rmse + "\thistorical_training_replay\n";
    }

    private static String row(RankedEquation candidate, boolean selected, Data train) {
        var model = candidate.model();
        var bits = ByteBuffer.allocate(train.y().length * 8);
        for (double[] x : train.x()) bits.putLong(Double.doubleToRawLongBits(predict(model, x)));
        return String.join("\t", model.family(), expression(model), selected ? "1" : "0", Integer.toString(model.complexity()),
                Integer.toString(model.fittedParameterCount()), Double.toString(candidate.interiorNmse()),
                Double.toString(candidate.edgeNmse()), digest(bits.array()), "opaque_historical", "");
    }

    private static double predict(EquationModel model, double[] x) {
        try { return model.predict(x); }
        catch (ArithmeticException invalid) { return Double.NaN; }
    }
    private static String expression(EquationModel model) {
        return model.expression().replaceAll("\\bx([0-9]+)\\b", "x_$1").replace("^", "**")
                .replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1");
    }
    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static Data matrix(Path path) throws IOException {
        try (var input = new DataInputStream(Files.newInputStream(path))) {
            int n = input.readInt(), d = input.readInt();
            if (n < 1 || n > 1_000_000 || d < 1 || d > 64 || Files.size(path) != 8L + 8L * n * (d + 1L)) throw new IllegalArgumentException("invalid matrix");
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) { for (int j = 0; j < d; j++) x[i][j] = input.readDouble(); y[i] = input.readDouble(); }
            return new Data(x, y);
        }
    }
}
