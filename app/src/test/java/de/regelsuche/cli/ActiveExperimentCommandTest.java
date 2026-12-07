package de.regelsuche.cli;

import de.regelsuche.export.DefaultTransformationExportService;
import de.regelsuche.graph.InMemoryExpressionGraphStore;
import de.regelsuche.inventory.InMemoryRuleInventoryRepository;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ActiveExperimentCommandTest {
    @Test
    void routesTheExperimentSubcommand() {
        var bytes = new ByteArrayOutputStream();
        var router = new CliRouter(new PrintStream(bytes), new InMemoryExpressionGraphStore(),
                new InMemoryRuleInventoryRepository(), new DefaultTransformationExportService(), true);
        assertEquals(0, router.run(new String[]{"domains", "experiment", "--help"}));
        assertTrue(bytes.toString().contains("TRAIN.csv MENU.csv BUDGET SEED"));
    }
}
