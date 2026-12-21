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

/** Replay the proposal with the provider cap before common refitting. */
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
        var sources=new java.util.HashMap<String,JointBlockCandidates.Rule>();
        for (String line:Files.readAllLines(Path.of("rules.tsv"))) {
            var fields=line.split("\t");
            var f=Arrays.stream(fields).skip(1).map(JointBlockCandidates.Transform::valueOf).toList();
            sources.put(fields[0],new JointBlockCandidates.Rule(f.get(0),f.get(1),f.get(2),f.get(3)));
        }
        var warm=new JointBlockCandidates(sources);
        var cold=new JointBlockCandidates();
        String line;
        System.out.println("id\tarm\ttrain\texternal\tstatus\tsystems\tunits\tformula");
        while ((line=reader.readLine())!=null) {
            var fields=line.split("\t");
            if (sources.containsKey(fields[0])) throw new IllegalStateException("overlapping source");
            var train=Matrix.read(fields[1]);
            var ids=ValidationDesign.split(train.x)[0];
            var c=new EquationCandidateContext(Arrays.stream(ids).mapToObj(i->train.x[i]).toArray(double[][]::new),
                    Arrays.stream(ids).mapToDouble(i->train.y[i]).toArray(),List.of(),EquationCandidateBudget.standard());
            for (var provider:List.of(cold,warm)) {
                var g=provider.generate(c);
                var e=g.evidence().orElseThrow();
                var f=g.proposals().isEmpty() ? null : g.proposals().getFirst();
                System.out.println(String.join("\t",fields[0],provider==warm ? "warm" : "cold",
                        ""+(f!=null && train.passes(f)),""+(f!=null && Matrix.read(fields[2]).passes(f)),
                        e.status(),""+e.counters().get("systems"),""+e.consumedUnits(),f==null ? "-" : f.expression()));
            }
        }
    }
}
