package de.regelsuche.evolution;

import static de.regelsuche.evolution.HornerTransferStudyTest.JSON;
import static de.regelsuche.evolution.HornerTransferStudyTest.writeJson;

import de.regelsuche.evolution.PairedTacticStudyTest.Engine;
import de.regelsuche.evolution.PairedTacticStudyTest.Row;
import de.regelsuche.evolution.PairedTacticStudyTest.Sample;
import de.regelsuche.evolution.PairedTacticStudyTest.Setup;
import de.regelsuche.evolution.PairedTacticStudyTest.Step;
import de.regelsuche.evolution.PrimitiveMethodSelector.Method;
import de.regelsuche.parse.ExpressionFormatter;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Evaluate independent cold streams, with source-only calibration and matched forced-method arms. */
@EnabledIfSystemProperty(named = "method.phase", matches = "development|final")
class PrimitiveMethodStudyTest {
    enum Arm { SHARED, NATIVE, GREEDY, ORDERED, ROUTED, FORCE_NATIVE, FORCE_ORDERED, BUDGET_ONLY, NO_FAILURES,
        CHALLENGED, CHALLENGE_NATIVE, CHALLENGE_ORDERED, SUPPORT, SUPPORT_NATIVE, SUPPORT_ORDERED }
    private static final List<Arm> STANDARD = List.of(Arm.SHARED,Arm.NATIVE,Arm.GREEDY,Arm.ORDERED,Arm.ROUTED,
        Arm.FORCE_NATIVE,Arm.FORCE_ORDERED,Arm.BUDGET_ONLY,Arm.NO_FAILURES);
    private static final List<Arm> CHALLENGES = List.of(Arm.CHALLENGED,Arm.CHALLENGE_NATIVE,Arm.CHALLENGE_ORDERED);
    private static final List<Arm> SUPPORTED = List.of(Arm.SUPPORT,Arm.SUPPORT_NATIVE,Arm.SUPPORT_ORDERED);
    private static final EvolutionGenome GENOME = TraceStrategyTransferExample.inventory();
    private static final String PROTOCOL = "sha256:5582e1c287b8efbacc47df27d544c012fce242890be5ec013d93cb4d95c50113";
    private static final String E_SEED = "892dcabf9fd24967009e225663940f62cc74010e";
    private static final long DEADLINE = 524_288;
    private static final Setup FREE = new Setup(0,0,0,0);

    private record Source(String panel, int index, String source, int target, int cap) {
        CheckedSchemaTaskSolver.Task task() {
            return new PairedTacticCases.Input(PairedTacticCases.Family.A,index,
                new PairedTacticCases.Stratum(0,0,cap),source,target).task();
        }
    }
    private record Calibration(List<Source> sources, Map<String,Long> prefixRead) {
        long readWork() { return prefixRead.values().stream().mapToLong(Long::longValue).sum(); }
    }
    private interface Policy { PrimitiveMethodSelector.Result solve(CheckedSchemaTaskSolver.Task task, Method forced); }
    private record Selection(Policy policy, Setup setup, Map<String,Object> receipt) {}
    private record Training(LearnedPrimitiveOrdering ordered, Setup orderedSetup, EnumMap<Arm,Selection> selectors, List<Arm> arms) {}

    private static Calibration calibration(Path research, int pairsPerStream) throws Exception {
        var sources = new ArrayList<Source>();
        var prefixRead = new TreeMap<String,Long>();
        for (String panel : List.of("A","B","C","D")) {
            boolean earlier = "A".equals(panel) || "B".equals(panel);
            int start = earlier ? 3 : 0;
            String previous = earlier ? "prospective-tactic-transfer" : "prospective-retained-tactics";
            Path ledger = research.resolve(previous).resolve("results").resolve(panel).resolve("BASE.jsonl.gz");
            long read = 0;
            try (var lines = new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(ledger)), StandardCharsets.UTF_8))) {
                for (int i = 0; i < start + pairsPerStream; i++) {
                    String line = lines.readLine();
                    if (line == null) throw new IllegalStateException("incomplete calibration prefix of " + panel);
                    read = Math.addExact(read,1L + line.getBytes(StandardCharsets.UTF_8).length);
                    if (i < start) continue;
                    var row = JSON.readTree(line);
                    if (row.required("index").asInt() != i) throw new IllegalStateException("wrong calibration order in " + panel);
                    sources.add(new Source(panel,i,row.required("source").asText(),row.required("target").asInt(),row.required("cap").asInt()));
                }
            }
            prefixRead.put(panel,read);
        }
        return new Calibration(List.copyOf(sources),prefixRead);
    }

    private static Selection selection(PrimitiveMethodSelector.Fit fit, Setup ordering, long read) {
        var loaded = PrimitiveMethodSelector.load(GENOME,fit.model());
        // fitWork contains the initial load for calibration. The deployed selector loads the order again.
        var setup = new Setup(ordering.acquisition(),Math.addExact(read,fit.work()),loaded.loadWork(),ordering.preparation());
        var receipt = new TreeMap<String,Object>(Map.of("fitWork",fit.work(),"loadWork",loaded.loadWork(),
            "decision",fit.model().decision(),"trials",fit.trials(),"setup",setup));
        return new Selection((task,forced) -> forced == null ? loaded.solve(task) : loaded.solveForced(task,forced),setup,receipt);
    }

    private static Map<String,Object> orderingReceipt(PrimitiveOrderingStudyTest.Corpus corpus, LearnedPrimitiveOrdering.Fit fit, long loadWork) {
        var lessons = new ArrayList<Map<String,Object>>();
        for (int i = 0; i < fit.lessons().size(); i++) {
            var proof = fit.lessons().get(i);
            var task = corpus.tasks().get(i);
            lessons.add(new TreeMap<>(Map.of("source",ExpressionFormatter.formatStructure(task.source()),
                "target",task.goal().maximumOutputScore(),"cap",task.budget().totalWork(),
                "solved",proof.solved(),"work",proof.work(),"rules",proof.rules())));
        }
        return new TreeMap<String,Object>(Map.of("sourceRead",corpus.readWork(),"acquisition",fit.acquisitionWork(),
            "formation",fit.formationWork(),"load",loadWork,"inventory",TypedLearnedMoveInventory.primitives(GENOME)
                .primitiveProviders().stream().map(p -> p.descriptor().id()).toList(),
            "orders",new TreeMap<>(fit.model().orders()),"lessons",lessons));
    }

    private static Training trainSupported(PrimitiveOrderingStudyTest.Corpus corpus, Path output) throws Exception {
        var fit = ProofSupportedOrdering.fit(GENOME,corpus.tasks());
        var ordered = fit.ordering();
        var loaded = ProofSupportedOrdering.load(GENOME,fit.model());
        var setup = new Setup(Math.addExact(corpus.readWork(),ordered.acquisitionWork()),0,loaded.loadWork(),
            Math.addExact(ordered.formationWork(),fit.formationWork()));
        var receipt = new TreeMap<String,Object>(Map.of("support",fit.model().support(),"lessons",fit.lessons(),
            "formationWork",fit.formationWork(),"loadWork",loaded.loadWork(),"setup",setup));
        var selection = new Selection((task,forced) -> forced == null ? loaded.solve(task) : loaded.solveForced(task,forced),setup,receipt);
        var selectors = new EnumMap<Arm,Selection>(Arm.class);
        for (Arm arm : SUPPORTED) selectors.put(arm,selection);
        writeJson(output.resolve("training.json"),new TreeMap<>(Map.of("ordering",orderingReceipt(corpus,ordered,loaded.orderingLoadWork()),
            "supported",receipt)));
        return new Training(null,null,selectors,SUPPORTED);
    }

    private static Training train(Path research, Path output, int pairsPerStream, boolean challenges, boolean support) throws Exception {
        var corpus = PrimitiveOrderingStudyTest.corpus(research);
        if (support) return trainSupported(corpus,output);
        var fit = LearnedPrimitiveOrdering.fit(GENOME,corpus.tasks());
        var ordered = LearnedPrimitiveOrdering.load(GENOME,fit.model());
        var setup = new Setup(Math.addExact(corpus.readWork(),fit.acquisitionWork()),0,ordered.loadWork(),fit.formationWork());
        var ordering = orderingReceipt(corpus,fit,ordered.loadWork());
        var calibration = calibration(research,pairsPerStream);
        var tasks = calibration.sources().stream().map(Source::task).toList();
        var training = new TreeMap<String,Object>(Map.of("ordering",ordering,"calibration",calibration));
        var selectors = new EnumMap<Arm,Selection>(Arm.class);
        if (challenges) {
            var chosen = selection(PrimitiveMethodSelector.fitWithBudgetChallenges(GENOME,fit.model(),tasks),setup,calibration.readWork());
            training.put("challenged",chosen.receipt());
            for (Arm arm : CHALLENGES) selectors.put(arm,chosen);
        } else {
            var routed = selection(PrimitiveMethodSelector.fit(GENOME,fit.model(),tasks),setup,calibration.readWork());
            var budget = selection(PrimitiveMethodSelector.fitBudgetOnly(GENOME,fit.model(),tasks),setup,calibration.readWork());
            var successfulOnly = selection(PrimitiveMethodSelector.fitSuccessfulOnly(GENOME,fit.model(),tasks),setup,calibration.readWork());
            training.put("routed",routed.receipt());
            training.put("budgetOnly",budget.receipt());
            training.put("successfulOnly",successfulOnly.receipt());
            for (Arm arm : List.of(Arm.ROUTED,Arm.FORCE_NATIVE,Arm.FORCE_ORDERED)) selectors.put(arm,routed);
            selectors.put(Arm.BUDGET_ONLY,budget);
            selectors.put(Arm.NO_FAILURES,successfulOnly);
        }
        writeJson(output.resolve("training.json"),training);
        return new Training(ordered,setup,selectors,challenges ? CHALLENGES : STANDARD);
    }

    private static Engine engine(Arm arm, Training training, List<Method> choices) {
        if (arm == Arm.SHARED || arm == Arm.NATIVE) {
            var nativeSolver = TypedLearnedMoveInventory.primitives(GENOME).newTaskSolver();
            return new Engine(task -> new Sample(0,(arm == Arm.SHARED ? nativeSolver.solveWithSharedNodeCounts(task)
                : nativeSolver.solveWithSharedNodeReceipts(task)).evidence()),new Setup(0,0,0,nativeSolver.preparationWork()));
        }
        if (arm == Arm.GREEDY || arm == Arm.ORDERED) {
            var order = arm == Arm.GREEDY ? LearnedPrimitiveOrdering.untrained(GENOME) : training.ordered();
            return new Engine(task -> new Sample(0,order.solve(task)),arm == Arm.GREEDY ? FREE : training.orderedSetup());
        }
        var selector = training.selectors().get(arm);
        return new Engine(task -> {
            Method forced = switch (arm) {
                case FORCE_NATIVE, CHALLENGE_NATIVE, SUPPORT_NATIVE -> Method.SHARED;
                case FORCE_ORDERED, CHALLENGE_ORDERED, SUPPORT_ORDERED -> Method.ORDERED;
                default -> null;
            };
            var result = selector.policy().solve(task,forced);
            choices.add(result.method());
            return new Sample(result.selectionWork(),result.evidence());
        },selector.setup());
    }

    private static void compare(Path out, String family, String seed, List<PairedTacticCases.Input> inputs, Training training,
            int rotation) throws Exception {
        Path dir = Files.createDirectory(out.resolve(family));
        var paths = new TreeMap<String,List<Step>>();
        var choices = new EnumMap<Arm,List<Method>>(Arm.class);
        var summaries = new EnumMap<Arm,PairedTacticStudyTest.Summary>(Arm.class);
        var arms = training.arms();
        for (var arm : rotation == 0 ? arms : arms.reversed()) {
            var directions = new ArrayList<Method>();
            var solver = engine(arm,training,directions);
            long clock = solver.setup().total();
            int timely = 0, solved = 0;
            try (var writer = Files.newBufferedWriter(dir.resolve(arm.name()+".jsonl"))) {
                for (var input : inputs) {
                    Row row = PairedTacticStudyTest.run(solver,input,clock,paths);
                    if (!row.learnedSchemas().isEmpty()) throw new IllegalStateException("unexpected symbolic schema in primitive proof");
                    clock = row.completedAt();
                    if (row.solved()) {
                        solved++;
                        if (clock <= DEADLINE) timely++;
                    }
                    writer.write(JSON.writeValueAsString(row));
                    writer.newLine();
                }
            }
            if (!directions.isEmpty()) {
                if (directions.size() != inputs.size()) throw new IllegalStateException("incomplete choices");
                choices.put(arm,directions);
            }
            summaries.put(arm,new PairedTacticStudyTest.Summary(solver.setup(),timely,solved,clock));
        }
        writeJson(dir.resolve("choices.json"),choices);
        writeJson(dir.resolve("paths.json"),paths);
        writeJson(dir.resolve("summary.json"),new TreeMap<>(Map.of("family",family,"freeze",seed,"deadline",DEADLINE,"arms",summaries)));
    }

    @Test void comparePaidMethodSelection() throws Exception {
        Path research = Path.of(System.getProperty("method.research"));
        HornerTransferStudyTest.readChecked(research.resolve("prospective-method-selection/protocol.md"),PROTOCOL);
        int rotation = Integer.parseInt(System.getProperty("method.rotation"));
        if (rotation != 0 && rotation != 1) throw new IllegalArgumentException("expected rotation 0 or 1");
        Path out = Files.createDirectory(Path.of(System.getProperty("method.output")));
        int pairsPerStream = Integer.parseInt(System.getProperty("method.pairsPerStream","8"));
        if (pairsPerStream != 8 && pairsPerStream != 2) throw new IllegalArgumentException("expected 2 or 8 pairs per panel");
        boolean challenges = Boolean.getBoolean("method.challenges");
        boolean support = Boolean.getBoolean("method.support");
        if (challenges && support) throw new IllegalArgumentException("choose a single supplementary study");
        var training = train(research,out,pairsPerStream,challenges,support);
        if ("development".equals(System.getProperty("method.phase"))) {
            compare(out,"MIXED",IntervalTransferCases.MIXED_SEED,RetainedTacticDevelopmentTest.panels().getFirst().inputs(),training,rotation);
            var e = LocalTransferCases.panel(E_SEED).stream().map(c -> new PairedTacticCases.Input(PairedTacticCases.Family.A,
                c.index(),new PairedTacticCases.Stratum(c.stages(),c.variant(),c.cap()),c.source(),c.target())).toList();
            compare(out,"E",E_SEED,e,training,rotation);
        } else {
            String seed = System.getProperty("method.freeze");
            if (seed == null || !seed.matches("[0-9a-f]{40}")) throw new IllegalArgumentException("expected full freeze SHA");
            compare(out,"F",seed,MethodTransferCases.panel(seed),training,rotation);
        }
    }
}
