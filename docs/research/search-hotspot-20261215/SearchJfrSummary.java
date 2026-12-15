import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;

public final class SearchJfrSummary {
    private record Span(Instant begin, Instant end, long thread) { }
    public static void main(String[] args) throws Exception {
        var spans = new ArrayList<Span>();
        try (var recording = new RecordingFile(Path.of(args[0]))) {
            while (recording.hasMoreEvents()) {
                RecordedEvent event = recording.readEvent();
                if (event.getEventType().getName().equals("regelsuche.SearchProfileRun")) {
                    spans.add(new Span(event.getStartTime(), event.getEndTime(), event.getThread().getJavaThreadId()));
                }
            }
        }
        System.out.println("Scope: " + (spans.isEmpty() ? "search-containing stacks" : spans.size() + " recorded search intervals"));
        for (String eventName : List.of("jdk.ExecutionSample", "jdk.ObjectAllocationSample")) {
            long total = 0;
            long seen = 0;
            long truncated = 0;
            var leaf = new HashMap<String, Long>();
            var app = new HashMap<String, Long>();
            var owner = new HashMap<String, Long>();
            var detail = new HashMap<String, Long>();
            var hashes = new HashMap<String, Long>();
            try (var recording = new RecordingFile(Path.of(args[0]))) {
                while (recording.hasMoreEvents()) {
                    RecordedEvent event = recording.readEvent();
                    if (!event.getEventType().getName().equals(eventName) || event.getStackTrace() == null) continue;
                    var stack = new ArrayList<String>();
                    for (RecordedFrame frame : event.getStackTrace().getFrames()) {
                        stack.add(frame.getMethod().getType().getName() + "." + frame.getMethod().getName());
                    }
                    long thread = eventName.equals("jdk.ExecutionSample")
                        ? event.getThread("sampledThread").getJavaThreadId() : event.getThread().getJavaThreadId();
                    if (spans.isEmpty()) {
                        if (!contains(stack, "BestFirstSearchStrategy.")) continue;
                    } else if (spans.stream().noneMatch(s -> s.thread() == thread
                            && !event.getStartTime().isBefore(s.begin()) && !event.getStartTime().isAfter(s.end()))) continue;
                    long weight = eventName.equals("jdk.ExecutionSample") ? 1 : event.getLong("weight");
                    seen++;
                    if (event.getStackTrace().isTruncated()) truncated++;
                    total += weight;
                    leaf.merge(stack.getFirst(), weight, Long::sum);
                    stack.stream().filter(s -> s.startsWith("de.regelsuche.")).findFirst()
                        .ifPresent(s -> app.merge(s, weight, Long::sum));
                    owner.merge(owner(stack), weight, Long::sum);
                    detail.merge(detail(stack), weight, Long::sum);
                    if (contains(stack, "ExpressionCanonicalizer.sha256")) hashes.merge(owner(stack), weight, Long::sum);
                }
            }
            System.out.printf("%s: %d captured search events, total weight %d, truncated stacks %d%n", eventName, seen, total, truncated);
            print("owners (exclusive)", owner, total, 25);
            print("work (exclusive; formatting > hashing > matching)", detail, total, 25);
            print("sha256 callers (inclusive subset)", hashes, total, 25);
            print("top application leaves", app, total, 30);
            print("top all leaves", leaf, total, 25);
        }
    }
    private static boolean contains(List<String> stack, String text) { return stack.stream().anyMatch(s -> s.contains(text)); }
    private static String owner(List<String> stack) {
        if (contains(stack, "AstRewriteTransformationEngine.")) return "rule-enumerator";
        if (contains(stack, "ExpressionScorer.")) return "score";
        if (contains(stack, "BestFirstSearchStrategy$ValueIdentitySession.")) return "value-identity";
        if (contains(stack, "PriorityQueue.")) return "frontier";
        if (contains(stack, "SearchState.<init>")) return "state-lineage-validation";
        if (contains(stack, "SearchMemory") || contains(stack, "TranspositionTable")) return "memory";
        return "search-other";
    }
    private static String detail(List<String> stack) {
        if (contains(stack, "de.regelsuche.parse.")) return "parse/format";
        if (contains(stack, "ExpressionCanonicalizer.sha256")) return "identity-hash/hex";
        if (contains(stack, "ExpressionCanonicalizer.") || contains(stack, "ExprValueFactory.") || contains(stack, "PolynomialNormalizer.")) return "identity/canonicalization";
        if (contains(stack, "de.regelsuche.assumption.") || stack.stream().anyMatch(s -> s.startsWith("de.regelsuche.") && s.endsWith(".matches"))) return "matching/guards";
        if (contains(stack, "ExpressionScorer.")) return "scoring";
        if (contains(stack, "PriorityQueue.")) return "frontier";
        if (contains(stack, "AstRewriteTransformationEngine.")) return "rewrite-construction/other";
        if (contains(stack, "SearchState.")) return "state-lineage";
        return "other";
    }
    private static void print(String label, Map<String, Long> counts, long total, int limit) {
        System.out.println(label);
        counts.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(limit)
            .forEach(e -> System.out.printf("  %9d %6.2f%% %s%n", e.getValue(), 100.0 * e.getValue() / total, e.getKey()));
    }
}
