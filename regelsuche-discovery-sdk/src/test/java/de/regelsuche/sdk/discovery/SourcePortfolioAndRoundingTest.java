package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.EquationSearchResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

/** SDK regression plus the seed/arm worker for the published prospective transfer panel. */
class SourcePortfolioAndRoundingTest {
    private static final EquationSearchOptions STANDARD = EquationSearchOptions.standard();

    @Test
    void reproducesSmallFractionsOnIndependentFitSubsetsAndAllTargetIntervals() {
        var x = rows(7852, 96, 1.4);
        ToDoubleFunction<double[]> law = r -> 2./3 + 3./7 * r[0] * r[1];
        var y = Arrays.stream(x).mapToDouble(r -> Math.rint(10000 * law.applyAsDouble(r)) / 10000).toArray();
        var options = STANDARD.withRoundedRationalLaws(.00005).withExactObservedPolynomials();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var recovered = result.roundedRationalLaw().orElseThrow().model();
        assertTrue(result.observedPolynomialLaw().isEmpty());
        for (var point : rows(8397, 100, 4)) assertEquals(law.applyAsDouble(point), recovered.predict(point), 1e-13);
        assertTrue(RegelsucheDiscovery.discoverEquationsWithOptions(x, y, STANDARD).roundedRationalLaw().isEmpty());
        y[12] += .001;
        assertTrue(RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options).roundedRationalLaw().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> options.withRoundedRationalLaws(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> options.withRoundedRationalLaws(-1));
    }

    @Test
    void ambiguousAxesAndInaccurateFractionsCannotSupplyAUniqueRoundedLaw() {
        var x = rows(331, 96, 1.3);
        var options = STANDARD.withRoundedRationalLaws(1e-8);
        for (var row : x) row[1] = row[0];
        var y = Arrays.stream(x).mapToDouble(r -> r[0] / 3).toArray();
        assertTrue(RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options).roundedRationalLaw().isEmpty());
        var irrational = Arrays.stream(x).mapToDouble(r -> Math.sqrt(2)*r[0]).toArray();
        assertTrue(RegelsucheDiscovery.discoverEquationsWithOptions(x, irrational, options).roundedRationalLaw().isEmpty());
    }

    @Test
    void choosesAmongIndependentSourcesUsingOnlyTargetMeasurements() {
        int seed = 8041;
        var sources = sources(seed, true);
        var x = rows(8791, 48, 1.4);
        var y = Arrays.stream(x).mapToDouble(r -> Math.tanh(source(seed, 0, r))).toArray();
        var options = STANDARD.withTransferSources(sources).withResidualRefinement();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var model = result.best().orElseThrow().model();
        assertEquals("composed_source_law", model.family());
        for (var point : rows(6443, 30, 3)) assertEquals(Math.tanh(source(seed, 0, point)), model.predict(point), 1e-8);
        var singleColumn = new double[48][1];
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquationsWithOptions(singleColumn, y, options));
        assertThrows(IllegalArgumentException.class, () -> STANDARD.withTransferSources(Collections.nCopies(17, sources.getFirst())));
    }

    private static double[][] rows(long seed, int count, double extent) {
        var random = new SplittableRandom(seed);
        double[][] rows = new double[count][3];
        for (var row : rows) for (int i = 0; i < row.length; i++) row[i] = random.nextDouble(-extent, extent);
        return rows;
    }

    private static double source(int seed, int index, double[] r) {
        double scale = .75 + new SplittableRandom(seed).nextDouble(.75);
        return switch (index) {
            case 0 -> scale*r[0]*r[1]+Math.sin(r[2]);
            case 1 -> r[0]+r[1];
            case 2 -> Math.sin(r[0])+r[2]*r[2];
            case 3 -> r[0]*r[2]-.4*r[1];
            default -> throw new IllegalArgumentException("unknown source");
        };
    }

    private static List<EquationSearchResult> sources(int seed, boolean relevant) {
        var result = new ArrayList<EquationSearchResult>();
        for (int index : List.of(relevant ? 0 : 3, 1, 2)) {
            var x = rows(12341L*seed + index, 192, 1.4);
            var y = Arrays.stream(x).mapToDouble(row -> source(seed, index, row)).toArray();
            result.add(RegelsucheDiscovery.discoverEquationsWithOptions(x, y, STANDARD));
        }
        Collections.rotate(result, Math.floorMod(seed, 3));
        return result;
    }

    private static double[] targets(int seed, int task, double[][] x, long noiseSeed) {
        var random = new SplittableRandom(noiseSeed);
        return Arrays.stream(x).mapToDouble(r -> switch (task) {
            case 0 -> Math.tanh(source(seed, 0, r));
            case 1 -> source(seed, 0, r)*r[1];
            case 2 -> r[0]*r[1]+.5*r[2]*r[2];
            case 3 -> random.nextDouble(-1, 1);
            default -> throw new IllegalArgumentException("unknown target");
        }).toArray();
    }

    /** Run each seed and arm in a separate one-core JVM with an external wall limit. */
    public static void main(String[] args) {
        int seed = Integer.parseInt(args[0]);
        String arm = args[1];
        var options = STANDARD.withResidualRefinement();
        long started = System.nanoTime();
        if (!arm.equals("none")) options = options.withTransferSources(sources(seed, arm.equals("sources")));
        long acquisition = System.nanoTime() - started;
        for (int task = 0; task < 4; task++) {
            long stream = seed*38291L + 4*task;
            var x = rows(stream, 48, 1.4);
            var y = targets(seed, task, x, stream+1);
            long queryStart = System.nanoTime();
            var model = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options).best().orElseThrow().model();
            long queryTime = System.nanoTime() - queryStart;
            var check = rows(stream+2, 256, 2.6);
            var truth = targets(seed, task, check, stream+3);
            double worst = 0;
            for (int i = 0; i < check.length; i++) {
                worst = Math.max(worst, Math.abs(model.predict(check[i])-truth[i])/Math.max(1, Math.abs(truth[i])));
            }
            boolean withinBudget = queryTime + acquisition <= 45_000_000_000L;
            System.out.println(String.join("\t", Integer.toString(seed), arm, Integer.toString(task),
                    Long.toString(acquisition), Long.toString(queryTime), Boolean.toString(withinBudget),
                    Double.toString(worst), Boolean.toString(withinBudget && worst <= 1e-6), model.expression()));
        }
    }
}
