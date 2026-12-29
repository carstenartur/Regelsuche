import java.nio.file.Path;
import java.util.Comparator;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/** Check whether the first exported weight really is the earliest main-thread event. */
public final class Boundary {
    public static void main(String[] args) throws Exception {
        System.out.println("block,count,first_weight,subsequent_max,first_method");
        for (String file:args) {
            var path=Path.of(file);
            var samples=RecordingFile.readAllEvents(path).stream()
                .filter(e -> e.getEventType().getName().equals("jdk.ObjectAllocationSample"))
                .filter(e -> e.getThread().getJavaName().equals("main"))
                .filter(e -> e.getStackTrace()!=null && e.getStackTrace().getFrames().stream()
                    .map(f -> f.getMethod()).anyMatch(m -> m.getType().getName().equals("qualification.Series")
                        && m.getName().equals("series")))
                .sorted(Comparator.comparing(RecordedEvent::getStartTime)).toList();
            var first=samples.getFirst();
            long max=samples.stream().skip(1).mapToLong(e -> e.getLong("weight")).max().orElseThrow();
            System.out.printf("%s,%d,%d,%d,%s%n",path.getFileName().toString().replace(".jfr",""),
                samples.size(),first.getLong("weight"),max,
                first.getStackTrace().getFrames().getFirst().getMethod().getName());
        }
    }
}
