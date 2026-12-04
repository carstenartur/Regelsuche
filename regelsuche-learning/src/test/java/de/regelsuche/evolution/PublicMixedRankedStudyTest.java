package de.regelsuche.evolution;

import static de.regelsuche.evolution.HornerTransferStudyTest.JSON;
import static de.regelsuche.evolution.HornerTransferStudyTest.writeJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** The previous public MIXED panel with a crossed order-by-search comparison. */
@EnabledIfSystemProperty(named = "ranked.mixed.output", matches = ".+")
class PublicMixedRankedStudyTest {
    private static final int DEADLINE = 524_288;
    private static final EvolutionGenome INVENTORY = TraceStrategyTransferExample.inventory();

    enum Arm {
        GREEDY_INVENTORY(false, false), GREEDY_LEARNED(false, true),
        FRONTIER_INVENTORY(true, false), FRONTIER_LEARNED(true, true);
        final boolean frontier;
        final boolean learned;
        Arm(boolean frontier, boolean learned) { this.frontier = frontier; this.learned = learned; }
    }

    record Costs(long read, long acquisition, long formation, long load, long rankPreparation) {}
    record Prepared(PairedTacticStudyTest.Engine engine, Costs costs) {}

    private static Prepared prepare(Arm arm, Path research) throws Exception {
        long read = 0;
        long acquisition = 0;
        long formation = 0;
        long ranks = 0;
        LearnedPrimitiveOrdering ordering;
        if (arm.learned) {
            var corpus = PrimitiveOrderingStudyTest.corpus(research);
            assertEquals(26, corpus.tasks().size());
            var fit = LearnedPrimitiveOrdering.fit(INVENTORY, corpus.tasks());
            assertEquals(26L, fit.lessons().stream().filter(LearnedPrimitiveOrdering.Lesson::solved).count());
            ordering = LearnedPrimitiveOrdering.load(INVENTORY, fit.model());
            read = corpus.readWork();
            acquisition = fit.acquisitionWork();
            formation = fit.formationWork();
        } else {
            ordering = LearnedPrimitiveOrdering.untrained(INVENTORY);
        }
        PairedTacticStudyTest.Query query;
        if (arm.frontier) {
            var frontier = ordering.exploring();
            ranks = frontier.preparationWork();
            query = task -> new PairedTacticStudyTest.Sample(0, frontier.solve(task));
        } else {
            query = task -> new PairedTacticStudyTest.Sample(0, ordering.solve(task));
        }
        var setup = new PairedTacticStudyTest.Setup(Math.addExact(read, acquisition), 0, ordering.loadWork(),
            Math.addExact(formation, ranks));
        return new Prepared(new PairedTacticStudyTest.Engine(query, setup),
            new Costs(read, acquisition, formation, ordering.loadWork(), ranks));
    }

    @Test void compareCrossedPrimitiveArmsOnPublicMixedOnly() throws Exception {
        Path out = Files.createDirectory(Path.of(System.getProperty("ranked.mixed.output")));
        var research = Path.of(System.getProperty("regelsuche.repositoryRoot"), "docs", "research");
        var inputs = HornerTransferCases.mixedPanel(IntervalTransferCases.MIXED_SEED).stream()
            .map(input -> new PairedTacticCases.Input(PairedTacticCases.Family.A, input.index(),
                new PairedTacticCases.Stratum(input.distributed(), input.topology().ordinal(), 8192),
                input.source(), input.nodeBound())).toList();
        assertEquals(1024, inputs.size());
        int rotation = Integer.parseInt(System.getProperty("ranked.mixed.rotation"));
        assertTrue(rotation == 0 || rotation == 1);
        var arms = List.of(Arm.values());
        var summaries = new TreeMap<String,PairedTacticStudyTest.Summary>();
        var setupCosts = new TreeMap<String,Costs>();
        var paths = new TreeMap<String,List<PairedTacticStudyTest.Step>>();
        for (var arm : rotation == 0 ? arms : arms.reversed()) {
            var prepared = prepare(arm, research);
            var engine = prepared.engine();
            setupCosts.put(arm.name(), prepared.costs());
            long clock = engine.setup().total();
            int solved = 0;
            int onTime = 0;
            try (var writer = Files.newBufferedWriter(out.resolve(arm.name() + ".jsonl"))) {
                for (var input : inputs) {
                    var row = PairedTacticStudyTest.run(engine, input, clock, paths);
                    assertTrue(row.learnedSchemas().isEmpty());
                    clock = row.completedAt();
                    if (row.solved()) {
                        solved++;
                        if (clock <= DEADLINE) onTime++;
                    }
                    writer.write(JSON.writeValueAsString(row));
                    writer.newLine();
                }
            }
            summaries.put(arm.name(), new PairedTacticStudyTest.Summary(engine.setup(), onTime, solved, clock));
        }
        writeJson(out.resolve("summary.json"), new TreeMap<>(Map.of("deadline", DEADLINE, "arms", summaries)));
        writeJson(out.resolve("setup.json"), setupCosts);
        writeJson(out.resolve("paths.json"), paths);
    }
}
