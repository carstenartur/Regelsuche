import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public class Fit {
    public static void main(String[] args) throws Exception {
        var in = new Scanner(System.in, StandardCharsets.UTF_8);
        while (in.hasNextLine()) {
            var train = Matrix.read(in.nextLine());
            var p=AdaptivePortfolio.sparse(Learn.load(),Train.load());
            var budget=EquationCandidateBudget.standard();
            var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                    .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                    .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                    .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
            long start = System.nanoTime();
            var run = ScientificEquationSearch.discoverWithEvidence(train.x(), train.y(), options, List.of(p),
                    budget.withGenerationEvaluations(20_000_000),
                    EquationSearchDeadline.afterMillis(30000));
            var result=run.result();
            var work=run.evidence().optionalWork().orElseThrow();

            if (result.diagnostics().stages().stream().anyMatch(s->s.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
                throw new IllegalStateException("provider");
            long fitted=System.nanoTime();
            long split=System.nanoTime();
            var chosen=p.selectSparse(result,train.x(),train.y());
            System.out.println(result.diagnostics().termination().name()+"\t"+chosen.selected().expression());
            if (System.out.checkError()) throw new java.io.IOException();
        }
    }
}
