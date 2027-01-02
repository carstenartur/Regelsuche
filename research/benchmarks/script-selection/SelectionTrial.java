package de.regelsuche.math.algorithms.scientific;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/** Inputs contain 64 labelled training rows and 32 unlabelled prediction rows per task. */
public final class SelectionTrial {
    private static final long CAP = 4000;
    private record Trial(int index, List<Double> errors, long nanos, double[] predictions) {}

    private record Task(double[][] x, double[] y, double[][] test) {
        static Task load(int task) throws IOException {
            try (var in = new DataInputStream(Files.newInputStream(Path.of(task + ".bin")))) {
                var result = new Task(new double[64][2], new double[64], new double[32][2]);
                for (int i = 0; i < result.y.length; i++) {
                    result.x[i][0] = in.readDouble();
                    result.x[i][1] = in.readDouble();
                    result.y[i] = in.readDouble();
                }
                for (var row : result.test) {
                    row[0] = in.readDouble();
                    row[1] = in.readDouble();
                }
                if (in.read() != -1) throw new IOException("Unexpected input");
                return result;
            }
        }

        Trial run(List<SearchScript> plans, boolean select) {
            long start = SearchSession.CPU.getAsLong();
            var choice = select ? ScriptSelection.fit(plans, x, y, 16, CAP) : null;
            var model = select ? choice.formula() : plans.getFirst().fit(x, y);
            var predictions = Arrays.stream(test).mapToDouble(model).toArray();
            return new Trial(select ? choice.selected() : 0,
                    select ? choice.validationRmse() : List.of(), elapsed(start), predictions);
        }

        Trial[] pair(List<SearchScript> plans, boolean reverse, boolean matched) {
            if (!matched) {
                var first = run(plans, reverse);
                var last = run(plans, !reverse);
                return reverse ? new Trial[]{last, first} : new Trial[]{first, last};
            }
            long start = SearchSession.CPU.getAsLong();
            var job = new ScriptSelection(plans, x, y, 16, CAP);
            var errors = job.score(true);
            int training = ScriptSelection.best(errors.training());
            int validation = ScriptSelection.best(errors.validation());
            // Both choices are locked before any all-row refit or prediction.
            var predictions = new double[plans.size()][];
            for (int i = 0; i < plans.size(); i++)
                predictions[i] = Arrays.stream(test).mapToDouble(job.refit(i)).toArray();
            long full = elapsed(start);
            return new Trial[]{
                    new Trial(training, errors.training(), full, predictions[training]),
                    new Trial(validation, errors.validation(), full, predictions[validation])};
        }

        private static long elapsed(long start) {
            long elapsed = SearchSession.CPU.getAsLong() - start;
            if (start < 0 || elapsed < 0 || elapsed > CAP * 1_000_000L)
                throw new IllegalStateException("Exceeded process CPU budget");
            return elapsed;
        }
    }

    public static void main(String[] args) throws IOException {
        var plans = new ArrayList<SearchScript>();
        for (String file : Arrays.copyOfRange(args, 1, args.length)) {
            var plan = SearchScript.parse(Files.readString(Path.of(file)));
            if (plan.milliseconds() != CAP) throw new IllegalArgumentException("Unpaired budget");
            plans.add(plan);
        }
        int run = Integer.parseInt(args[0]);
        boolean matched = Boolean.getBoolean("matched");
        var order = new ArrayList<>(IntStream.range(0, 100).boxed().toList());
        Collections.shuffle(order, new Random(13040L + run));
        for (int id = 100; id < 105; id++) Task.load(id).pair(plans, false, matched);
        for (int id : order) {
            var task = Task.load(id);
            boolean reverse = (id+run) % 2 == 0;
            var pair = task.pair(plans, reverse, matched);
            var fixed = pair[0];
            var choice = pair[1];
            var row = new StringBuilder().append(id).append(',').append(choice.index)
                    .append(',').append(fixed.nanos).append(',').append(choice.nanos);
            for (double score : choice.errors) row.append(',').append(score);
            if (matched) {
                row.append(',').append(fixed.index);
                for (double score : fixed.errors) row.append(',').append(score);
            }
            for (var trial : pair)
                for (double prediction : trial.predictions) row.append(',').append(prediction);
            System.out.println(row);
        }
    }
}
