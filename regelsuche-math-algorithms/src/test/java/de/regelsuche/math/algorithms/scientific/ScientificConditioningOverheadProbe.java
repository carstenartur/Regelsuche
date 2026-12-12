package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.Locale;

/** Small reproducible diagnostic cost observation, not a search/benchmark qualification or JMH study. */
public final class ScientificConditioningOverheadProbe {
    private static volatile double retained;

    private ScientificConditioningOverheadProbe() {}

    public static void main(String[] args) {
        var limits = ScientificFormulaConditioning.Limits.defaults();
        double[][] samples = new double[128][1];
        for (int i = 0; i < samples.length; i++) samples[i][0] = Math.scalb(1.0, -40) * (i + 1);
        String[] names = {"log1p", "log_one_plus_x", "cancellation"};
        var programs = new ScientificNativeProgram[] {
            ScientificNativeProgram.input(0).log1p(),
            ScientificNativeProgram.literal(1).add(ScientificNativeProgram.input(0)).log(),
            ScientificNativeProgram.input(0).add(ScientificNativeProgram.literal(1024))
                    .subtract(ScientificNativeProgram.literal(1024))
        };
        for (int warmup = 0; warmup < 64; warmup++) {
            for (var program : programs) {
                predict(program, samples, 256);
                diagnose(program, samples, limits, 4);
            }
        }
        System.out.println("program,nodes,samples,predict_median_us,diagnose_median_us,ratio,score,node_events");
        for (int p = 0; p < programs.length; p++) {
            var program = programs[p];
            double[] predictionMicros = new double[9];
            double[] diagnosticMicros = new double[9];
            for (int trial = 0; trial < 9; trial++) {
                long started = System.nanoTime();
                predict(program, samples, 256);
                predictionMicros[trial] = (System.nanoTime() - started) / (256.0 * 1000);
                started = System.nanoTime();
                diagnose(program, samples, limits, 16);
                diagnosticMicros[trial] = (System.nanoTime() - started) / (16.0 * 1000);
            }
            Arrays.sort(predictionMicros);
            Arrays.sort(diagnosticMicros);
            var result = ScientificFormulaConditioning.analyze(program, samples, limits);
            System.out.printf(Locale.ROOT, "%s,%d,%d,%.6f,%.6f,%.6f,%.12f,%d%n", names[p], program.nodeCount(),
                    samples.length, predictionMicros[4], diagnosticMicros[4], diagnosticMicros[4] / predictionMicros[4],
                    result.score().orElseThrow(), result.evaluatedNodeEvents());
        }
    }

    private static void predict(ScientificNativeProgram program, double[][] samples, int repeats) {
        double sum = 0;
        for (int repeat = 0; repeat < repeats; repeat++) {
            for (double[] sample : samples) sum += program.applyAsDouble(sample);
        }
        retained = sum;
    }

    private static void diagnose(ScientificNativeProgram program, double[][] samples,
            ScientificFormulaConditioning.Limits limits, int repeats) {
        double sum = 0;
        for (int repeat = 0; repeat < repeats; repeat++) {
            sum += ScientificFormulaConditioning.analyze(program, samples, limits).score().orElseThrow();
        }
        retained = sum;
    }
}
