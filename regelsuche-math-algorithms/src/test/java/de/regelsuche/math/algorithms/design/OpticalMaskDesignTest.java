package de.regelsuche.math.algorithms.design;

import static de.regelsuche.math.algorithms.design.MeasurementDesign.Goal.CHEAPEST_ROBUST;
import static de.regelsuche.math.algorithms.design.MeasurementDesignTest.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.scalar.ExactRational;
import java.util.List;
import org.junit.jupiter.api.Test;

class OpticalMaskDesignTest {
    @Test void allPhysicalOrientationsDetermineTheCost() {
        for (int length : new int[]{9, 10, 11, 12}) {
            var source = OpticalMaskDesign.allWords(length, OpticalMaskDesign.singleFlips(length));
            var table = source.prepare(work());
            long classes = table.states().stream().map(MeasurementDesign.State::target).distinct().count();
            long spectra = table.states().stream().map(MeasurementDesign.State::baseline).distinct().count();
            assertEquals(switch (length) { case 9 -> 1; case 12 -> 8; default -> 0; }, classes - spectra);
            var optimum = search(source, CHEAPEST_ROBUST, 2, ZERO).plan().orElseThrow();
            assertEquals(switch (length) { case 9 -> 1; case 12 -> 2; default -> 0; }, optimum.cost());
        }
    }

    @Test void balancedTwinsDefeatEverySingleFlipTogetherButAPairFlipSeparatesThem() {
        int x = word("+---++-++");
        int y = word("+--+---++");
        var nine = OpticalMaskDesign.catalogue(9, List.of(1), List.of(x,y)).prepare(work());
        assertEquals(nine.states().get(0).baseline(), nine.states().get(1).baseline());
        assertEquals(ExactRational.ONE, nine.states().get(0).readings().getFirst());
        assertEquals(ExactRational.integer(9), nine.states().get(1).readings().getFirst());
        var balanced = List.of(x | ((511 ^ x) << 9), y | ((511 ^ y) << 9));
        var singles = OpticalMaskDesign.catalogue(18, OpticalMaskDesign.singleFlips(18), balanced);
        var table = singles.prepare(work());
        // Direct oracle for the complete vector: each one-position flip has square 4 in a balanced word.
        assertEquals(table.states().get(0).baseline(), table.states().get(1).baseline());
        for (var state : table.states())
            assertTrue(state.readings().stream().allMatch(value -> value.equalsInteger(4)));
        var report = search(singles, CHEAPEST_ROBUST, 1, ZERO);
        assertEquals(MeasurementDesign.Status.NO_ROBUST_PLAN, report.status());
        assertTrue(report.fullCatalogueAlias().isPresent());
        var doubleFlip = OpticalMaskDesign.catalogue(18, List.of(1 | (1 << 3)), balanced);
        var plan = search(doubleFlip, CHEAPEST_ROBUST, 1, ZERO).plan().orElseThrow();
        assertEquals(ExactRational.integer(16), plan.gap().orElseThrow());
    }

    private static int word(String signs) {
        int value = 0;
        for (int i = 0; i < signs.length(); i++) if (signs.charAt(i) == '-') value |= 1 << i;
        return value;
    }
}
