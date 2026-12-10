package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.search.program.CompiledAstReplayCodec;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Replays coefficient repairs from frozen portable baseline trees without running any fitting. */
public final class SymbolicCoefficientNativeReplay {
    private SymbolicCoefficientNativeReplay() {}
    private record Data(double[][] x, double[] y) {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("OLD_NATIVE_WORK NEW_FROZEN_WORK");
        var oldWork = Path.of(args[0]);
        var work = Path.of(args[1]);
        var baseline = indexed(table(work.resolve("shared.tsv")));
        var revised = indexed(table(work.resolve("recovered.tsv")));
        if (!baseline.keySet().equals(revised.keySet())) throw new IllegalArgumentException("incomplete paired fits");
        Path output = work.resolve("native-repair");
        Files.createDirectory(output);
        System.out.println("id\tchanged\tbaseline_strict\trecovered_strict\tbaseline_nonfinite\trecovered_nonfinite\tsource\tpredictions_sha256");
        for (String id : baseline.keySet()) {
            replayCase(id, oldWork, work, output, baseline.get(id), revised.get(id));
        }
    }

    private record BoundModels(boolean changed, EquationModel original, EquationModel recovered) {}

    private static void replayCase(String id, Path oldWork, Path work, Path output,
                                  Map<String, String> before, Map<String, String> after) throws IOException {
        var bound = bindModels(id, oldWork, work, before, after);
        // No fitting occurs anywhere in this program; external rows are opened only after tree binding.
        Data external = matrix(oldWork.resolve("panel/scoring/" + id + ".bin"));
        double[] previous = predictions(oldWork.resolve("native/shared/" + id + ".selected.bin"));
        if (previous.length != external.y.length) throw new IllegalArgumentException("prediction row mismatch");
        double[] next = repairedPredictions(bound, external, previous);
        Path predictions = output.resolve(id + ".bin");
        writePredictions(predictions, next);
        System.out.println(String.join("\t", id, bound.changed ? "1" : "0", strict(previous, external.y) ? "1" : "0",
                strict(next, external.y) ? "1" : "0", Integer.toString(nonfinite(previous)), Integer.toString(nonfinite(next)),
                bound.changed ? "reconstructed_portable_repair" : "unchanged_frozen_native", digest(Files.readAllBytes(predictions))));
    }

    private static BoundModels bindModels(String id, Path oldWork, Path work,
                                          Map<String, String> before, Map<String, String> after) throws IOException {
        Path trainPath = oldWork.resolve("panel/train/" + id + ".bin");
        String hash = digest(Files.readAllBytes(trainPath));
        if (!hash.equals(before.get("train_sha256")) || !hash.equals(after.get("train_sha256"))) {
            throw new IllegalArgumentException("training data changed");
        }
        var frozen = frozenBaseline(id, oldWork, work, before);
        boolean changed = !before.get("expression").equals(after.get("expression"));
        return changed ? reconstructModels(frozen, trainPath, after.get("expression")) : new BoundModels(false, null, null);
    }

    private static Map<String, String> frozenBaseline(String id, Path oldWork, Path work,
                                                      Map<String, String> before) throws IOException {
        var archived = archived(oldWork.resolve("shared/portfolio/" + id + ".tsv.gz"));
        var selected = archived.stream().filter(r -> r.get("selected").equals("1")).toList();
        if (selected.size() != 1) throw new IllegalArgumentException("ambiguous archived choice");
        var frozen = selected.getFirst();
        var current = table(work.resolve("shared-portfolio/" + id + ".bin.tsv")).stream()
                .filter(r -> r.get("selected").equals("1")).toList();
        if (current.size() != 1 || !current.getFirst().get("family").equals(frozen.get("family"))
                || !before.get("expression").equals(frozen.get("expression"))) {
            throw new IllegalArgumentException("baseline selection changed");
        }
        return frozen;
    }

    private static BoundModels reconstructModels(Map<String, String> frozen, Path trainPath,
                                                 String expectedExpression) throws IOException {
        if (!frozen.get("native_status").equals("portable")) throw new IllegalArgumentException("changed baseline is opaque");
        Data train = matrix(trainPath);
        var tree = new CompiledAstReplayCodec().decodeExpression(frozen.get("tree"));
        var formula = ScientificFormula.fromPortableTree(tree, train.x[0].length);
        var original = new EquationModel(frozen.get("family"), formula.expression(),
                Integer.parseInt(frozen.get("complexity")), Integer.parseInt(frozen.get("parameters")), formula);
        if (!fingerprint(original, train.x).equals(frozen.get("train_prediction_sha256"))) {
            throw new IllegalArgumentException("baseline tree changed training predictions");
        }
        var recovered = SymbolicCoefficientRecovery.variant(original);
        if (recovered == null || !expression(recovered).equals(expectedExpression)) {
            throw new IllegalArgumentException("repair does not reproduce the frozen selected expression");
        }
        return new BoundModels(true, original, recovered);
    }

    private static double[] repairedPredictions(BoundModels bound, Data external, double[] previous) {
        double[] next = previous.clone();
        if (bound.changed) {
            for (int i = 0; i < next.length; i++) {
                double replayed = bound.original.predict(external.x[i]);
                if (Double.doubleToLongBits(replayed) != Double.doubleToLongBits(previous[i])) {
                    throw new IllegalArgumentException("baseline tree changed native external predictions");
                }
                next[i] = bound.recovered.predict(external.x[i]);
            }
        }
        return next;
    }

    private static void writePredictions(Path path, double[] values) throws IOException {
        try (var stream = new DataOutputStream(Files.newOutputStream(path, StandardOpenOption.CREATE_NEW))) {
            stream.writeInt(values.length);
            for (double value : values) stream.writeDouble(value);
        }
    }

    private static String expression(EquationModel model) {
        return model.expression().replaceAll("\\bx([0-9]+)\\b", "x_$1")
                .replace("^", "**").replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1");
    }

    private static boolean strict(double[] prediction, double[] target) {
        for (int i = 0; i < prediction.length; i++) {
            if (!Double.isFinite(prediction[i]) || Math.abs(prediction[i] - target[i]) > 1e-8 + 1e-6 * Math.abs(target[i])) return false;
        }
        return true;
    }

    private static int nonfinite(double[] values) {
        int result = 0;
        for (double value : values) if (!Double.isFinite(value)) result++;
        return result;
    }

    private static String fingerprint(EquationModel model, double[][] x) {
        var bytes = ByteBuffer.allocate(8 * x.length);
        for (var row : x) bytes.putLong(Double.doubleToRawLongBits(model.predict(row)));
        return digest(bytes.array());
    }

    private static String digest(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException unavailable) { throw new IllegalStateException(unavailable); }
    }

    private static Data matrix(Path path) throws IOException {
        try (var input = new DataInputStream(Files.newInputStream(path))) {
            int n = input.readInt(), d = input.readInt();
            if (n < 1 || d < 1 || Files.size(path) != 8L + 8L * n * (d + 1L)) throw new IllegalArgumentException("invalid matrix");
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) { for (int j = 0; j < d; j++) x[i][j] = input.readDouble(); y[i] = input.readDouble(); }
            return new Data(x, y);
        }
    }

    private static double[] predictions(Path path) throws IOException {
        try (var input = new DataInputStream(Files.newInputStream(path))) {
            int n = input.readInt();
            if (n < 1 || Files.size(path) != 4L + 8L * n) throw new IllegalArgumentException("invalid predictions");
            double[] values = new double[n];
            for (int i = 0; i < n; i++) values[i] = input.readDouble();
            return values;
        }
    }

    private static List<Map<String, String>> table(Path path) throws IOException {
        return rows(Files.readAllLines(path, StandardCharsets.UTF_8));
    }

    private static List<Map<String, String>> archived(Path path) throws IOException {
        try (var input = new GZIPInputStream(Files.newInputStream(path))) {
            return rows(new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().toList());
        }
    }

    private static List<Map<String, String>> rows(List<String> lines) {
        String[] header = lines.getFirst().split("\t", -1);
        var result = new ArrayList<Map<String, String>>();
        for (int i = 1; i < lines.size(); i++) {
            String[] values = lines.get(i).split("\t", -1);
            if (header.length != values.length) throw new IllegalArgumentException("invalid evidence row");
            var row = new LinkedHashMap<String, String>();
            for (int j = 0; j < values.length; j++) row.put(header[j], values[j]);
            result.add(row);
        }
        return result;
    }

    private static Map<String, Map<String, String>> indexed(List<Map<String, String>> rows) {
        var result = new LinkedHashMap<String, Map<String, String>>();
        for (var row : rows) if (result.put(row.get("id"), row) != null) throw new IllegalArgumentException("duplicate evidence");
        return result;
    }
}
