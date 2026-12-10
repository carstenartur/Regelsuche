import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.sdk.discovery.SequenceDiscovery;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Runs the published opt-in TM-OEIS profile on anonymous 25-term prefixes. */
public final class SequenceWorker {
    public static void main(String[] args) throws Exception {
        var recurrences = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
        var generators = new SequenceGenerators.Limits(2_000_000, 4096, 4).withStepDifferenceProducts();
        int horizon = args.length > 1 ? Integer.parseInt(args[1]) : 10;
        if (args.length > 0 && args[0].equals("implicit")) generators = generators.withSparseImplicitRecurrences();
        if (args.length > 0 && (args[0].equals("radix") || args[0].equals("polynomial")))
            generators = generators.withSparseImplicitRecurrences().withRadixValues();
        if (args.length > 0 && args[0].equals("polynomial")) generators = generators.withPolynomialRelations();
        System.out.println("ready");
        try (var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null) {
                var prefix = Arrays.stream(line.split(",")).map(BigInteger::new).toList();
                if (prefix.size() != 25) throw new IllegalArgumentException("expected 25 terms");
                var result = SequenceDiscovery.discover(0, prefix, recurrences, generators).forecast(horizon);
                System.out.println(result.values().isEmpty() ? "-" :
                        result.values().stream().map(BigInteger::toString).collect(Collectors.joining(",")));
            }
        }
    }
}
