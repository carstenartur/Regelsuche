import de.regelsuche.sdk.discovery.EquationSearchRequest;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** External, single-threaded Java SDK control for the 30 chamber curves. */
public final class JvmBaseline {
    private static final ThreadMXBean CLOCK = ManagementFactory.getThreadMXBean();
    private static final long BUDGET_MS = 1500;
    private static final int STAGES = 21;
    private record Row(int level, double x, double y) {}
    private record Trial(double prediction, long cpuNanos, String status) {}

    private JvmBaseline() {}

    private static Map<String, List<Row>> read(Path source) throws IOException {
        List<String> lines = Files.readAllLines(source, StandardCharsets.UTF_8);
        if (!lines.getFirst().equals("sensor,level,x,y,n")) throw new IOException("Unexpected header");
        Map<String, List<Row>> curves = new LinkedHashMap<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] fields = line.split(",", -1);
            if (fields.length != 5 || !fields[4].equals("400") || !fields[0].matches("g[0-4]\\.ID[0-5]"))
                throw new IOException("Unexpected data row: " + line);
            var row = new Row(Integer.parseInt(fields[1]), Double.parseDouble(fields[2]), Double.parseDouble(fields[3]));
            var list = curves.computeIfAbsent(fields[0], k -> new ArrayList<>());
            if (!Double.isFinite(row.x) || !Double.isFinite(row.y)
                    || !list.isEmpty() && (row.level <= list.getLast().level || row.x <= list.getLast().x))
                throw new IOException("Expected finite values in increasing order");
            list.add(row);
        }
        if (curves.isEmpty() || curves.values().stream().anyMatch(rows -> rows.size() != STAGES))
            throw new IOException("Expected " + STAGES + " stages per sensor");
        return curves;
    }

    private static String trainingRows(List<Row> rows, int held) {
        var csv = new StringBuilder();
        int remaining = 0;
        int count = 0;
        for (int i = 0; i < rows.size(); i++) {
            if (i == held) continue;
            int index = remaining++;
            if (index == 3 || index == 7 || index == 11 || index == 15) continue;
            Row row = rows.get(i);
            csv.append(row.x).append(',').append(row.y).append('\n');
            count++;
        }
        if (count != 16 || remaining != 20) throw new IllegalStateException("Split mismatch");
        return csv.toString();
    }

    private static long now() {
        long value = CLOCK.getCurrentThreadCpuTime();
        if (value < 0) throw new IllegalStateException("Thread CPU clock unavailable");
        return value;
    }

    private static Trial run(String csv, double x) {
        long start = now();
        var result = EquationSearchRequest.parse("SYMBOLIC_REGRESSION", Map.of(), BUDGET_MS, 5000, false)
                .fit(csv, 1024, 16);
        // Execute the selected evaluator directly, without round-tripping its display string.
        double[] input = {x};
        double prediction = Double.NaN;
        if (result.bestFormula().isPresent()) {
            prediction = result.bestFormula().orElseThrow().applyAsDouble(input);
        } else {
            var best = result.run().result().best();
            if (best.isPresent()) prediction = best.orElseThrow().model().predict(input);
        }
        long cpu = now() - start;
        if (cpu < 0) throw new IllegalStateException("CPU clock went backwards");
        // Even a finite answer is ineligible if the whole call ran beyond the common cap.
        String status = cpu > BUDGET_MS * 1_000_000L ? "timeout" : Double.isFinite(prediction) ? "ok" : "missing";
        return new Trial(prediction, cpu, status);
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected path to curves.csv");
        if (!CLOCK.isCurrentThreadCpuTimeSupported()) throw new IllegalStateException("Thread CPU clock unavailable");
        if (!CLOCK.isThreadCpuTimeEnabled()) CLOCK.setThreadCpuTimeEnabled(true);
        var curves = read(Path.of(args[0]));
        for (int j = 0; j < 3; j++) {
            var warm = new ArrayList<Row>();
            for (int i = -10; i <= 10; i++) warm.add(new Row(i, i, 1 + i * 0.9 + j * 0.001 * i * i));
            System.err.println("Synthetic warmup " + run(trainingRows(warm, 10), 0));
        }
        System.out.println("sensor,level,prediction,cpuUs,status");
        for (var entry : curves.entrySet()) {
            var rows = entry.getValue();
            for (int held = 1; held < rows.size() - 1; held++) {
                Row test = rows.get(held);
                Trial t = run(trainingRows(rows, held), test.x);
                String value = Double.isFinite(t.prediction) ? Double.toString(t.prediction) : "";
                System.out.println(entry.getKey() + "," + test.level + "," + value + ","
                        + Math.ceilDiv(t.cpuNanos, 1000L) + "," + t.status);
            }
            if (System.out.checkError()) throw new IOException("Output write failed");
            System.err.println("Finished " + entry.getKey());
        }
    }
}
