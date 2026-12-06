package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Offline benchmark entry point. Fits only anonymous numeric inputs and cannot read a reference answer. */
public final class SequenceTransferRun {
    private static final PolynomialRecurrences.Limits RECURRENCE =
            new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
    private static final SequenceGenerators.Limits GENERATORS = new SequenceGenerators.Limits(2_000_000, 4096, 4);

    private SequenceTransferRun() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 4 || !(args[0].equals("polynomial") || args[0].equals("portfolio"))) {
            throw new IllegalArgumentException("expected polynomial or portfolio, inputs, output, alternatives");
        }
        try (var rows = Files.newBufferedReader(Path.of(args[1]));
             var output = Files.newBufferedWriter(Path.of(args[2]));
             var detail = Files.newBufferedWriter(Path.of(args[3]))) {
            if (!"case\tfirst_index\tprefix".equals(rows.readLine())) throw new IllegalArgumentException("wrong input header");
            output.write("case\treason\tprediction\n");
            detail.write("case\tfamily\tstatus\tmodel\tprediction\n");
            String line;
            while ((line = rows.readLine()) != null) {
                var fields = line.split("\t", -1);
                int offset = Integer.parseInt(fields[1]);
                var terms = Arrays.stream(fields[2].split(",")).map(BigInteger::new).toList();
                if (args[0].equals("polynomial")) {
                    var fit = RegelsucheDiscovery.discoverPolynomialRecurrence(
                            List.of(new PolynomialRecurrences.Sample(BigInteger.ZERO, offset, terms)), RECURRENCE);
                    var result = SequenceDiscovery.recurrenceForecast(offset, terms, fit, 6);
                    output.write(fields[0] + "\t" + result.status() + "\t" + integers(result.values()) + "\n");
                } else {
                    var result = RegelsucheDiscovery.discoverSequenceLaws(offset, terms, RECURRENCE, GENERATORS).forecast(6);
                    output.write(fields[0] + "\t" + result.decision() + "\t" + integers(result.values()) + "\n");
                    for (var choice : result.alternatives()) {
                        detail.write(String.join("\t", fields[0], choice.family(), choice.status(),
                                choice.model(), integers(choice.values())) + "\n");
                    }
                }
            }
        }
    }

    private static String integers(List<BigInteger> values) {
        return values.isEmpty() ? "-" : values.stream().map(BigInteger::toString).collect(Collectors.joining(","));
    }
}
