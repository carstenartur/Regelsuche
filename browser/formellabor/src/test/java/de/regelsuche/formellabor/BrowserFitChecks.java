package de.regelsuche.formellabor;

import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.scientific.FormulaOperator;
import de.regelsuche.sdk.discovery.ScientificSearchCatalog;
import java.nio.file.Files;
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
        expectRejected(new double[2050]);
        expectRejected(new double[21]);
        double[] invalid = new double[20];
        for (double value : new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            invalid[9] = value;
            expectRejected(invalid);
        }
        DoubleUnaryOperator[] functions = {x -> 3 * x + 2, x -> x * x + 2, x -> x * x * x - x + 1,
                x -> 2 * Math.sin(x) + 1, x -> Math.sqrt(x) * 5 - 2, x -> Math.log(x) * 2 + 5};
        for (int i = 0; i < functions.length; ++i) check(i, functions[i]);
        checkSelection();
        checkLanguageAndBlindRows();
        writeReference();
        Files.writeString(Path.of("target/catalog.json"), ScientificSearchCatalog.catalogJson());
        System.out.println("Checked browser models, masks, inputs and held-out rows on the JVM.");
    }

    private static void checkSelection() {
        DoubleUnaryOperator[] extra = {Math::cos, Math::exp, Math::tan};
        for (int id = 6; id < 9; id++) {
            double[] values = new double[40];
            for (int row = 0; row < 20; row++) {
                double x = (row + 1) / 20.0;
                values[2 * row] = x;
                values[2 * row + 1] = 3 + 2 * extra[id-6].applyAsDouble(x);
            }
            String[] lines = BrowserFit.compare(values, 1 << id).lines().toArray(String[]::new);
            if (lines.length != 2 || !lines[0].equals("00001".repeat(4))) throw new AssertionError("selection");
            String[] model = lines[1].split("\t");
            if (Integer.parseInt(model[0]) != id || Double.parseDouble(model[3]) > 1e-10) throw new AssertionError("fit");

            for (int row = 0; row < 20; row++) {
                if (!(Math.abs(Double.parseDouble(model[row+4]) - values[2 * row+1]) < 1e-10)) throw new AssertionError("prediction");
            }
            if (!BrowserFit.compare(values, 63).equals(BrowserFit.compare(values))) throw new AssertionError("legacy");
            if (BrowserFit.compare(values, 0).lines().count() != 1) throw new AssertionError("zero mask");
            if (BrowserFit.compare(values, 511).lines().count() != 10) throw new AssertionError("all enabled");
        }
    }

    private static void checkLanguageAndBlindRows() {
        int all = (1 << FormulaOperator.values().length) - 1;
        double[] xyz = new double[60];
        for (int i = 0; i < 20; i++) {
            xyz[3 * i] = i;
            xyz[3 * i + 1] = i % 4 + 1;
            xyz[3 * i + 2] = 4 + i * 0.25 - 2 * (i % 4 + 1);
        }
        int pairs = (1 << 9) | (1 << 10) | (1 << 11) | (1 << 12);
        String[] result = BrowserFit.compare(xyz, 2, pairs, all, 4).split("\n");
        if (result.length != 5 || !result[0].equals("00001000010000102222")) throw new AssertionError("test split");
        String[] plane = result[1].split("\t");
        if (!plane[0].equals("9")) throw new AssertionError("plane missing");
        for (int i = 0; i < 20; i++) {
            if (!(Math.abs(Double.parseDouble(plane[4+i]) - xyz[3*i+2]) < 1e-8)) throw new AssertionError("plane");
        }
        for (int i = 16; i < 20; i++) xyz[3*i+2] += 100;
        xyz[16 * 3 + 1] = 0;
        String[] changed = BrowserFit.compare(xyz, 2, pairs, all, 4).split("\n");
        if (changed.length != result.length) throw new AssertionError("test domain affected model eligibility");
        for (int i = 1; i < result.length; i++) {
            if (!Arrays.equals(result[i].split("\t"), 0, 20, changed[i].split("\t"), 0, 20))
                throw new AssertionError("test data influenced fit or selection");
        }
        for (var entry : new int[][] {{10, FormulaOperator.SUBTRACT.ordinal()}, {11, FormulaOperator.MULTIPLY.ordinal()},
                {12, FormulaOperator.DIVIDE.ordinal()}, {3, FormulaOperator.SIN.ordinal()}, {8, FormulaOperator.TAN.ordinal()}}) {
            if (BrowserFit.compare(xyz, 2, 1 << entry[0], all ^ (1 << entry[1]), 4).lines().count() != 1)
                throw new AssertionError("disabled operator in " + entry[0]);
        }
        String fixed = BrowserFit.compare(xyz, 2, 1 << 10, 1 << FormulaOperator.SUBTRACT.ordinal(), 4);
        if (!fixed.contains("\t(x0-x1)\t")) throw new AssertionError("fixed difference");
        var large = new double[2048];
        for (int i = 0; i < 1024; i++) { large[2*i] = i; large[2*i+1] = 3 + i; }
        if (BrowserFit.compare(large, 1).lines().count() != 2) throw new AssertionError("1,024 rows");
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
