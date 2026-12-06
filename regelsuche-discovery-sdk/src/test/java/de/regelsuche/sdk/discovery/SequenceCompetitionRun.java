package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** One isolated worker for anonymous prefixes; each row is fit once, then rolled out independently. */
public final class SequenceCompetitionRun {
    private SequenceCompetitionRun() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 2 && args.length != 3) throw new IllegalArgumentException("inputs.tsv predictions.tsv [asm-dir]");
        if (args.length == 3) {
            var directory = Files.createDirectories(Path.of(args[2]));
            try (var existing = Files.list(directory)) {
                if (existing.findAny().isPresent()) throw new IllegalArgumentException("program output directory must be empty");
            }
        }
        var rec = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
        var gen = new SequenceGenerators.Limits(2_000_000, 4096, 4);
        try (var in = Files.newBufferedReader(Path.of(args[0])); var out = Files.newBufferedWriter(Path.of(args[1]))) {
            if (!"case\tfirst_index\tprefix".equals(in.readLine())) throw new IllegalArgumentException("input header");
            out.write("case\thorizon\tpolynomial\tprevious\tinterleaved\n");
            String line;
            while ((line = in.readLine()) != null) {
                var fields = line.split("\t", -1);
                if (fields.length != 3 || !fields[0].matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("input row");
                var terms = Arrays.stream(fields[2].split(",")).map(BigInteger::new).toList();
                var fit = SequenceDiscovery.discover(Integer.parseInt(fields[1]), terms, rec, gen);
                for (int horizon : List.of(1, 10)) {
                    var forecast = fit.forecast(horizon);
                    var alternatives = forecast.alternatives();
                    var polynomial = alternatives.getFirst().values();
                    var previous = alternatives.stream().filter(a -> !a.family().equals("INTERLEAVED"))
                            .map(SequenceDiscovery.Alternative::values).filter(v -> v.size() == horizon).distinct().toList();
                    var prior = !polynomial.isEmpty() ? polynomial : previous.size() == 1 ? previous.getFirst() : List.<BigInteger>of();
                    out.write(String.join("\t", fields[0], Integer.toString(horizon), csv(polynomial),
                            csv(prior), csv(forecast.values())) + "\n");
                }
                if (args.length == 3) {
                    var forecast = fit.forecast(10);
                    var program = fit.lodaProgram().filter(p -> forecast.decision() == SequenceDiscovery.Decision.RECURRENCE);
                    if (forecast.decision() == SequenceDiscovery.Decision.GENERATOR_AGREEMENT) {
                        program = fit.generators().attempts().stream().flatMap(a -> a.models().stream())
                                .filter(m -> m.forecast(10).values().equals(forecast.values()))
                                .flatMap(m -> m.lodaProgram().stream()).findFirst();
                    }
                    if (program.isPresent()) {
                        Files.writeString(Path.of(args[2]).resolve(fields[0] + ".asm"), program.orElseThrow());
                    }
                }
            }
        }
    }

    private static String csv(List<BigInteger> terms) {
        return terms.isEmpty() ? "-" : terms.stream().map(BigInteger::toString).collect(Collectors.joining(","));
    }
}
