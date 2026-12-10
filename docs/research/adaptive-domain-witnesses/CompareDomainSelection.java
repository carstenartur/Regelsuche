package de.regelsuche.math.algorithms.scientific;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

/** Fits once, then freezes both selections before any external scoring data are opened. */
public final class CompareDomainSelection {
    private CompareDomainSelection() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("expected training directory");
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withRecombinedResponses()
                .withExpandedCoordinateLaws().withProjectedCoordinateLaws().withShortDecimalCoefficients()
                .withNestedCoordinateLaws().withInnerCoordinateCoefficients().withSharedSubexpressions();
        System.out.println("id\ttrain_sha256\tranked\tsame_selection\tbaseline_expr\tadaptive_expr\tbaseline_ns\tadaptive_ns");
        try (var files = Files.list(Path.of(args[0]))) {
            for (var file : files.filter(p -> p.toString().endsWith(".bin")).sorted().toList()) {
                byte[] raw = Files.readAllBytes(file);
                String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw));
                try (var input = new DataInputStream(new ByteArrayInputStream(raw))) {
                    int count = input.readInt();
                    int width = input.readInt();
                    var x = new double[count][width];
                    var y = new double[count];
                    for (int i = 0; i < count; i++) {
                        for (int j = 0; j < width; j++) x[i][j] = input.readDouble();
                        y[i] = input.readDouble();
                    }
                    if (input.read() != -1) throw new IllegalArgumentException("trailing bytes");
                    var result = ScientificEquationSearch.discoverWithOptions(x, y, options);
                    long start = System.nanoTime();
                    var baseline = LegacyExtrapolationSelection.extended(width, result.ranked(), result.parsimonious(), x, y);
                    long baselineTime = System.nanoTime() - start;
                    start = System.nanoTime();
                    var adaptive = result.selectForExtrapolation(x, y);
                    long adaptiveTime = System.nanoTime() - start;
                    System.out.println(file.getFileName().toString().replace(".bin", "") + "\t" + hash
                            + "\t" + result.ranked().size() + "\t" + baseline.equals(adaptive) + "\t" + expression(baseline) + "\t" + expression(adaptive)
                            + "\t" + baselineTime + "\t" + adaptiveTime);
                }
            }
        }
    }

    private static String expression(Optional<RankedEquation> selected) {
        return selected.map(r -> r.model().expression().replaceAll("\\bx([0-9]+)\\b", "x_$1")
                .replace("^", "**")).orElse("");
    }
}
