package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.IntStream;

/** Paired stage and structure selection on identical archives. No external model, outer label or archive oracle as input. */
public final class StableProbe {
    private static Map<String,FormulaLeaders.Entry> group(FormulaLeaders archive) {
        var result = new LinkedHashMap<String,FormulaLeaders.Entry>();
        for (var e : archive.entries()) result.merge(e.stage(),e,(a,b) ->
                a.knownRmse() < b.knownRmse() || (a.knownRmse() == b.knownRmse() &&
                a.formula().compareSize(b.formula()) <= 0) ? a : b);
        return result;
    }

    public static void main(String[] args) throws Exception {
        var d = args[0];
        var rows = Train.read(Path.of("data",d+".csv"));
        int p = rows[0].length-1;
        var x = Arrays.stream(rows).map(r -> Arrays.copyOf(r,p)).toArray(double[][]::new);
        var y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
        var lib = TransferLibrary.parse(Files.readString(Path.of("library.tsv")));
        var plan = ArchiveProbe.PLAN;
        var flow = new SearchFlow(34000,plan.steps(),plan.language(),plan.bindings(),plan.operationLimit());
        var archives = new java.util.ArrayDeque<Map<String,FormulaLeaders.Entry>>();
        var stable = StructureValidation.select(flow,x,y,lib,a -> archives.add(group(a)));
        var original = lib.explainPrediction(x,y);
        var chosen = original.candidates().get(original.selected());
        var model = original.model();
        String winner = "menu/"+original.selected();
        double min = chosen.squaredError();
        var losses = new LinkedHashMap<String,Double>();
        int count = 0;
        for (var fold : chosen.folds()) {
            int[] train = IntStream.range(0,y.length).filter(i -> !fold.validationRows().contains(i)).toArray();
            if (train.length < 8) break;
            if (archives.isEmpty()) break;
            var foldModels = archives.remove();
            if (count++ == 0) foldModels.keySet().forEach(k -> losses.put(k,0.0));
            losses.keySet().retainAll(foldModels.keySet());
            losses.replaceAll((key,sum) -> {
                var f = foldModels.get(key).formula();
                for (int i : fold.validationRows()) {
                    double diff = f.applyAsDouble(x[i])-y[i];
                    sum += diff*diff;
                }
                return sum;
            });
        }
        if (count == chosen.folds().size() && count > 0) {
            var archive = archives.remove();
            losses.keySet().retainAll(archive.keySet());
            for (var e : losses.entrySet()) if (e.getValue() < min) {
                winner = e.getKey();
                min = e.getValue();
                model = archive.get(winner).formula();
            }
        } else losses.clear();
        var test = Train.read(Path.of("test",d+".csv"));
        var result = new StringBuilder(stable.winner().key().stage()+"\t"+stable.winner().key().structure()
                +"\t"+stable.winner().total()+"\t"+Arrays.toString(
                Arrays.stream(test).mapToDouble(stable.model()::applyAsDouble).toArray())+"\n");
        result.append(winner+"\t"+min+"\t"+Arrays.toString(
                Arrays.stream(test).mapToDouble(model::applyAsDouble).toArray())+"\n");
        result.append("opaque\t"+stable.opaque()+"\n");
        for (var entry : stable.scores()) result.append(entry+"\n");
        Files.writeString(Path.of("rs",d+".tsv"),result);
    }
}
