import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.sdk.discovery.SequenceDiscovery;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Predict fixed positions from anonymous prefixes before joining the answer file. */
public class LongForecasts {
    public static void main(String[] args) throws Exception {
        var standard = SequenceGenerators.Limits.standard();
        var baseline = new SequenceGenerators.Limits(2_000_000, standard.maximumBits(), standard.validationTerms())
                .withStepDifferenceProducts().withSparseImplicitRecurrences();
        var radix = baseline.withRadixValues();
        var polynomial = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32_768);
        int[] positions = {64, 128, 256};
        try (var input = Files.newBufferedReader(Path.of(args[0]));
             var output = Files.newBufferedWriter(Path.of(args[1]))) {
            if (!"case\tfirst_index\tprefix".equals(input.readLine())) {
                throw new IllegalArgumentException("Unexpected input header");
            }
            output.write("case\tposition\tbaseline\tradix\n");
            String row;
            while ((row = input.readLine()) != null) {
                String[] fields = row.split("\t", -1);
                String caseId = fields[0];
                int firstIndex = Integer.parseInt(fields[1]);
                var prefix = Arrays.stream(fields[2].split(",")).map(BigInteger::new).toList();
                if (prefix.size() != 25) {
                    throw new IllegalArgumentException("Expected exactly 25 visible observations for " + caseId);
                }
                var baselineModel = SequenceDiscovery.discover(firstIndex, prefix, polynomial, baseline);
                var radixModel = SequenceDiscovery.discover(firstIndex, prefix, polynomial, radix);
                for (int position : positions) {
                    int horizon = position - prefix.size();
                    String baselineValue = forecastValue(baselineModel, horizon);
                    String radixValue = forecastValue(radixModel, horizon);
                    output.write(String.join("\t", caseId, Integer.toString(position), baselineValue, radixValue));
                    output.write("\n");
                }
            }
        }
    }

    private static String forecastValue(SequenceDiscovery.Result result, int horizon) {
        var prediction = result.forecast(horizon).values();
        return prediction.size() == horizon ? prediction.getLast().toString() : "-";
    }
}
