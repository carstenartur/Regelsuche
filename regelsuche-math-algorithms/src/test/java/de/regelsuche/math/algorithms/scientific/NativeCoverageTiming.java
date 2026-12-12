package de.regelsuche.math.algorithms.scientific;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Small same-input comparison of the source families; not a competition benchmark. */
public final class NativeCoverageTiming {
    private static volatile long sink;

    private NativeCoverageTiming() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("one output TSV path required");
        var rows = new ArrayList<String>();
        rows.add("case\tmodels\tfit_median_ns\tpredictions_per_sample\tprediction_median_ns\tchecksum");
        for (int kind = 0; kind < 10; kind++) {
            for (int warm = 0; warm < 4; warm++) sink += NativeCoverageReplay.models(kind).size();
            long[] fits = new long[7];
            for (int sample = 0; sample < fits.length; sample++) {
                long start = System.nanoTime();
                var models = NativeCoverageReplay.models(kind);
                fits[sample] = System.nanoTime() - start;
                sink += models.size();
            }
            var models = NativeCoverageReplay.models(kind);
            double[][] probes = NativeCoverageReplay.probes(kind);
            for (int warm = 0; warm < 20; warm++) sink = predict(models, probes, 100);
            long[] predictions = new long[7];
            long checksum = 0;
            for (int sample = 0; sample < predictions.length; sample++) {
                long start = System.nanoTime();
                checksum = predict(models, probes, 100);
                predictions[sample] = System.nanoTime() - start;
                sink = checksum;
            }
            Arrays.sort(fits);
            Arrays.sort(predictions);
            rows.add(kind + "\t" + models.size() + "\t" + fits[3] + "\t" + (100L * models.size() * probes.length)
                    + "\t" + predictions[3] + "\t" + Long.toHexString(checksum));
        }
        Files.writeString(Path.of(args[0]), String.join("\n", rows) + "\n", StandardCharsets.UTF_8);
    }

    private static long predict(List<EquationModel> models, double[][] probes, int repeats) {
        long checksum = 0;
        for (int repeat = 0; repeat < repeats; repeat++) for (var model : models) for (double[] probe : probes) {
            checksum = 31 * checksum + Double.doubleToLongBits(model.predict(probe));
        }
        return checksum;
    }
}
