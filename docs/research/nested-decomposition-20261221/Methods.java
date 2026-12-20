package de.regelsuche.math.algorithms.scientific;

import java.io.*;
import java.util.*;
import java.util.function.ToDoubleFunction;
import java.nio.charset.StandardCharsets;

public class Methods {
    record Data(double[][] x, double[] y) {
        static Data read(String path) throws IOException {
            try (var in = new DataInputStream(new BufferedInputStream(new FileInputStream(path)))) {
                int n = in.readInt(), d = in.readInt();
                if (n < 1 || n > 1024 || d < 1 || d > 9) throw new IOException("unexpected shape");
                double[][] x = new double[n][d];
                double[] y = new double[n];
                for (int i = 0; i < n; i++) {
                    for (int j = 0; j < d; j++) x[i][j] = in.readDouble();
                    y[i] = in.readDouble();
                }
                return new Data(x,y);
            }
        }
        boolean passes(ToDoubleFunction<double[]> f) {
            for (int i = 0; i < y.length; i++) {
                double v = f.applyAsDouble(x[i]);
                if (!Double.isFinite(v) || Math.abs(v-y[i]) > 1e-8 + 1e-6 * Math.abs(y[i])) return false;
            }
            return true;
        }
    }

    public static void main(String[] args) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        System.out.println("key\tmethod\trows\tproposals\trawHits\tfitted\tfittedHits\tranked\trankedHits\tstatus");
        while ((line = reader.readLine()) != null) {
            var fields = line.split("\t");
            var train = Data.read(fields[1]);
            if (train.x[0].length > 8) continue;
            int[][] folds = ValidationDesign.split(train.x);
            double[][] x = Arrays.stream(folds[0]).mapToObj(i -> train.x[i]).toArray(double[][]::new);
            double[] y = Arrays.stream(folds[0]).mapToDouble(i -> train.y[i]).toArray();
            for (String method : args) {
                var provider = switch (method) {
                    case "chain" -> NestedDecompositionCandidates.chains(7);
                    case "balanced" -> new NestedDecompositionCandidates();
                    case "flat","unary","noRatio","all" -> new NestedDecompositionCandidates(
                            new NestedDecompositionCandidates.Limits(method.equals("flat") ? 0 : 8, 8, 1536,
                                    !method.equals("unary"), !method.equals("noRatio"), false));
                    default -> throw new IllegalArgumentException(method);
                };
                var budget = EquationCandidateBudget.standard();
                var raw = provider.propose(new EquationCandidateContext(x,y,List.of(),budget));
                var fits = EquationCandidatePipeline.fit(List.of(), x, y, Optional.empty(), List.of(provider),
                        budget, new SearchDiagnostics(true));
                var ranked = ModelValidation.rank(fits.models(), train.x, train.y, folds[1], folds[2], () -> {});
                var test = Data.read(fields[2]);
                System.out.printf("%s\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%s%n",
                        fields[0], method, y.length, raw.size(), raw.stream().filter(f -> test.passes(f::applyAsDouble)).count(),
                        fits.models().size(), fits.models().stream().filter(m -> test.passes(m::predict)).count(),
                        ranked.size(), ranked.stream().filter(r -> test.passes(r.model()::predict)).count(), fits.termination());
            }
        }
    }
}
