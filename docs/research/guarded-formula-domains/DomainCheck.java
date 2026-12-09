import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.RankedEquation;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

public final class DomainCheck {
    // Match the ERBench adapter's expression syntax.
    private static String expression(Optional<RankedEquation> selected) {
        return selected.map(candidate -> candidate.model().expression().replaceAll("\\bx([0-9]+)\\b", "x_$1")
                .replace("^", "**").replaceAll("(?<![.\\w])([0-9]+)\\.0(?![.\\w])", "$1")).orElse("");
    }

    public static void main(String[] args) throws Exception {
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                .withRecombinedResponses().withExtrapolationSelection();
        System.out.println("id\ttrain_sha256\tranked\tordinary\tbox\tguarded\tordinary_expr\tbox_expr\tguarded_expr");
        for (String file : args) {
            var path = Path.of(file);
            byte[] raw = Files.readAllBytes(path);
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
            try (var data = new DataInputStream(new ByteArrayInputStream(raw))) {
                int n = data.readInt(), width = data.readInt();
                var x = new double[n][width];
                var y = new double[n];
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < width; j++) x[i][j] = data.readDouble();
                    y[i] = data.readDouble();
                }
                if (data.read() != -1) throw new IllegalArgumentException("Unexpected trailing data: " + file);
                var result = ScientificEquationSearch.discoverWithOptions(x, y, options);
                var initial = result.parsimonious().or(result::best);
                var box = result.extrapolationPrediction();
                var guarded = result.selectForExtrapolation(x, y);
                var row = new StringBuilder(path.getFileName().toString().replace(".bin", ""))
                        .append('\t').append(hash).append('\t').append(result.ranked().size());
                for (var selected : java.util.List.of(initial, box, guarded)) {
                    int rank = selected.map(r -> result.ranked().indexOf(r) + 1).orElse(0);
                    if (rank == 0 && selected.isPresent()) throw new IllegalStateException("Unranked selection");
                    row.append('\t').append(rank);
                }
                for (var selected : java.util.List.of(initial, box, guarded)) row.append('\t').append(expression(selected));
                System.out.println(row);
            }
        }
    }
}
