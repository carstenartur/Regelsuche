import de.regelsuche.math.algorithms.scientific.FormulaLeaders;
import de.regelsuche.math.algorithms.scientific.FormulaValidation;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.scientific.ScientificSearch;
import de.regelsuche.math.algorithms.scientific.SearchBudget;
import de.regelsuche.math.algorithms.scientific.SearchFlow;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Both choices pay for exactly the same fit. No hidden observations or reference equations are loaded. */
public final class UncertaintyTrial {
    private static final com.sun.management.OperatingSystemMXBean OS =
            (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private static final SearchFlow PLAN = new SearchFlow(1500, List.of(
            new SearchFlow.Step(SearchFlow.Operation.STRUCTURE, 750),
            new SearchFlow.Step(SearchFlow.Operation.POLYNOMIAL, 750))).withOperationLimit(31);

    private static String export(ScientificFormula f) {
        if (f.portableTree().isEmpty()) throw new IllegalStateException("Nonportable candidate");
        return f.expression().replaceAll("x([0-9]+)", "x_$1");
    }

    private record Rows(double[][] x, double[] y, double[] radius) {
        static Rows from(double[][] data, int first, int end) {
            var rows = Arrays.copyOfRange(data, first, end);
            int k = data[0].length - 2;
            return new Rows(Arrays.stream(rows).map(r -> Arrays.copyOf(r, k)).toArray(double[][]::new),
                    Arrays.stream(rows).mapToDouble(r -> r[k]).toArray(),
                    Arrays.stream(rows).mapToDouble(r -> r[k + 1]).toArray());
        }
    }

    private static void run(Path input) throws IOException {
        var data = Files.readAllLines(input).stream()
                .map(s -> Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray())
                .toArray(double[][]::new);
        int cutoff = 4 * data.length / 5;
        var fit = Rows.from(data, 0, cutoff);
        var lock = Rows.from(data, cutoff, data.length);
        long start = OS.getProcessCpuTime();
        var pool = PLAN.fit(fit.x, fit.y);
        long shared = OS.getProcessCpuTime() - start;
        var winner = export(pool.bestKnown().orElseThrow().formula());
        long baseline = OS.getProcessCpuTime() - start;
        long second = OS.getProcessCpuTime();
        var deadline = ScientificSearch.builder().cpuBudget(Duration.ofMillis(1200))
                .cpuScope(SearchBudget.CpuScope.PROCESS).build().budget().start();
        var probes = new ArrayList<double[]>();
        for (int i = 1; i < fit.x.length && probes.size() < 12; i++) {
            double[] p = new double[fit.x[0].length];
            for (int j = 0; j < p.length; j++) p[j] = (fit.x[i - 1][j] + fit.x[i][j]) / 2;
            if (Arrays.stream(fit.x).noneMatch(x -> Arrays.equals(x, p))) probes.add(p);
        }
        var bounds = new double[probes.size()];
        Arrays.fill(bounds, Arrays.stream(fit.radius).max().orElseThrow());
        var decision = FormulaValidation.check(pool.entries().stream().map(FormulaLeaders.Entry::formula).toList(),
                fit.x, fit.y, fit.radius, probes.toArray(double[][]::new), bounds, deadline)
                .confirm(lock.x, lock.y, lock.radius, deadline);
        var checked = decision.formula().map(UncertaintyTrial::export).orElse("");
        long validation = shared + (OS.getProcessCpuTime() - second);
        System.out.printf("%s\t%d\t%d\t%d\t%s\t%s\t%s%n", input.getFileName(), pool.entries().size(),
                baseline, validation, decision.status(), winner, checked);
    }

    public static void main(String[] args) throws IOException {
        try (var files = Files.list(Path.of("train"))) {
            for (var input : files.sorted().toList()) run(input);
        }
    }
}
