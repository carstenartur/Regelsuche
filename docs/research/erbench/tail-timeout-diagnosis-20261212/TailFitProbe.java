import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.ByteArrayOutputStream;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.ToDoubleFunction;
import java.util.zip.GZIPOutputStream;

/** Fixed training-only runtime probe, with no external observations or reference formulas. */
public final class TailFitProbe {
    private TailFitProbe() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 3) throw new IllegalArgumentException("TRAIN OUTPUT full|30000");
        long began = System.nanoTime();
        var thread = ManagementFactory.getThreadMXBean();
        long mainId = Thread.currentThread().threadId();
        var stopped = new AtomicBoolean();
        var sampler = Thread.ofPlatform().daemon().start(() -> {
            try {
                while (!stopped.get()) {
                    Thread.sleep(1000);
                    if (stopped.get()) break;
                    var info = thread.getThreadInfo(mainId, 20);
                    if (info == null) break;
                    var line = new StringBuilder("SAMPLE\t").append(System.nanoTime() - began)
                            .append('\t').append(thread.getThreadCpuTime(mainId));
                    for (var frame : info.getStackTrace()) line.append('\t').append(frame);
                    System.out.println(line);
                }
            } catch (InterruptedException stoppedNormally) {
                Thread.currentThread().interrupt();
            }
        });
        try {
            boolean limited = args[2].equals("30000");
            if (!limited && !args[2].equals("full")) throw new IllegalArgumentException("fixed arm required");
            var deadline = limited ? EquationSearchDeadline.afterMillis(30_000) : EquationSearchDeadline.unlimited();
            emit("ENTRY_NANOS", System.nanoTime() - began);
            emit("JVM_UPTIME_MILLIS", ManagementFactory.getRuntimeMXBean().getUptime());
            var training = Path.of(args[0]);
            var output = Path.of(args[1]);
            double[][] x;
            double[] y;
            try (var input = new DataInputStream(Files.newInputStream(training))) {
                int rows = input.readInt(), columns = input.readInt();
                if (rows < 8 || columns < 1 || columns > 64 || Files.size(training) != 8L + 8L * rows * (columns + 1)) {
                    throw new IllegalArgumentException("invalid training matrix");
                }
                x = new double[rows][columns];
                y = new double[rows];
                for (int i = 0; i < rows; i++) {
                    for (int j = 0; j < columns; j++) x[i][j] = input.readDouble();
                    y[i] = input.readDouble();
                }
            }
            emit("PREPARATION_NANOS", System.nanoTime() - began);
            emit("ROWS", x.length);
            emit("COLUMNS", x[0].length);
            emit("TRAINING_SHA256", digest(Files.readAllBytes(training)));
            var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                    .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                    .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                    .withSharedSubexpressions().withTranslatedResponses();
            var config = new EquationSearchConfiguration(options, EquationProviderConfiguration.none());
            long start = System.nanoTime(), cpuStart = thread.getCurrentThreadCpuTime();
            emit("SEARCH_STARTED_NANOS", start - began);
            var run = limited ? RegelsucheDiscovery.discoverConfiguredEquations(x, y, config, deadline)
                    : RegelsucheDiscovery.discoverConfiguredEquations(x, y, config);
            long returned = System.nanoTime();
            emit("SEARCH_NANOS", returned - start);
            emit("SEARCH_CPU_NANOS", thread.getCurrentThreadCpuTime() - cpuStart);
            emit("TERMINATION", run.evidence().termination());
            emit("DEADLINE_TERMINATION", deadline.termination());
            var result = run.result();
            var selected = result.parsimonious().or(result::best).orElseThrow().model();
            emit("CANDIDATES", result.ranked().size());
            for (var stage : result.diagnostics().stages()) {
                System.out.println("STAGE\t" + stage.generator() + "\t" + stage.elapsedNanos());
            }
            var portfolio = new StringBuilder();
            for (var candidate : result.ranked()) {
                var model = candidate.model();
                portfolio.append(b64(model.expression())).append('\t').append(model.family())
                        .append('\t').append(digest(predictions(model::predict, x))).append('\n');
            }
            Files.createDirectories(output);
            byte[] portfolioBytes = portfolio.toString().getBytes(StandardCharsets.UTF_8);
            try (var gzip = new GZIPOutputStream(Files.newOutputStream(output.resolve("portfolio.tsv.gz"), StandardOpenOption.CREATE_NEW))) {
                gzip.write(portfolioBytes);
            }
            emit("PORTFOLIO_SHA256", digest(portfolioBytes));
            byte[] predictions = predictions(selected::predict, x);
            Files.write(output.resolve("training-native.bin"), predictions, StandardOpenOption.CREATE_NEW);
            emit("SELECTED_FAMILY", selected.family());
            emit("SELECTED_EXPRESSION_BASE64", b64(selected.expression()));
            emit("SELECTED_PREDICTIONS_SHA256", digest(predictions));
            var nativeProgram = selected.nativeProgram();
            emit("NATIVE_AVAILABLE", nativeProgram.isPresent());
            if (nativeProgram.isPresent()) {
                byte[] encoded = RegelsucheDiscovery.encodeNativeProgram(nativeProgram.orElseThrow(), x[0].length);
                Files.write(output.resolve("predictor.rnp"), encoded, StandardOpenOption.CREATE_NEW);
                byte[] replayed = predictions(RegelsucheDiscovery.decodeNativeProgram(encoded).program(), x);
                emit("NATIVE_TRANSPORT_EQUAL", java.util.Arrays.equals(predictions, replayed));
            }
            emit("EXPORT_NANOS", System.nanoTime() - returned);
            emit("GC_MILLIS", ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(bean -> Math.max(0, bean.getCollectionTime())).sum());
            emit("HEAP_USED_BYTES", ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed());
            emit("TOTAL_DRIVER_NANOS", System.nanoTime() - began);
            emit("COMPLETE", true);
        } finally {
            stopped.set(true);
            sampler.interrupt();
        }
    }

    private static void emit(String key, Object value) { System.out.println(key + "\t" + value); }
    private static String b64(String text) { return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8)); }
    private static String digest(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
    private static byte[] predictions(ToDoubleFunction<double[]> function, double[][] x) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(x.length);
            for (var row : x) out.writeLong(Double.doubleToLongBits(function.applyAsDouble(row)));
        }
        return bytes.toByteArray();
    }
}
