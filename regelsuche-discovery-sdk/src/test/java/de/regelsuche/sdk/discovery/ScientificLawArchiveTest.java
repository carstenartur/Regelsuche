package de.regelsuche.sdk.discovery;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive;
import de.regelsuche.math.algorithms.scientific.ScientificLawArchive.Unit;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class ScientificLawArchiveTest {
    @Test
    void retrievesAConvertedSourceWithAnExtraAnonymousColumnThroughTheOrdinarySdk() {
        var time = new Unit("time", 1, 0);
        var length = new Unit("length", 1, 0);
        var centi = new Unit("length", .01, 0);
        var shifted = new Unit("time", 2, 1);
        var units = List.of(centi, Unit.ANONYMOUS, shifted);
        var u = ScientificFormula.input(0);
        var v = ScientificFormula.input(1);
        var f = u.sin().multiply(v).add(u.multiply(v).cos());
        var model = new EquationModel("reference", f.expression(), 7, 0, f);
        var entry = new ScientificLawArchive.Entry("experiment", List.of(time, length), model);
        var query = new ScientificLawArchive.Query(new ScientificLawArchive(List.of(entry)), units, 8, 2);
        var x = new double[96][3];
        var random = new SplittableRandom(5369);
        for (var row : x) {
            row[0] = random.nextDouble(-180, 180);
            row[1] = random.nextDouble(-1, 1);
            row[2] = random.nextDouble(-2, 1);
        }
        var y = Arrays.stream(x).mapToDouble(r -> Math.tanh(f.applyAsDouble(new double[]{2*r[2]+1, .01*r[0]}))).toArray();
        var options = EquationSearchOptions.standard().withTransferArchive(query).withOutputPowers();
        var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
        var winner = result.best().orElseThrow().model();
        assertTrue(winner.family().startsWith("archive/experiment/[2, 0]"), winner::family);
        assertEquals(Math.tanh(f.applyAsDouble(new double[]{3.5, 2.8})), winner.predict(new double[]{280, -12, 1.25}), 1e-13);
        assertTrue(winner.formula().isPresent());
        var factorUnits = List.of(centi, new Unit("current", .1, 4), shifted);
        var factorQuery = new ScientificLawArchive.Query(query.archive(), factorUnits, 8, 2);
        var product = Arrays.stream(x).mapToDouble(r ->
                f.applyAsDouble(new double[]{2*r[2]+1, .01*r[0]}) * (.1*r[1]+4)).toArray();
        var composed = RegelsucheDiscovery.discoverEquationsWithOptions(x, product, options.withTransferArchive(factorQuery))
                .best().orElseThrow().model();
        assertTrue(composed.family().startsWith("archive/experiment/[2, 0]"), composed::family);
        assertEquals(f.applyAsDouble(new double[]{3.5, 2.8}) * 2.8, composed.predict(new double[]{280, -12, 1.25}), 1e-13);
        var incompatible = new ScientificLawArchive.Query(query.archive(), Collections.nCopies(3, Unit.ANONYMOUS), 8, 2);
        var cold = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options.withTransferArchive(incompatible));
        assertTrue(cold.ranked().stream().noneMatch(candidate -> candidate.model().family().startsWith("archive/")));
        assertThrows(IllegalArgumentException.class, () -> new ScientificLawArchive(List.of(entry, entry)));
        assertThrows(IllegalArgumentException.class, () -> new ScientificLawArchive.Query(query.archive(), units, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Unit("", .01, 0));
        assertThrows(IllegalArgumentException.class, () -> RegelsucheDiscovery.discoverEquationsWithOptions(
                x, y, options.withTransferArchive(new ScientificLawArchive.Query(query.archive(), List.of(centi), 1, 1))));
    }
}
