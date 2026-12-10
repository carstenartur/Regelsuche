package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Random;

/** Fixed mechanism panel; these generated families are not an external benchmark. */
public final class DomainWitnessPanel {
    private DomainWitnessPanel() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("expected output TSV path");
        var offsets = new Random(20261210);
        try (var output = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            output.write("case\tfamily\tcenter\texpected_invalid\tfixed_probe_detected\tadaptive_detected\twitness\treplayed_value\tadaptive_ns\n");
            for (int i = 0; i < 64; i++) {
                double center = .1 + .8 * offsets.nextDouble();
                var offset = input(0).subtract(literal(center));
                var square = offset.multiply(offset);
                var formulas = new ScientificFormula[] {
                        square.subtract(literal(1e-20)).sqrt(), literal(1).divide(offset),
                        square.add(literal(1e-20)).sqrt(), square.sqrt()};
                var names = new String[] {"sqrt_hole", "rational_pole", "positive_sqrt", "absolute_control"};
                for (int family = 0; family < formulas.length; family++) {
                    var formula = formulas[family];
                    var random = new Random(41871);
                    boolean fixedDetected = false;
                    for (int probe = 0; probe < 1024; probe++) {
                        double x = probe == 0 ? 0 : probe == 1 ? 1 : random.nextDouble();
                        fixedDetected |= !Double.isFinite(formula.applyAsDouble(new double[] {x}));
                    }
                    long start = System.nanoTime();
                    var witness = FormulaDomainWitness.find(formula, new double[] {0}, new double[] {1});
                    long elapsed = System.nanoTime() - start;
                    String x = witness.map(p -> Double.toString(p[0])).orElse("");
                    String value = witness.map(p -> Double.toString(formula.applyAsDouble(p))).orElse("");
                    output.write(String.format(Locale.ROOT, "%d\t%s\t%s\t%b\t%b\t%b\t%s\t%s\t%d%n",
                            i, names[family], center, family < 2, fixedDetected, witness.isPresent(), x, value, elapsed));
                }
            }
        }
    }
}
