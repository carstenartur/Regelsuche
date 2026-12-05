package example;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.sdk.optimization.MeasurementPlanning;
import de.regelsuche.sdk.optimization.MeasurementPlanning.Light;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.BitSet;
import java.util.List;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;
import org.junit.jupiter.api.Test;

class MeasurementPlanningConsumerTest {
    @Test void selectMicrophonePairsAndScoreHeldOutMeasurements() {
        int[][] training = {{2, 0}, {11, 0}, {20, 0}};
        var plan = MeasurementPlanning.selectColumns(training, 1, 100);
        assertEquals(List.of(0), plan.selected());
        assertEquals(9, plan.score().gap());
        int[][] heldOut = {{0, 4}, {10, 4}};
        var score = MeasurementPlanning.scoreColumns(heldOut, new int[]{plan.selected().getFirst()});
        assertEquals(10, score.gap());
        assertEquals(0, score.aliasedPairs());
    }

    @Test void distinguishProvenFocusCoverageFromAnIncumbent() {
        var tiles = bits(63);
        var frames = List.of(bits(15), bits(19), bits(44));
        var exact = MeasurementPlanning.minimumCover(tiles, frames, 100);
        assertEquals("MINIMUM", exact.status().name());
        assertEquals(List.of(1, 2), exact.selected());
        var limited = MeasurementPlanning.minimumCover(tiles, frames, 1);
        assertEquals("SEARCH_LIMIT", limited.status().name());
        assertEquals(List.of(0, 1, 2), limited.selected());
    }

    private static BitSet bits(long mask) {
        return BitSet.valueOf(new long[]{mask});
    }

    @Test void computeAnExactDitherContrast() {
        // Two sets of parallel observations in series give 1/2 + 1/3.
        int[][] observations = {{2, -2, 0}, {-2, 5, -3}, {0, -3, 3}};
        var variance = MeasurementPlanning.maximumContrast(observations, new int[]{0, 1, 2});
        assertEquals(BigInteger.valueOf(5), variance.numerator());
        assertEquals(BigInteger.valueOf(6), variance.denominator());
    }

    @Test void selectSixCalibratedLightsFromEight() {
        var lights = List.of(light("a", 15, 0, 20), light("b", 0, 15, 20),
            light("c", -15, 0, 20), light("d", 0, -15, 20), light("e", 12, 16, 15),
            light("f", -16, 12, 15), light("g", -12, -16, 15), light("h", 16, -12, 15));
        var search = MeasurementPlanning.selectLights(lights);
        assertEquals(28, search.subsets());
        assertEquals(16, search.robust());
        var best = search.best().orElseThrow();
        assertEquals(6, best.lightIds().size());
        assertEquals("205/3", best.worstInverseInfinityNorm().toString());
    }

    private static Light light(String id, int x, int y, int z) {
        // Each measured component is expressed in units of 1/25.
        var unit = new BigDecimal("0.04");
        return Light.decimal(id, unit.multiply(BigDecimal.valueOf(x)),
            unit.multiply(BigDecimal.valueOf(y)), unit.multiply(BigDecimal.valueOf(z)));
    }

    @Test void publishedMeasurementSignaturesExposeOnlyJdkAndSdkTypes() throws Exception {
        String api = MeasurementPlanning.class.getName();
        var artifact = Path.of(MeasurementPlanning.class.getProtectionDomain()
            .getCodeSource().getLocation().toURI());
        var text = new StringWriter();
        var output = new PrintWriter(text, true);
        var jdeps = ToolProvider.findFirst("jdeps").orElseThrow();
        int status = jdeps.run(output, output, "--api-only", "--ignore-missing-deps",
            "-verbose:class", "-filter:none", "-include", Pattern.quote(api) + "(\\$.*)?", artifact.toString());
        assertEquals(0, status, text::toString);
        var types = text.toString().lines().map(String::strip).filter(row -> row.startsWith(api))
            .map(row -> row.split("\\s+")).filter(columns -> columns.length >= 3 && columns[1].equals("->"))
            .map(columns -> columns[2]).distinct().toList();
        assertFalse(types.isEmpty(), text::toString);
        var leaks = types.stream().filter(type -> !isPublicContractType(type)).toList();
        assertTrue(leaks.isEmpty(), () -> "Measurement API exposes " + leaks);
    }

    private static boolean isPublicContractType(String type) {
        String packageName = type.substring(0, type.lastIndexOf('.'));
        return type.startsWith("java.") || packageName.equals(MeasurementPlanning.class.getPackageName())
            || type.equals("de.regelsuche.api.StableApi");
    }
}
