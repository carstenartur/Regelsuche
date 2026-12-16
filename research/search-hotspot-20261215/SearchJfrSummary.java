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
        Path path = Path.of(args[0]);
        var spans = readSpans(path);
        System.out.println("Scope: " + (spans.isEmpty() ? "search-containing stacks" : spans.size() + " recorded search intervals"));
        for (String eventName : List.of("jdk.ExecutionSample", "jdk.ObjectAllocationSample")) {
            summarize(path, spans, eventName);
        }
    }

    private static List<Span> readSpans(Path path) throws Exception {
        var spans = new ArrayList<Span>();
        try (var recording = new RecordingFile(path)) {
            while (recording.hasMoreEvents()) {
                RecordedEvent event = recording.readEvent();
                if (event.getEventType().getName().equals("regelsuche.SearchProfileRun")) {
                    spans.add(new Span(event.getStartTime(), event.getEndTime(), event.getThread().getJavaThreadId()));
                }
            }
        }
        return spans;
    }

    private static void summarize(Path path, List<Span> spans, String eventName) throws Exception {
        var summary = new Summary();
        try (var recording = new RecordingFile(path)) {
            while (recording.hasMoreEvents()) {
                RecordedEvent event = recording.readEvent();
                if (!event.getEventType().getName().equals(eventName) || event.getStackTrace() == null) continue;
                var stack = stackOf(event);
                long thread = eventName.equals("jdk.ExecutionSample")
                    ? event.getThread("sampledThread").getJavaThreadId() : event.getThread().getJavaThreadId();
                if (!inScope(spans, event, thread, stack)) continue;
                long weight = eventName.equals("jdk.ExecutionSample") ? 1 : event.getLong("weight");
                summary.add(event, stack, weight);
            }
        }
        summary.printSummary(eventName);
    }

    private static List<String> stackOf(RecordedEvent event) {
        var stack = new ArrayList<String>();
        for (RecordedFrame frame : event.getStackTrace().getFrames()) {
            stack.add(frame.getMethod().getType().getName() + "." + frame.getMethod().getName());
        }
        return stack;
    }

    private static boolean inScope(List<Span> spans, RecordedEvent event, long thread, List<String> stack) {
        if (spans.isEmpty()) return contains(stack, "BestFirstSearchStrategy.");
        return spans.stream().anyMatch(s -> s.thread() == thread
            && !event.getStartTime().isBefore(s.begin()) && !event.getStartTime().isAfter(s.end()));
    }

    private static final class Summary {
        private long total;
        private long seen;
        private long truncated;
        private final Map<String, Long> leaf = new HashMap<>();
        private final Map<String, Long> app = new HashMap<>();
        private final Map<String, Long> owner = new HashMap<>();
        private final Map<String, Long> detail = new HashMap<>();
        private final Map<String, Long> hashes = new HashMap<>();

        private void add(RecordedEvent event, List<String> stack, long weight) {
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

        private void printSummary(String eventName) {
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
