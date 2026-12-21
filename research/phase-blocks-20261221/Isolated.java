import de.regelsuche.math.algorithms.scientific.*;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;

public class Isolated {
    public static void main(String[] args) throws Exception {
        var search = new PhaseBlockCandidates();
        for (String file : args) for (String line : Files.readAllLines(Path.of(file))) {
            var fields = line.split("\t");
            var train = Compare.read(fields[1]);
            var context = new EquationCandidateContext(train.x(), train.y(), List.of(), EquationCandidateBudget.standard());
            var trial = search.generate(context, 240_000);
            var results = trial.proposals();
            var external = Compare.read(fields[2]);
            boolean hit = results.stream().anyMatch(f -> Compare.passes(external, f::applyAsDouble));
            System.out.println(fields[0]+"\t"+results.size()+"\t"+hit+"\t"+trial.evidence().orElseThrow().consumedUnits());
        }
    }
}
