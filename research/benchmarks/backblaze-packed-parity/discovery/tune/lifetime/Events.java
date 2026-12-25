package tuning;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import jdk.jfr.consumer.*;

/** Keep method-level evidence only, no environment or host data from the recording. */
public class Events {
    private static boolean relevant(RecordedMethod method) {
        String owner = method.getType().getName();
        return owner.equals("tuning.CompactPREFERRED") || owner.equals("tuning.Guarded")
            || owner.equals("com.backblaze.erasure.ReedSolomon");
    }

    public static void main(String[] args) throws Exception {
        var spans = new ArrayList<RecordedEvent>();
        var jit = new ArrayList<RecordedEvent>();
        try (var recording = new RecordingFile(Path.of(args[0]))) {
            while (recording.hasMoreEvents()) {
                var e = recording.readEvent();
                switch (e.getEventType().getName()) {
                    case "study.Interval" -> spans.add(e);
                    case "jdk.Compilation", "jdk.Deoptimization" -> {
                        if (relevant(e.getValue("method"))) jit.add(e);
                    }
                }
            }
        }
        spans.sort(Comparator.comparing(RecordedEvent::getStartTime));
        jit.sort(Comparator.comparing(RecordedEvent::getEndTime));
        if (spans.size() != (args.length == 2 ? Integer.parseInt(args[1]) : 129)) throw new AssertionError(spans.size());
        Instant start = spans.getFirst().getStartTime();
        System.out.println("kind,start_ns,end_ns,through_call,method,compile_id,level,osr,reason");
        for (var s : spans) {
            System.out.printf("interval,%d,%d,%d,,,,,%n",delta(start,s.getStartTime()),
                delta(start,s.getEndTime()),s.getInt("calls"));
        }
        for (var e : jit) {
            RecordedMethod method = e.getValue("method");
            boolean compilation = e.getEventType().getName().equals("jdk.Compilation");
            int calls = -1;
            for (var s : spans) {
                if (!e.getEndTime().isBefore(s.getStartTime()) && !e.getEndTime().isAfter(s.getEndTime())) {
                    calls = s.getInt("calls");
                    break;
                }
            }
            System.out.printf("%s,%d,%d,%d,%s.%s,%d,%s,%s,%s%n",e.getEventType().getName(),
                delta(start,e.getStartTime()),delta(start,e.getEndTime()),calls,
                method.getType().getName(),method.getName(),e.getInt("compileId"),
                compilation ? e.getValue("compileLevel").toString() : "",
                compilation ? e.getValue("isOsr").toString() : "",
                compilation ? "" : e.getString("reason"));
        }
    }

    static long delta(Instant start, Instant time) {
        return Duration.between(start,time).toNanos();
    }
}
