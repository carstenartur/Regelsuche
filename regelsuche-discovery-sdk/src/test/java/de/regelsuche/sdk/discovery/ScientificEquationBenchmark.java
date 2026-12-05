package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.zip.GZIPOutputStream;

/** Replays a prepared LLM-SRBench release through the real public SDK, with all fits frozen before testing. */
public final class ScientificEquationBenchmark {
    private ScientificEquationBenchmark() {}

    record Task(String id, String subset, boolean ood) {}
    record Matrix(double[][] x, double[] y) {}
    record Choice(String variant, Optional<RankedEquation> hypothesis) {}
    record Frozen(Task task, List<Choice> choices) {}

    record Score(String variant, int rows, int finite, boolean pass, double nmse, double worst) {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Pass prepared fixture directory and output directory");
        }
        run(Path.of(args[0]), Path.of(args[1]));
    }

    static void run(Path data, Path output) throws IOException {
        Files.createDirectories(output);
        var frozen = new ArrayList<Frozen>();
        try (var models = Files.newBufferedWriter(output.resolve("models.tsv"));
             var proposals = Files.newBufferedWriter(output.resolve("proposals.tsv"));
             var comparisons = Files.newBufferedWriter(output.resolve("coefficient-comparisons.tsv"))) {
            line(models, "task", "subset", "variant", "family", "expression", "interior_nmse", "edge_nmse",
                    "selection_score", "complexity", "fit_rows", "interior_rows", "edge_rows");
            line(proposals, "task", "inputs", "first_expression", "second_expression", "first_prediction", "second_prediction");
            line(comparisons, "task", "family", "unrestricted", "restricted", "parameters_before", "parameters_after",
                    "interior_nmse_before", "interior_nmse_after", "edge_nmse_before", "edge_nmse_after",
                    "within_interior_standard_error", "within_edge_standard_error");
            for (Task task : tasks(data)) {
                Matrix train = training(data, task);
                EquationSearchResult result = RegelsucheDiscovery.discoverEquations(train.x, train.y);
                writeComparisons(comparisons, task, result);
                List<Choice> choices = selections(result);
                for (Choice choice : choices) {
                    RankedEquation ranked = choice.hypothesis.orElse(null);
                    line(models, task.id, task.subset, choice.variant, ranked == null ? "NONE" : ranked.model().family(),
                            ranked == null ? "" : ranked.model().expression(), ranked == null ? "" : ranked.interiorNmse(),
                            ranked == null ? "" : ranked.edgeNmse(), ranked == null ? "" : ranked.selectionScore(),
                            ranked == null ? "" : ranked.model().complexity(), result.fitRows(),
                            result.interiorValidationRows(), result.edgeValidationRows());
                }
                if (result.measurement().isPresent()) {
                    var p = result.measurement().orElseThrow();
                    line(proposals, task.id, p.inputs(), p.firstExpression(), p.secondExpression(), p.firstPrediction(),
                            p.secondPrediction());
                }
                frozen.add(new Frozen(task, choices));
            }
        }
        try (var scores = Files.newBufferedWriter(output.resolve("scores.tsv"));
             var points = new BufferedWriter(new OutputStreamWriter(
                     new GZIPOutputStream(Files.newOutputStream(output.resolve("predictions.tsv.gz"))),
                     StandardCharsets.UTF_8))) {
            line(scores, "task", "subset", "variant", "split", "rows", "finite_predictions", "pass10",
                    "nmse", "max_relative_error");
            line(points, "task", "split", "row", "prediction");
            for (Frozen f : frozen) {
                score(data, f, "id", scores, points);
                if (f.task.ood) {
                    score(data, f, "ood", scores, points);
                }
            }
        }
    }

    private static void writeComparisons(BufferedWriter writer, Task task, EquationSearchResult result)
            throws IOException {
        for (var comparison : result.coefficientComparisons()) {
            var before = comparison.unrestricted();
            var after = comparison.restricted();
            line(writer, task.id, after.model().family(), before.model().expression(), after.model().expression(),
                    before.model().fittedParameterCount(), after.model().fittedParameterCount(), before.interiorNmse(),
                    after.interiorNmse(), before.edgeNmse(), after.edgeNmse(), comparison.withinInteriorStandardError(),
                    comparison.withinEdgeStandardError());
        }
    }

    private static final Comparator<RankedEquation> INTERIOR_ORDER = Comparator
            .comparingDouble((RankedEquation r) -> Math.max(1e-15, r.interiorNmse())
                    * (1 + .01 * r.model().complexity()))
            .thenComparingInt(r -> r.model().complexity()).thenComparing(r -> r.model().expression());

    private static List<Choice> selections(EquationSearchResult result) {
        var ranked = result.ranked();
        return List.of(new Choice("full", result.best()),
                new Choice("parsimonious", result.parsimonious()),
                new Choice("sparse_unrestricted", ranked.stream().filter(r -> !isRestricted(r)).findFirst()),
                new Choice("without_linked_additive", ranked.stream()
                        .filter(r -> !r.model().family().equals("linked_additive")).findFirst()),
                new Choice("without_linked_rational", ranked.stream()
                        .filter(r -> !r.model().family().equals("linked_rational")).findFirst()),
                new Choice("previous_plus_elementary", including(ranked, "elementary_power_product")),
                new Choice("previous_plus_additive", including(ranked, "sparse_additive")),
                new Choice("previous_plus_rational", including(ranked, "sparse_rational")),
                new Choice("previous", ranked.stream().filter(r -> previousFamily(r.model().family())).findFirst()),
                new Choice("fixed_grammar", ranked.stream().filter(r -> previousFamily(r.model().family())
                        && !r.model().family().equals("learned_shift_power_product")).findFirst()),
                new Choice("interior_only", ranked.stream().min(INTERIOR_ORDER)),
                new Choice("scalar", ranked.stream().filter(r -> isScalar(r.model().family())).findFirst()),
                new Choice("scalar_power", ranked.stream().filter(r -> isScalar(r.model().family())
                        || r.model().family().equals("power_product")).findFirst()));
    }

    private static boolean isRestricted(RankedEquation fit) {
        return switch (fit.model().family()) {
            case "linked_additive", "linked_rational" -> true;
            default -> false;
        };
    }

    private static Optional<RankedEquation> including(List<RankedEquation> ranked, String additionalFamily) {
        return ranked.stream().filter(r -> previousFamily(r.model().family())
                || r.model().family().equals(additionalFamily)).findFirst();
    }

    private static boolean previousFamily(String family) {
        return isScalar(family) || switch (family) {
            case "power_product", "composed_power_product", "learned_shift_power_product" -> true;
            default -> false;
        };
    }

    private static boolean isScalar(String family) {
        return switch (family) {
            case "mean", "constant", "shift", "scale", "affine", "square", "polynomial-degree-2",
                    "polynomial-degree-3", "rational-reciprocal-shift", "geometric-sequence" -> true;
            default -> family.startsWith("least-squares-degree-");
        };
    }

    static List<Task> tasks(Path data) throws IOException {
        List<String> rows = Files.readAllLines(data.resolve("manifest.tsv"));
        if (rows.size() != 241 || !rows.getFirst().equals("task\tsubset\tood")) {
            throw new IOException("Expected the prepared 240-task release");
        }
        List<Task> tasks = new ArrayList<>();
        for (String row : rows.subList(1, rows.size())) {
            String[] cells = row.split("\t");
            if (cells.length != 3 || !cells[0].matches("[A-Za-z0-9_][A-Za-z0-9._-]*")
                    || !(cells[2].equals("0") || cells[2].equals("1"))) {
                throw new IOException("Invalid manifest row");
            }
            tasks.add(new Task(cells[0], cells[1], cells[2].equals("1")));
        }
        if (tasks.stream().map(Task::id).distinct().count() != tasks.size()
                || tasks.stream().filter(Task::ood).count() != 129) {
            throw new IOException("Inconsistent release task counts");
        }
        return tasks;
    }

    static Matrix training(Path data, Task task) throws IOException {
        return matrix(data, task, "train");
    }

    static Matrix matrix(Path data, Task task, String split) throws IOException {
        Path file = data.resolve(split).resolve(task.id + ".bin");
        try (var input = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            int rows = input.readInt();
            int features = input.readInt();
            if (rows <= 0 || features < 1 || features > 8 || Files.size(file) != 8L + 8L * rows * (features + 1)) {
                throw new IOException("Invalid matrix " + file);
            }
            double[][] x = new double[rows][features];
            double[] y = new double[rows];
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < features; j++) {
                    x[i][j] = input.readDouble();
                }
                y[i] = input.readDouble();
            }
            return new Matrix(x, y);
        }
    }

    private static void score(Path data, Frozen f, String split, BufferedWriter scores, BufferedWriter points)
            throws IOException {
        for (Score result : scores(data, f, split, points)) {
            line(scores, f.task.id, f.task.subset, result.variant, split.equals("id") ? "ID" : "OOD",
                    result.rows, result.finite, result.pass ? 1 : 0, result.nmse, result.worst);
        }
    }

    static List<Score> scores(Path data, Frozen f, String split, BufferedWriter points) throws IOException {
        Matrix test = matrix(data, f.task, split);
        List<Score> results = new ArrayList<>();
        double mean = 0;
        for (double y : test.y) {
            mean += y / test.y.length;
        }
        double variation = 0;
        for (double y : test.y) {
            variation += (y - mean) * (y - mean);
        }
        String splitName = split.equals("id") ? "ID" : "OOD";
        for (Choice choice : f.choices) {
            var model = choice.hypothesis.map(RankedEquation::model).orElse(null);
            int finite = 0;
            boolean pass = true;
            double errorSum = 0;
            double worst = 0;
            for (int i = 0; i < test.y.length; i++) {
                double y = test.y[i];
                double pred = model == null ? Double.NaN : model.predict(test.x[i]);
                if (points != null && choice.variant.equals("full")) {
                    line(points, f.task.id, splitName, i, pred);
                }
                if (Double.isFinite(pred)) {
                    finite++;
                    double error = Math.abs(pred - y);
                    double relative = y == 0 ? (error == 0 ? 0 : Double.POSITIVE_INFINITY) : error / Math.abs(y);
                    pass &= withinTenPercent(y, pred);
                    worst = Math.max(relative, worst);
                    errorSum += error * error;
                }
            }
            if (finite != test.y.length) {
                errorSum = Double.POSITIVE_INFINITY;
                worst = Double.POSITIVE_INFINITY;
                pass = false;
            }
            double nmse = variation > 0 ? errorSum / variation : (errorSum == 0 ? 0 : Double.POSITIVE_INFINITY);
            results.add(new Score(choice.variant, test.y.length, finite, pass, nmse, worst));
        }
        return results;
    }

    static boolean withinTenPercent(double target, double prediction) {
        return Double.isFinite(prediction) && Math.abs(prediction - target) <= 0.1 * Math.abs(target);
    }

    static void line(BufferedWriter writer, Object... cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                writer.write('\t');
            }
            writer.write(cells[i].toString());
        }
        writer.newLine();
    }
}
