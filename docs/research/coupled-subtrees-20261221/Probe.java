package de.regelsuche.math.algorithms.scientific;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Isolated proposal diagnostics, irrespective of the shared portfolio allowance. */
public class Probe {
    record Matrix(double[][] x, double[] y) {
        static Matrix read(String path) throws IOException {
            try (var in = new DataInputStream(Files.newInputStream(Path.of(path)))) {
                int n = in.readInt(), d = in.readInt();
                if (n < 1 || n > 1024 || d < 1 || d > 8) throw new IOException("matrix shape");
                var x = new double[n][d];
                var y = new double[n];
                for (int i=0; i<n; i++) {
                    for (int j=0; j<d; j++) x[i][j] = in.readDouble();
                    y[i] = in.readDouble();
                }
                return new Matrix(x,y);
            }
        }

        boolean passes(ScientificFormula f) {
            for (int i=0; i<y.length; i++) {
                double v = f.applyAsDouble(x[i]);
                if (!Double.isFinite(v) || Math.abs(v-y[i]) > 1e-8 + 1e-6*Math.abs(y[i])) return false;
            }
            return true;
        }
    }

    public static void main(String[] args) throws IOException {
        var reader = new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        String line;
        System.out.println("id\tsource\tcount\thits\tvetoes\tstatus\tused");
        while ((line = reader.readLine()) != null) {
            var fields = line.split("\t");
            var train = Matrix.read(fields[1]);
            var ids = ValidationDesign.split(train.x)[0];
            var c = new EquationCandidateContext(Arrays.stream(ids).mapToObj(i -> train.x[i]).toArray(double[][]::new),
                    Arrays.stream(ids).mapToDouble(i -> train.y[i]).toArray(),List.of(),EquationCandidateBudget.standard());
            for (EquationCandidateProvider p : List.<EquationCandidateProvider>of(
                    new NestedDecompositionCandidates(),NestedDecompositionCandidates.guarded(),new CoupledSubtreeCandidates())) {
                var generation = p.generate(c);
                var e = generation.evidence().orElseThrow();
                var test = Matrix.read(fields[2]);
                System.out.printf("%s\t%s\t%d\t%d\t%d\t%s\t%d%n",fields[0],p.id(),generation.proposals().size(),
                        generation.proposals().stream().filter(test::passes).count(),e.counters().getOrDefault("rangeRejected",0L),
                        e.status(),e.consumedUnits());
            }
        }
    }
}
