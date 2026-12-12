package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.scientific.EquationSearchConfiguration;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.math.algorithms.scientific.BidirectionalEquationCandidates;
import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.BufferedWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToDoubleFunction;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Training-only worker and a separate native replay of already frozen predictors. */
public final class AdaptiveErbenchStudy {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final CompiledAstReplayCodec TREES = new CompiledAstReplayCodec();
    private static final List<String> ARMS = List.of("joint", "shared", "integrated-1", "integrated-5", "integrated-45",
            "translated", "forward", "bidirectional");
    record Data(double[][] x, double[] y) {}
    private record Archived(int rank, String family, String expression, boolean selected, int complexity,
                            int parameters, String fingerprint, String nativeStatus, String tree) {}
    private record Reconstructed(ToDoubleFunction<double[]> function, String source) {}
    private record FrozenPortfolios(Map<String, List<Archived>> archives,
                                    Map<String, List<ToDoubleFunction<double[]>>> predictors,
                                    Map<String, List<String>> sources) {}
    record NativePrediction(double[] values, boolean strict, int nonfinite, double rmse) {}
    record ResponseScale(double magnitude, boolean halfMagnitude) {
        double absoluteResidual(double value, double target) {
            double difference = value - target;
            if (!halfMagnitude) {
                return Math.abs(Double.isFinite(difference) ? difference / magnitude
                        : value / magnitude - target / magnitude);
            }
            return Math.abs(Double.isFinite(difference) ? (difference / magnitude) * 0.5
                    : (value * 0.5 - target * 0.5) / magnitude);
        }
    }

    private AdaptiveErbenchStudy() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 3 || !List.of("fit", "native").contains(args[0])) {
            throw new IllegalArgumentException("fit ARM EVIDENCE_DIRECTORY or native unused WORK_DIRECTORY");
        }
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        System.out.println("ERBENCH\tREADY");
        for (String line; (line = input.readLine()) != null;) {
            try {
                Map<String, Object> output = args[0].equals("fit")
                        ? fit(args[1], Path.of(args[2]), Path.of(line))
                        : nativePredictions(Path.of(args[2]), line, args[1]);
                System.out.println("ERBENCH\t" + JSON.writeValueAsString(output));
            } catch (RuntimeException | IOException invalid) {
                System.out.println("ERBENCH\t" + JSON.writeValueAsString(Map.of(
                        "status", "error", "diagnostic", invalid.getClass().getSimpleName() + ": " + invalid.getMessage())));
            }
        }
    }

    static Map<String, Object> fit(String arm, Path output, Path input) throws IOException {
        Data data = matrix(input);
        String id = input.getFileName().toString().replaceFirst("\\.bin$", "");
        long start = System.nanoTime();
        var configuration = configuration(arm);
        var run = RegelsucheDiscovery.discoverConfiguredEquations(data.x(), data.y(), new EquationSearchConfiguration(options(arm), configuration));
        var result = run.result();
        var selected = result.parsimonious().or(result::best);
        var portfolio = output.resolve("portfolio/" + id + ".tsv.gz");
        var trace = output.resolve("trace/" + id + ".json");
        Files.createDirectories(portfolio.getParent());
        Files.createDirectories(trace.getParent());
        int selectedRank = 0, missingNative = 0;
        try (var rows = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(
                Files.newOutputStream(portfolio, StandardOpenOption.CREATE_NEW)), StandardCharsets.UTF_8))) {
            rows.write("family\texpression\tselected\tcomplexity\tparameters\tinterior_nmse\tedge_nmse\ttrain_prediction_sha256\tnative_status\ttree\n");
            int rank = 0;
            for (var candidate : result.ranked()) {
                rank++;
                var model = candidate.model();
                boolean chosen = candidate == selected.orElse(null);
                if (chosen) selectedRank = rank;
                String fingerprint = fingerprint(model::predict, data.x());
                String tree = "", nativeStatus = "opaque";
                var portable = model.archiveFormula().flatMap(ScientificFormula::portableTree);
                if (portable.isPresent()) {
                    try {
                        var reconstructed = ScientificFormula.fromPortableTree(portable.get(), data.x()[0].length);
                        if (!fingerprint.equals(fingerprint(reconstructed, data.x()))) {
                            nativeStatus = "tree_training_mismatch";
                        } else {
                            tree = TREES.encodeExpression(portable.get());
                            nativeStatus = "portable";
                        }
                    } catch (IllegalArgumentException unavailable) {
                        nativeStatus = "tree_archive_limit";
                    }
                }
                if (!nativeStatus.equals("portable")) missingNative++;
                rows.write(String.join("\t", model.family(), expression(model), chosen ? "1" : "0",
                        Integer.toString(model.complexity()), Integer.toString(model.fittedParameterCount()),
                        Double.toString(candidate.interiorNmse()), Double.toString(candidate.edgeNmse()),
                        fingerprint, nativeStatus, tree));
                rows.newLine();
            }
        }
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("status", selected.isPresent() ? "ok" : "abstain");
        metadata.put("expression", selected.map(r -> expression(r.model())).orElse(""));
        metadata.put("selected_rank", selectedRank);
        metadata.put("ranked", result.ranked().size());
        metadata.put("complexity", selected.map(r -> r.model().complexity()).orElse(0));
        metadata.put("parameters", selected.map(r -> r.model().fittedParameterCount()).orElse(0));
        metadata.put("nonportable_candidates", missingNative);
        metadata.put("fallback", "none");
        metadata.put("termination", result.diagnostics().termination().name());
        metadata.put("fit_export_nanos", System.nanoTime() - start);
        var diagnostic = new LinkedHashMap<String, Object>(metadata);
        diagnostic.put("id", id);
        diagnostic.put("solver", arm);
        diagnostic.put("training_sha256", digest(Files.readAllBytes(input)));
        diagnostic.put("diagnostics", result.diagnostics());
        diagnostic.put("configuration", run.evidence().configuration().orElseGet(configuration::canonical));
        diagnostic.put("stages", run.evidence().stages());
        diagnostic.put("generations", run.evidence().generations());
        diagnostic.put("optional_work", run.evidence().optionalWork().orElse(null));
        diagnostic.put("interior_nmse", selected.map(RankedEquation::interiorNmse).orElse(Double.NaN));
        diagnostic.put("edge_nmse", selected.map(RankedEquation::edgeNmse).orElse(Double.NaN));
        Files.writeString(trace, JSON.writeValueAsString(diagnostic) + "\n", StandardOpenOption.CREATE_NEW);
        return metadata;
    }

    static EquationSearchOptions options(String arm) {
        var joint = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics();
        if (arm.equals("joint")) return joint;
        var shared = joint.withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions();
        if (arm.equals("shared")) return shared;
        if (List.of("translated", "forward", "bidirectional").contains(arm)) return shared.withTranslatedResponses();
        var budget = switch (arm) {
            case "integrated-1" -> new EquationSearchBudget(1000, 64, 128, 2);
            case "integrated-5" -> new EquationSearchBudget(5000, 256, 256, 3);
            case "integrated-45" -> new EquationSearchBudget(45000, 1024, 512, 3);
            default -> throw new IllegalArgumentException("unknown study arm");
        };
        return shared.withAdaptiveSearch(budget).withStableFormulaCandidates();
    }

    private static EquationProviderConfiguration configuration(String arm) {
        if (!List.of("forward", "bidirectional").contains(arm)) return EquationProviderConfiguration.none();
        var configuration = EquationProviderConfiguration.bidirectional();
        if (arm.equals("bidirectional")) return configuration;
        var limits = configuration.limits();
        return new EquationProviderConfiguration(configuration.provider(), new BidirectionalEquationCandidates.Limits(
                limits.maxRows(), limits.maxForward(), limits.maxBackward(), 0, limits.maxMatches(), limits.maxProposals(),
                limits.maxEvaluations()), configuration.budget());
    }

    static Map<String, Object> nativePredictions(Path work, String id, String arm) throws IOException {
        if (!id.matches("[0-9a-f]{24}")) throw new IllegalArgumentException("invalid anonymous ID");
        if (!arm.equals("unused") && !ARMS.contains(arm)) throw new IllegalArgumentException("unknown native study arm");
        Data train = matrix(work.resolve("panel/train/" + id + ".bin"));
        var frozen = reconstructPortfolios(work, id, train, arm.equals("unused") ? ARMS : List.of(arm));
        // Opening external observations is deliberately after all reconstruction and all baseline fits.
        Data external = matrix(work.resolve("panel/scoring/" + id + ".bin"));
        ResponseScale scale = responseScale(train.y());
        return writeNativePredictions(work, id, frozen, external, scale);
    }

    private static FrozenPortfolios reconstructPortfolios(Path work, String id, Data train, List<String> arms) throws IOException {
        var archives = new LinkedHashMap<String, List<Archived>>();
        var predictors = new LinkedHashMap<String, List<ToDoubleFunction<double[]>>>();
        var sources = new LinkedHashMap<String, List<String>>();
        var baselineCache = new HashMap<String, Map<String, EquationModel>>();
        // Reconstruct from frozen data and, if necessary, training alone. No external file is read here.
        for (String arm : arms) {
            Path file = work.resolve(arm + "/portfolio/" + id + ".tsv.gz");
            if (!Files.isRegularFile(file)) continue; // Failed fits have no usable portfolio.
            List<Archived> rows = archive(file);
            archives.put(arm, rows);
            var functions = new ArrayList<ToDoubleFunction<double[]>>();
            var origins = new ArrayList<String>();
            for (var row : rows) {
                var reconstructed = reconstructPredictor(arm, row, train, baselineCache);
                functions.add(reconstructed.function());
                origins.add(reconstructed.source());
            }
            predictors.put(arm, functions);
            sources.put(arm, origins);
        }
        return new FrozenPortfolios(archives, predictors, sources);
    }

    private static Reconstructed reconstructPredictor(String arm, Archived row, Data train,
                                                      Map<String, Map<String, EquationModel>> baselineCache) {
        ToDoubleFunction<double[]> function = null;
        String origin = "unavailable";
        if (row.nativeStatus().equals("portable")) {
            function = ScientificFormula.fromPortableTree(TREES.decodeExpression(row.tree()), train.x()[0].length);
            if (!fingerprint(function, train.x()).equals(row.fingerprint())) {
                throw new IllegalArgumentException("frozen portable tree changed its training predictions");
            }
            origin = "portable";
        } else {
            String baseline = arm.equals("joint") ? "joint" :
                    List.of("translated", "forward", "bidirectional").contains(arm) ? "translated" : "shared";
            var candidates = baselineCache.computeIfAbsent(baseline, unused -> baselineCandidates(train, baseline));
            var matching = candidates.get(signature(row.family(), row.expression(), row.complexity(), row.parameters(), row.fingerprint()));
            if (matching != null) {
                function = matching::predict;
                origin = "opaque_baseline_replay";
            }
        }
        return new Reconstructed(function, origin);
    }

    private static Map<String, EquationModel> baselineCandidates(Data train, String baseline) {
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(train.x(), train.y(), options(baseline));
        var map = new HashMap<String, EquationModel>();
        for (var candidate : result.ranked()) {
            var model = candidate.model();
            map.put(signature(model.family(), expression(model), model.complexity(), model.fittedParameterCount(),
                    fingerprint(model::predict, train.x())), model);
        }
        return map;
    }

    private static Map<String, Object> writeNativePredictions(Path work, String id, FrozenPortfolios frozen,
                                                            Data external, ResponseScale scale) throws IOException {
        int unavailable = 0, selectedUnavailable = 0;
        for (String arm : frozen.archives().keySet()) {
            var rows = frozen.archives().get(arm);
            Path output = work.resolve("native/" + arm);
            Files.createDirectories(output);
            double[] chosen = new double[external.y().length];
            Arrays.fill(chosen, Double.NaN);
            boolean hasChoice = false;
            try (var summary = Files.newBufferedWriter(output.resolve(id + ".tsv"), StandardOpenOption.CREATE_NEW)) {
                summary.write("rank\tstatus\tstrict\tnonfinite\tscaled_rmse\tsource\n");
                for (int i = 0; i < rows.size(); i++) {
                    var row = rows.get(i);
                    var predictor = frozen.predictors().get(arm).get(i);
                    var prediction = predictNative(predictor, external, scale);
                    if (predictor == null) unavailable++;
                    if (row.selected()) {
                        chosen = prediction.values();
                        hasChoice = true;
                        if (predictor == null) selectedUnavailable++;
                    }
                    summary.write(String.join("\t", Integer.toString(row.rank()), predictor == null ? "unavailable" : "ok",
                            prediction.strict() ? "1" : "0", Integer.toString(prediction.nonfinite()), Double.toString(prediction.rmse()),
                            frozen.sources().get(arm).get(i)) + "\n");
                }
            }
            try (var values = new DataOutputStream(Files.newOutputStream(output.resolve(id + ".selected.bin"), StandardOpenOption.CREATE_NEW))) {
                values.writeInt(chosen.length);
                for (double value : chosen) values.writeDouble(value);
            }
            if (!hasChoice && !rows.isEmpty()) throw new IllegalArgumentException("frozen portfolio lacks a selected candidate");
        }
        return Map.of("status", "ok", "id", id, "unavailable_candidates", unavailable,
                "unavailable_selected", selectedUnavailable, "arms", frozen.archives().size());
    }

    static NativePrediction predictNative(ToDoubleFunction<double[]> predictor, Data external, ResponseScale scale) {
        double[] values = new double[external.y().length];
        boolean strict = predictor != null;
        int nonfinite = 0;
        double errorScale = 0, sumSquares = 1;
        for (int j = 0; j < values.length; j++) {
            double value = Double.NaN;
            if (predictor != null) {
                try { value = predictor.applyAsDouble(external.x()[j]); }
                catch (ArithmeticException invalid) { value = Double.NaN; }
            }
            values[j] = value;
            if (!Double.isFinite(value)) { nonfinite++; strict = false; continue; }
            double difference = value - external.y()[j];
            strict &= Math.abs(difference) <= 1e-8 + 1e-6 * Math.abs(external.y()[j]);
            double residual = scale.absoluteResidual(value, external.y()[j]);
            if (residual != 0) {
                if (errorScale < residual) {
                    sumSquares = 1 + sumSquares * Math.pow(errorScale / residual, 2);
                    errorScale = residual;
                } else sumSquares += Math.pow(residual / errorScale, 2);
            }
        }
        double rmse = nonfinite == 0 ? errorScale * Math.sqrt(sumSquares / values.length) : Double.POSITIVE_INFINITY;
        if (!Double.isFinite(rmse)) rmse = Double.POSITIVE_INFINITY;
        return new NativePrediction(values, strict, nonfinite, rmse);
    }

    private static List<Archived> archive(Path file) throws IOException {
        var result = new ArrayList<Archived>();
        try (var reader = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8))) {
            reader.readLine();
            for (String line; (line = reader.readLine()) != null;) {
                String[] row = line.split("\t", -1);
                if (row.length != 10) throw new IllegalArgumentException("invalid frozen candidate row");
                result.add(new Archived(result.size() + 1, row[0], row[1], row[2].equals("1"), Integer.parseInt(row[3]),
                        Integer.parseInt(row[4]), row[7], row[8], row[9]));
            }
        }
        return result;
    }

    private static String signature(String family, String expression, int complexity, int parameters, String fingerprint) {
        return family + "\t" + expression + "\t" + complexity + "\t" + parameters + "\t" + fingerprint;
    }

    private static String fingerprint(ToDoubleFunction<double[]> prediction, double[][] inputs) {
        var bytes = ByteBuffer.allocate(8 * inputs.length);
        for (double[] input : inputs) {
            double value;
            try { value = prediction.applyAsDouble(input); }
            catch (ArithmeticException invalid) { value = Double.NaN; }
            bytes.putLong(Double.doubleToRawLongBits(value));
        }
        return digest(bytes.array());
    }

    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static Data matrix(Path path) throws IOException {
        try (var input = new DataInputStream(Files.newInputStream(path))) {
            int n = input.readInt(), d = input.readInt();
            if (n < 1 || n > 1_000_000 || d < 1 || d > 64 || Files.size(path) != 8L + 8L * n * (d + 1L)) {
                throw new IllegalArgumentException("invalid anonymous matrix");
            }
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < d; j++) x[i][j] = input.readDouble();
                y[i] = input.readDouble();
            }
            return new Data(x, y);
        }
    }

    static ResponseScale responseScale(double[] observations) {
        double[] sorted = observations.clone();
        Arrays.sort(sorted);
        double median = sorted[(sorted.length - 1) / 2] * 0.5 + sorted[sorted.length / 2] * 0.5;
        double scale = 1e-12;
        for (double value : observations) {
            if (!Double.isFinite(value)) throw new IllegalArgumentException("nonfinite training response");
            scale = Math.max(scale, Math.abs(value - median));
        }
        if (Double.isFinite(scale)) return new ResponseScale(scale, false);
        // The true scale exceeds Double.MAX_VALUE; its half is still representable.
        double half = 5e-13;
        for (double value : observations) half = Math.max(half, Math.abs(value * 0.5 - median * 0.5));
        return new ResponseScale(half, true);
    }

    private static String expression(EquationModel model) {
        return model.expression().replaceAll("\\bx([0-9]+)\\b", "x_$1").replace("^", "**")
                .replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1");
    }
}
