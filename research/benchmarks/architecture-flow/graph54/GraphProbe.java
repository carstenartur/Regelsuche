package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

/** Reference-only replay. Never pass these models to the forecasting arms. */
public final class GraphProbe {
    public static void main(String[] args) throws Exception {
        System.out.println("dataset,operations,max_delta,admission,direct,cpu,allocated,heap");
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
                String source = Files.readString(file).replace("limit 8192\n","");
                SearchResources.within(Long.MAX_VALUE, () -> {
                    var plan = SearchFlow.parse(source);
                    var trace = new SearchTrace();
                    var leaders = trace.run(() -> plan.fit(x,y));
                    if (leaders.entries().size()!=2) throw new AssertionError(name+trace.events());
                    var model = leaders.entries().getLast().formula();
                    double delta = 0;
                    for (int i=0; i<all.length; i++)
                        delta = Math.max(delta,Math.abs(model.applyAsDouble(all[i])-Double.parseDouble(ref.get(i))));
                    var used = SearchResources.usage();
                    if (used.cpuNanos()>45_000_000_000L || !Double.isFinite(delta)) throw new AssertionError(name);
                    System.out.println(name+","+model.exactOperationCount()+","+delta+",accepted,"+
                            model.directOperationCount()+","+used.cpuNanos()*1e-9+","+used.allocatedBytes()+","+used.heapBytes());
                    return true;
                });
            }
        }
    }
}
