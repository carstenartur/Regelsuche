package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

public final class WitnessProbe {
    public static void main(String[] args) throws Exception {
        System.out.println("dataset,operations,max_delta,admission");
        try (var files = Files.list(Path.of("witness"))) {
            for (var file : files.filter(f -> f.toString().endsWith(".search")).sorted().toList()) {
                var name = file.getFileName().toString().replace(".search","");
                var rows = Train.read(Path.of("data",name+".csv"));
                int p = rows[0].length-1;
                var x = Arrays.stream(rows).map(r -> Arrays.copyOf(r,p)).toArray(double[][]::new);
                var y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
                var test = Train.read(Path.of("test",name+".csv"));
                var all = Stream.concat(Arrays.stream(x),Arrays.stream(test)).toArray(double[][]::new);
                var ref = Files.readAllLines(Path.of("witness",name+".pred"));
                if (ref.size()!=all.length) throw new AssertionError();
                String source = Files.readString(file);
                var program = FormulaWitness.compile(source.substring(source.indexOf("limit 8192\n")+11),p);
                double delta = 0;
                for (int i=0; i<all.length; i++)
                    delta = Math.max(delta,Math.abs(program.evaluate(all[i])-Double.parseDouble(ref.get(i))));
                String reason;
                try {
                    var plan = SearchFlow.parse(source);
                    var trace = new SearchTrace();
                    var leaders = trace.run(() -> plan.fit(x,y));
                    reason = leaders.entries().size()>1 ? "accepted" : trace.events().stream()
                            .filter(e -> e.stage().startsWith("offer/")).findFirst().orElseThrow().reason();
                } catch (IllegalArgumentException ex) {
                    reason = ex.getMessage();
                }
                System.out.println(name+","+program.operations()+","+delta+","+reason);
            }
        }
    }
}
