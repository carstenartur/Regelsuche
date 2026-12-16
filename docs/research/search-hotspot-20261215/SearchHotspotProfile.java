import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.management.ThreadMXBean;
import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchProfile;
import de.regelsuche.search.memory.SearchMemory;
import de.regelsuche.search.strategy.BestFirstSearchStrategy;
import de.regelsuche.search.strategy.SearchProblem;
import de.regelsuche.search.strategy.SearchState;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.Transformation;
import java.lang.management.ManagementFactory;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import jdk.jfr.Configuration;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;

/** Scratch investigation: existing BenchmarkSuite inputs and unchanged best-first arm. */
public final class SearchHotspotProfile {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static volatile Object blackhole;
    @Name("regelsuche.SearchProfileRun")
    public static final class RunEvent extends Event { public int trial; }
    private record Workload(String id, String expression, SearchProfile preset) { }
    private static final Map<String, Workload> CASES = Map.of(
        "search-explosion", new Workload("search-explosion", "(x + a)*(x + b)*(x + c)", SearchProfile.EXHAUSTIVE_SMALL),
        "polynomial-product", new Workload("polynomial-product", "(x + 2)*(x + 3)", SearchProfile.DISCOVERY),
        "symbolic-square", new Workload("symbolic-square", "(x + a)^2", SearchProfile.DISCOVERY),
        "rational-product", new Workload("rational-product", "(a/b)*(c/d)", SearchProfile.TEACHING),
        "rational-cancel", new Workload("rational-cancel", "(x*y)/(x*z)", SearchProfile.TEACHING));

    public static void main(String[] args) throws Exception {
        Workload workload = CASES.get(args.length > 0 ? args[0] : "search-explosion");
        if (workload == null) throw new IllegalArgumentException("unknown workload");
        int warmups = args.length > 1 ? Integer.parseInt(args[1]) : 3;
        int trials = args.length > 2 ? Integer.parseInt(args[2]) : 7;
        String recordingPath = args.length > 3 ? args[3] : "";
        AstRewriteTransformationEngine engine = new AstRewriteTransformationEngine();
        ExpressionScorer scorer = new ExpressionScorer();
        ExpressionCanonicalizer canonicalizer = new ExpressionCanonicalizer();
        ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        bean.setThreadAllocatedMemoryEnabled(true);
        bean.setThreadCpuTimeEnabled(true);
        long thread = Thread.currentThread().threadId();
        System.out.println("config " + JSON.writeValueAsString(Map.of(
            "workload", workload, "heuristic", workload.preset().heuristic(),
            "strategy", "BestFirstSearchStrategy/EXACT_STATE_V1/HISTORICAL_HASH_V1",
            "engine", engine.getClass().getName(), "rules", engine.rules().size(),
            "memory", "fresh SearchMemory, as SearchBenchmark.run",
            "java", System.getProperty("java.runtime.version"),
            "vmFlags", ManagementFactory.getRuntimeMXBean().getInputArguments())));
        for (int i = 0; i < warmups; i++) blackhole = run(workload, engine, scorer, canonicalizer);
        Recording recording = null;
        if (!recordingPath.isEmpty()) {
            recording = new Recording(Configuration.getConfiguration("profile"));
            recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(1));
            recording.enable("jdk.ObjectAllocationSample").withStackTrace().with("throttle", "1000/s");
            recording.enable(RunEvent.class).withoutStackTrace();
            recording.start();
        }
        var samples = new ArrayList<Map<String, Object>>();
        BestFirstSearchStrategy.GoalSearchResult last = null;
        String expectedDigest = null;
        for (int i = 0; i < trials; i++) {
            RunEvent span = recording == null ? null : new RunEvent();
            if (span != null) { span.trial = i; span.begin(); }
            long allocated = bean.getThreadAllocatedBytes(thread);
            long cpu = bean.getCurrentThreadCpuTime();
            long wall = System.nanoTime();
            last = run(workload, engine, scorer, canonicalizer);
            wall = System.nanoTime() - wall;
            cpu = bean.getCurrentThreadCpuTime() - cpu;
            allocated = bean.getThreadAllocatedBytes(thread) - allocated;
            if (span != null) { span.end(); span.commit(); }
            blackhole = last;
            String digest = digest(last.states());
            if (expectedDigest != null && !expectedDigest.equals(digest)) throw new IllegalStateException("nondeterministic trace");
            expectedDigest = digest;
            var sample = Map.<String, Object>of("index", i, "wallNanos", wall, "cpuNanos", cpu,
                "allocatedBytes", allocated, "states", last.states().size(), "sha256", digest);
            samples.add(sample);
            System.out.println("sample " + JSON.writeValueAsString(sample));
        }
        if (recording != null) {
            recording.stop();
            recording.dump(Path.of(recordingPath));
            recording.close();
        }
        if (last == null) throw new IllegalArgumentException("at least one measured trial required");
        long replayStarted = System.nanoTime();
        int edges = replay(last.states());
        System.out.println("result " + JSON.writeValueAsString(Map.of(
            "metrics", last.metrics(), "status", last.status(), "sha256", expectedDigest,
            "replayedPrimitiveEdges", edges, "replayWallNanos", System.nanoTime() - replayStarted,
            "distinctExpressions", last.states().stream().map(SearchState::expression).distinct().count())));
    }

    private static BestFirstSearchStrategy.GoalSearchResult run(Workload workload,
            AstRewriteTransformationEngine engine, ExpressionScorer scorer, ExpressionCanonicalizer canonicalizer) {
        return new BestFirstSearchStrategy().searchWithDiagnostics(new SearchProblem(
            workload.expression(), engine, scorer, canonicalizer, workload.preset().heuristic())
            .withMemory(new SearchMemory()));
    }

    private static String digest(List<SearchState> states) throws Exception {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        for (SearchState state : states) {
            ObjectNode node = JSON.valueToTree(state);
            node.set("appliedRuleApplications", JSON.valueToTree(state.appliedRuleApplications().stream().sorted().toList()));
            sha.update(JSON.writeValueAsBytes(node));
            sha.update((byte) '\n');
        }
        return HexFormat.of().formatHex(sha.digest());
    }

    private static int replay(List<SearchState> states) {
        // Fresh, independent reference enumerator, never the measured engine or a search cache.
        AstRewriteTransformationEngine reference = new AstRewriteTransformationEngine();
        Map<String, List<Transformation>> cache = new HashMap<>();
        int edges = 0;
        for (SearchState state : states) {
            List<Transformation> steps = state.transformations();
            if (steps == null || steps.size() + 1 != state.path().size()) throw new IllegalStateException("missing lineage");
            for (int i = 0; i < steps.size(); i++) {
                Transformation step = steps.get(i);
                String source = state.path().get(i);
                if (!step.transformedExpression().equals(state.path().get(i + 1))
                        || !cache.computeIfAbsent(source, reference::transform).contains(step)) {
                    throw new IllegalStateException("independent replay failed at " + source);
                }
                edges++;
            }
        }
        return edges;
    }
}
