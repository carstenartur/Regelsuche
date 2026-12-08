package de.regelsuche.search.strategy;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.canonical.ExpressionCanonicalizer;
import de.regelsuche.json.JsonReader;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.scoring.ExpressionScorer;
import de.regelsuche.search.SearchHeuristic;
import de.regelsuche.search.SearchProfile;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.AstRewriteTransformationEngines;
import de.regelsuche.transform.RewriteRule;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

class DepthSchedulingStudyTest {
    private record Case(String id, String source, SearchProblem.SearchTarget target, SearchHeuristic limits,
                        List<RewriteRule> rules, int candidates) { }
    private record Result(boolean reached, int visited, int depth, long cpu,
                          BestFirstSearchStrategy.GoalMetrics search, long successorCacheHits,
                          int replaySteps, long replayCandidates, long replayCpu, long endToEndCpu,
                          long endToEndWall, long allocatedBytes) {
        String workColumns() {
            return String.join("\t", Integer.toString(search.expandedStates()),
                    Integer.toString(search.generatedTransformations()), Integer.toString(search.enqueuedStates()),
                    Integer.toString(search.duplicatePrunes()), Long.toString(successorCacheHits),
                    Integer.toString(replaySteps), Long.toString(replayCandidates),
                    Long.toString(replayCpu), Long.toString(endToEndCpu),
                    Long.toString(endToEndWall), Long.toString(allocatedBytes));
        }
    }

    private enum Schedule {
        SYNTAX_CONTROL, DEPTH_SCHEDULED, PROFILE_CONTROL;

        BestFirstSearchStrategy strategy() {
            return switch (this) {
                case SYNTAX_CONTROL -> new BestFirstSearchStrategy(BestFirstSearchStrategy.IdentityPolicy.CONTINUATION_QUOTIENT_V1,
                        BestFirstSearchStrategy.TieOrder.SYNTAX_V1);
                case DEPTH_SCHEDULED -> (BestFirstSearchStrategy) SearchProfile.DEPTH_SCHEDULED_QUOTIENT.newStrategy();
                case PROFILE_CONTROL -> (BestFirstSearchStrategy) SearchProfile.QUOTIENT_DISCOVERY.newStrategy();
            };
        }
    }

    @Test
    void reachesTheDeepDistributiveFormWithoutGivingTheTargetToTheController() {
        var sample = positions("expand", 6, "a%d*(x+y)", "a%d*x+a%d*y", Set.of("ast_distribute_left_add"));
        var timer = ManagementFactory.getThreadMXBean();
        var control = run(sample, Schedule.SYNTAX_CONTROL, true, timer);
        var scheduled = run(sample, Schedule.DEPTH_SCHEDULED, true, timer);
        assertFalse(control.reached());
        assertEquals(0, control.replaySteps());
        assertEquals(0L, control.replayCandidates());
        assertTrue(scheduled.reached());
        assertEquals(6, scheduled.replaySteps());
        assertTrue(scheduled.replayCandidates() >= scheduled.replaySteps());
        assertTrue(scheduled.search().generatedTransformations() >= scheduled.search().enqueuedStates());
        assertEquals(SearchProfile.QUOTIENT_DISCOVERY.heuristic(), SearchProfile.DEPTH_SCHEDULED_QUOTIENT.heuristic());
    }

    @Test
    @EnabledIfSystemProperty(named = "depthSchedulingOutput", matches = ".+")
    void comparesPairedSchedulesAndIndependentlyReplaysSolutions() throws Exception {
        var timer = ManagementFactory.getThreadMXBean();
        assertTrue(timer.isCurrentThreadCpuTimeSupported());
        timer.setThreadCpuTimeEnabled(true);
        var output = Path.of(System.getProperty("depthSchedulingOutput")).toAbsolutePath();
        Files.createDirectories(output.getParent());
        try (var out = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            out.write("case\tschedule\trepetition\treached\tmax_depth\tvisited\tcpu_ns");
            if (Boolean.getBoolean("depthSchedulingWork")) {
                out.write("\texpanded\tgenerated\tenqueued\tduplicate_prunes\tsuccessor_cache_hits"
                        + "\treplay_steps\treplay_candidates\treplay_cpu_ns\tend_to_end_cpu_ns"
                        + "\tend_to_end_wall_ns\tthread_allocated_bytes");
            }
            out.newLine();
            for (var sample : historical()) compare(sample, false, timer, out);
            var cases = new ArrayList<Case>();
            for (int n = 4; n <= 7; n++) {
                cases.add(positions("factor", n, "a%d*x+a%d*y", "a%d*(x+y)", Set.of("ast_factor_common_left","ast_factor_common_right")));
                cases.add(positions("power", n, "(a%d^2)^3", "a%d^6", Set.of("ast_power_of_power")));
                cases.add(positions("expand", n, "a%d*(x+y)", "a%d*x+a%d*y", Set.of("ast_distribute_left_add")));
                cases.add(positions("difference", n, "a%d^2-y^2", "(a%d-y)*(a%d+y)", Set.of("ast_square_difference_factor")));
            }
            for (var sample : cases) compare(sample, false, timer, out);
            for (var sample : cases) compare(sample, true, timer, out);
        }
    }

    private static List<Case> historical() throws Exception {
        Path corpus = Path.of(System.getProperty("regelsuche.repositoryRoot", "."),
                "regelsuche-experiments/src/main/resources/de/regelsuche/benchmark/historical-rediscovery-corpus.json");
        byte[] bytes = Files.readAllBytes(corpus);
        assertEquals("53bff974a9ecb101b85e01f202d095fb2a99f5f33127ed7ec0e4ade2685ac422",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
        var cases = new ArrayList<Case>();
        var data = new JsonReader(new String(bytes, StandardCharsets.UTF_8)).readObject();
        for (Object entry : (List<?>) data.get("cases")) {
            var row = (Map<?, ?>) entry;
            String target = format((String) row.get("target"));
            var goal = "SYNTAX_EXACT".equals(row.get("targetRelation")) ? SearchProblem.SearchTarget.syntaxExact(target)
                    : SearchProblem.SearchTarget.valueEquivalent(target);
            int candidates = integer(row, "maxCandidatesPerState");
            cases.add(new Case((String) row.get("id"), format((String) row.get("source")), goal,
                    new SearchHeuristic(integer(row, "searchMaxDepth"), integer(row, "searchMaxVisitedStates"), 1,
                            integer(row, "maxExpandingSteps"), candidates, integer(row, "beamWidth")),
                    AstRewriteTransformationEngine.defaultRules(), Math.max(200, 2 * candidates)));
        }
        return cases;
    }

    private static void compare(Case sample, boolean blind, ThreadMXBean timer, BufferedWriter out) throws IOException {
        for (int pair = -1; pair < 3; pair++) {
            var schedules = Schedule.values();
            for (int arm = 0; arm < schedules.length; arm++) {
                Schedule schedule = schedules[Math.floorMod(pair + arm, schedules.length)];
                Result result = run(sample, schedule, blind, timer);
                if (pair < 0) continue;
                out.write(String.join("\t", (blind ? "blind-" : "") + sample.id, schedule.name(),
                        Integer.toString(pair), Boolean.toString(result.reached), Integer.toString(result.depth),
                        Integer.toString(result.visited), Long.toString(result.cpu)));
                if (Boolean.getBoolean("depthSchedulingWork")) out.write("\t" + result.workColumns());
                out.newLine();
            }
        }
    }

    private static Result run(Case sample, Schedule schedule, boolean blind, ThreadMXBean timer) {
        long allocationStart = allocatedBytes(timer);
        long wallStart = System.nanoTime();
        long setupStart = timer.getCurrentThreadCpuTime();
        var engine = AstRewriteTransformationEngines.production(sample.rules, 128, sample.candidates);
        var problem = new SearchProblem(sample.source, engine, new ExpressionScorer(),
                new ExpressionCanonicalizer(), sample.limits);
        if (!blind) problem = problem.withTarget(sample.target);
        var solver = schedule.strategy();
        long start = timer.getCurrentThreadCpuTime();
        var execution = solver.searchWithExecutionDiagnostics(problem);
        var diagnostics = execution.search();
        var result = diagnostics.states();
        long cpu = timer.getCurrentThreadCpuTime() - start;
        assertTrue(result.size() <= sample.limits.maxVisitedExpressions());
        var state = blind ? result.stream().filter(candidate -> candidate.expression().equals(sample.target.targetExpression()))
                .findFirst().orElse(null) : diagnostics.reachedState();
        long replayCpu = 0;
        long replayCandidates = 0;
        if (state != null) {
            long replayStart = timer.getCurrentThreadCpuTime();
            replayCandidates = replay(sample, state);
            replayCpu = timer.getCurrentThreadCpuTime() - replayStart;
        }
        int maxDepth = result.stream().mapToInt(SearchState::depth).max().orElseThrow();
        long endToEndCpu = timer.getCurrentThreadCpuTime() - setupStart;
        long endToEndWall = System.nanoTime() - wallStart;
        long allocationEnd = allocatedBytes(timer);
        return new Result(state != null, result.size(), maxDepth, cpu, diagnostics.metrics(),
                execution.quotient().successorCacheHits(), state == null ? 0 : state.depth(), replayCandidates,
                replayCpu, endToEndCpu, endToEndWall,
                allocationStart < 0 || allocationEnd < 0 ? -1 : allocationEnd - allocationStart);
    }

    private static long allocatedBytes(ThreadMXBean timer) {
        if (timer instanceof com.sun.management.ThreadMXBean allocations
                && allocations.isThreadAllocatedMemorySupported() && allocations.isThreadAllocatedMemoryEnabled()) {
            return allocations.getCurrentThreadAllocatedBytes();
        }
        return -1;
    }

    private static long replay(Case sample, SearchState state) {
        long candidates = 0;
        var ref = AstRewriteTransformationEngines.reference(sample.rules, 128, sample.candidates);
        for (int i = 0; i < state.depth(); i++) {
            var move = state.transformations().get(i);
            assertEquals(state.path().get(i+1), move.transformedExpression());
            var alternatives = ref.transform(state.path().get(i));
            candidates += alternatives.size();
            assertTrue(alternatives.contains(move));
        }
        return candidates;
    }

    private static Case positions(String family, int n, String from, String to, Set<String> ids) {
        var rules = AstRewriteTransformationEngine.defaultRules().stream().filter(r -> ids.contains(r.id())).toList();
        assertEquals(ids.size(), rules.size());
        return new Case(family + "-" + n, format(tuple(from, n)), SearchProblem.SearchTarget.syntaxExact(format(tuple(to, n))),
                new SearchHeuristic(n, 40, 1, n, 80, 16), rules, 200);
    }

    private static String tuple(String template, int n) {
        return IntStream.range(0,n).mapToObj(i -> template.replace("%d", Integer.toString(i)))
                .collect(Collectors.joining(",", "tuple(", ")"));
    }

    private static int integer(Map<?, ?> row, String key) { return ((Number) row.get(key)).intValue(); }
    private static String format(String text) { return ExpressionFormatter.format(new ExpressionParser().parseTerm(text)); }
}
