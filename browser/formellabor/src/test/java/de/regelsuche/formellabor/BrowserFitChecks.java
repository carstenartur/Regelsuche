package de.regelsuche.formellabor;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.TreeMap;
import java.util.function.DoubleUnaryOperator;

/** Run before every assembly. These reference predictions also feed the offline browser check. */
public final class BrowserFitChecks {
    private BrowserFitChecks() {}

    public static void main(String[] args) throws IOException {
        expectRejected(new double[19]);
        expectRejected(new double[257]);
        expectRejected(new double[21]);
        double[] invalid = new double[20];
        for (double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY, -10_001}) {
            invalid[9] = value;
            expectRejected(invalid);
        }
        DoubleUnaryOperator[] functions = {x -> 3 * x + 2, x -> x * x + 2, x -> x * x * x - x + 1,
                x -> 2 * Math.sin(x) + 1, x -> Math.sqrt(x) * 5 - 2, x -> Math.log(x) * 2 + 5};
        for (int i = 0; i < functions.length; ++i) check(i, functions[i]);
        writeReference();
        System.out.println("Checked six families, held-out rows and six invalid inputs on the JVM.");
    }

    private static void writeReference() throws IOException {
        var mapper = new ObjectMapper();
        var reference = new TreeMap<String, String>();
        mapper.readTree(Path.of("examples.json").toFile()).properties().forEach(entry -> {
            double[] values = Arrays.stream(entry.getValue().asText().split("[;\\s]+"))
                    .mapToDouble(Double::parseDouble).toArray();
            reference.put(entry.getKey(), BrowserFit.compare(values));
        });
        if (reference.size() != 6) throw new AssertionError("Expected six samples");
        mapper.writeValue(Path.of("target/jvm-reference.json").toFile(), reference);
    }

    private static void expectRejected(double[] values) {
        try {
            BrowserFit.compare(values);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Invalid input accepted");
    }

    private static void check(int family, DoubleUnaryOperator function) {
        double[] values = new double[40];
        for (int row = 0; row < 20; row++) {
            double x = (row + 1) / 2.0;
            values[2 * row] = x;
            values[2 * row + 1] = function.applyAsDouble(x);
        }
        String[] result = model(values, family);
        for (int i = 0; i < 20; i++) {
            double prediction = Double.parseDouble(result[i + 4]);
            if (!(Math.abs(prediction - values[2 * i + 1]) < 1e-8)) throw new AssertionError("family " + family);
        }
        for (int i = 9; i < values.length; i += 10) values[i] += 1;
        String[] changed = model(values, family);
        if (!result[1].equals(changed[1]) || !(Double.parseDouble(changed[3]) > 0.99)
                || !Arrays.equals(result, 4, result.length, changed, 4, changed.length)) {
            throw new AssertionError("Validation data affected the fit or error went undetected");
        }
    }

    private static String[] model(double[] values, int family) {
        return BrowserFit.compare(values).lines().filter(line -> line.startsWith(family + "\t"))
                .findFirst().orElseThrow().split("\t");
    }
}
