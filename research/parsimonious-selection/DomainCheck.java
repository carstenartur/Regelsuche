import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class DomainCheck {
    public static void main(String[] args) throws Exception {
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withExtrapolationSelection();
        System.out.println("id\tranked\tordinary\tbox");
        for (String file : args) {
            var path = Path.of(file);
            try (var data = new DataInputStream(Files.newInputStream(path))) {
                int n = data.readInt(), width = data.readInt();
                var x = new double[n][width];
                var y = new double[n];
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < width; j++) x[i][j] = data.readDouble();
                    y[i] = data.readDouble();
                }
                var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
                int initial = result.parsimonious().or(result::best).map(r -> result.ranked().indexOf(r) + 1).orElse(0);
                int box = result.extrapolationPrediction().map(r -> result.ranked().indexOf(r) + 1).orElse(0);
                System.out.println(path.getFileName().toString().replace(".bin", "") + "\t"
                        + result.ranked().size() + "\t" + initial + "\t" + box);
            }
        }
    }
}
