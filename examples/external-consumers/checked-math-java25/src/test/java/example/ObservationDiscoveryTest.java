package example;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ObservationDiscoveryTest {
    @Test void externalConsumerDiscoversAndIndependentlyChecksSixSourceModels() {
        var rows = ObservationDiscovery.run();
        assertEquals(6, rows.size());
        assertEquals("EQUAL_THROUGH_DEGREE", rows.get(0).outcome());
        assertEquals("SEPARATING_OBSERVABLE", rows.get(1).outcome());
        assertEquals("SEPARATING_OBSERVABLE", rows.get(2).outcome());
        for (int index = 3; index < rows.size(); index++) {
            assertEquals("COMPLETE", rows.get(index).outcome());
            assertTrue(rows.get(index).fullTruthTableAnalysisWork() > rows.get(index).searchWork());
        }
        assertEquals(128, rows.get(3).candidates());
        assertEquals(128, rows.get(4).candidates());
        assertEquals(4, rows.get(5).candidates());
        for (var row : rows) {
            assertTrue(row.searchWork() > row.independentVerificationWork());
            assertTrue(row.independentVerificationWork() > 0);
        }
    }
}
