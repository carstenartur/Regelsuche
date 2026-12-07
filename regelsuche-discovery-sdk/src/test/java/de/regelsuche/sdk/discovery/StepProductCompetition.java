package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Blind paired experiment. Only anonymous indexed prefixes enter this process. */
public final class StepProductCompetition {
    private StepProductCompetition() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("inputs.tsv predictions.tsv");
        var recurrences = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
        var original = new SequenceGenerators.Limits(2_000_000, 4096, 4);
        try (var in = Files.newBufferedReader(Path.of(args[0])); var out = Files.newBufferedWriter(Path.of(args[1]))) {
            if (!"case\tfirst_index\tprefix".equals(in.readLine())) throw new IllegalArgumentException("input header");
            out.write("case\tbaseline\tproducts\tdecision\n");
            String line;
            while ((line = in.readLine()) != null) {
                var cells = line.split("\t", -1);
                if (cells.length != 3) throw new IllegalArgumentException("input row");
                var terms = Arrays.stream(cells[2].split(",")).map(BigInteger::new).toList();
                if (terms.size() != 25) throw new IllegalArgumentException("expected 25 visible terms");
                int first = Integer.parseInt(cells[1]);
                var baseline = SequenceDiscovery.discover(first, terms, recurrences, original).forecast(10);
                var option = SequenceDiscovery.discover(first, terms, recurrences, original.withStepDifferenceProducts()).forecast(10);
                out.write(String.join("\t", cells[0], csv(baseline), csv(option), option.decision().name()) + "\n");
            }
        }
    }

    private static String csv(SequenceDiscovery.Forecast forecast) {
        return forecast.values().isEmpty() ? "-" : forecast.values().stream().map(BigInteger::toString).collect(Collectors.joining(","));
    }
}
