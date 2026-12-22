import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;

public class Fit {
    public static void main(String[] args) throws Exception {
        var in = new Scanner(System.in, StandardCharsets.UTF_8);
        while (in.hasNextLine()) {
            var path = in.nextLine();
            var train = Matrix.read(path);
            var p=AdaptivePortfolio.sparse(Learn.load(),Train.load());
            var budget=EquationCandidateBudget.standard();
            var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                    .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                    .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                    .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
            var run = ScientificEquationSearch.discoverWithEvidence(train.x(), train.y(), options, List.of(p),
                    budget.withGenerationEvaluations(20_000_000),
                    EquationSearchDeadline.afterMillis(30000));
            var result=run.result();

            if (result.diagnostics().stages().stream().anyMatch(s->s.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
                throw new IllegalStateException("provider");
            var chosen=p.selectSparse(result,train.x(),train.y());
            var status = result.diagnostics().termination().name();
            if (args.length == 0) {
                System.out.println(status + "\t" + chosen.selected().expression());
            } else if (args.length == 1 && args[0].equals("--candidates")) {
                var picks = new ArrayList<>(List.of(chosen.selected(), chosen.original()));
                picks.addAll(result.ranked().stream().limit(8).map(RankedEquation::model).toList());
                var digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(path)));
                var fields = new StringJoiner("\t").add(status).add(HexFormat.of().formatHex(digest));
                var seen = new HashSet<String>();
                for (var model : picks) {
                    if (!seen.add(model.expression())) continue;
                    var values = new StringJoiner(",");
                    for (var row : train.x()) values.add(Double.toString(model.predict(row)));
                    fields.add(model.expression()).add(values.toString());
                }
                System.out.println(fields);
            } else {
                throw new IllegalArgumentException("Expected --candidates or no argument");
            }
            if (System.out.checkError()) throw new java.io.IOException();
        }
    }
}
