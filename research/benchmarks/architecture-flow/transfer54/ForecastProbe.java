package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class ForecastProbe {
    private static long cpu() {
        return ProcessHandle.current().info().totalCpuDuration().orElseThrow().toNanos();
    }

    public static void main(String[] args) throws java.io.IOException {
        var frozen = TransferLibrary.parse(Files.readString(Path.of("library.tsv")));
        try (var files = Files.list(Path.of("train"))) {
            for (var f : files.sorted().toList()) {
                var rows = Train.read(f);
                var t = Train.read(Path.of("test").resolve(f.getFileName()));
                int p = rows[0].length - 1;
                double[][] x = Arrays.stream(rows).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
                double[] y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
                var out = new StringBuilder();
                boolean diagnostic = args.length == 1 && args[0].equals("menu");
                var menu = TransferFit.menu(frozen.select(FormulaLanguage.unrestricted(),18));
                for (int i = 0; i < (diagnostic ? menu.size() : 2); i++) {
                    long start = cpu();
                    var formula = diagnostic ? TransferFit.fit(x,y,menu.get(i)) :
                            (i == 0 ? TransferLibrary.empty() : frozen).predictModel(x,y);
                    var pred = Arrays.stream(t).mapToDouble(formula::applyAsDouble).toArray();
                    double seconds = (cpu()-start)*1e-9;
                    if (seconds > 45 || !Arrays.stream(pred).allMatch(Double::isFinite)) throw new AssertionError();
                    out.append(seconds).append('\t').append(Arrays.toString(pred)).append('\t')
                            .append(formula.expression()).append('\n');
                }
                Files.writeString(Path.of(diagnostic ? "menu" : "pred",f.getFileName()+".tsv"),out);
            }
        }
    }
}
