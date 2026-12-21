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
        boolean tight=args.length>0 && args[0].equals("tight");
        var reader = new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        String line;
        System.out.println("id\tarm\ttrain\texternal\tdepth\tstatus\tpresent\tsteps\tfits\tunits\tformula");
        while ((line = reader.readLine()) != null) {
            var fields = line.split("\t");
            var train = Matrix.read(fields[1]);
            var ids = ValidationDesign.split(train.x)[0];
            var c = new EquationCandidateContext(Arrays.stream(ids).mapToObj(i -> train.x[i]).toArray(double[][]::new),
                    Arrays.stream(ids).mapToDouble(i -> train.y[i]).toArray(),List.of(),tight ? new EquationCandidateBudget(768,63,10,12,20,20_000_000,32,6,4721) : EquationCandidateBudget.standard());
            for (var arm:tight ? List.of("expanded","tree") : List.of("forward","expanded","tree")) {
                var g=new InverseTreeCandidates(!arm.equals("forward"),!arm.equals("expanded")).generate(c);
                var e=g.evidence().orElseThrow();
                var f=g.proposals().isEmpty() ? null : g.proposals().getFirst();
                var fit=f==null ? null : ScientificFormulaFit.fit(f,c.measurements(),c.targets(),c.budget());
                System.out.println(String.join("\t",fields[0],arm,""+(f!=null && train.passes(f)),
                        ""+(f!=null && Matrix.read(fields[2]).passes(f)),""+(f==null ? 0 : f.depth()),
                        e.status(),""+(fit!=null && fit.model().isPresent()),""+e.counters().get("steps"),
                        ""+e.counters().get("fits"),""+e.consumedUnits(),f==null ? "-" : f.expression()));
            }
        }
    }
}
