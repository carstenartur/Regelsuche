import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.nio.file.*;
public class NextRun {
    public static void main(String[] args) throws Exception {
        var in=new Scanner(System.in,java.nio.charset.StandardCharsets.UTF_8);
        while (in.hasNextLine()) {
            var row=in.nextLine().split("\t");
            var train=Compare.read(row[1]);
            var p=args.length==0 ? AdaptivePortfolio.profiled(Learn.load(),Train.load()) : new AdaptivePortfolio(Learn.load(),Train.load(),true,true,true);
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
        long start = System.nanoTime();
        var run = ScientificEquationSearch.discoverWithEvidence(train.x(), train.y(), options, List.of(p),
                EquationCandidateBudget.standard().withGenerationEvaluations(20000000),
                EquationSearchDeadline.afterMillis(30000));
        var result=run.result();
            var work=run.evidence().optionalWork().orElseThrow();
            var before=FamilyShortlist.from(result).selected().model();
            var guard=args.length==0 ? IntervalSelection.select(result,train.x(),train.y()) : new IntervalSelection(before,0,0);
            var after=guard.selected();
            var fields=new ArrayList<String>(List.of(row[0],result.diagnostics().termination().name(),
                    ""+work.generationEvaluations(),""+work.fittingEvaluations(),""+guard.windows(),
                    ""+guard.checks(),""+result.ranked().size(),""+result.diagnostics().stages().size(),""+(before!=after)));
            if (result.diagnostics().stages().stream().anyMatch(s->s.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
                throw new IllegalStateException("provider");
            var menu=FamilyShortlist.from(result);
            var paths=p.paths(result,menu).stream().filter(t->t.source().startsWith("profile_")).toList();
            var counters=run.evidence().generations().getFirst().counters();
            var test=Compare.read(row[2]);
            for (int m=0;m<2;m++) {
                double error=0,norm=0;
                int invalid=0,miss=0;
                for (int i=0;i<test.y().length;i++) {
                    var x=test.x()[i];
                    double y=test.y()[i],v;
                    v=(m==0?before:after).predict(x);
                    if (!Double.isFinite(v)) invalid++;
                    if (!(Math.abs(y-v)<=1e-8+1e-6*Math.abs(y))) miss++;
                    error=Math.hypot(error,v-y);
                    norm=Math.hypot(norm,y);
                }
                fields.add(""+invalid); fields.add(""+miss); fields.add(""+(error/norm));
            }
            fields.add(before.expression()); fields.add(after.expression());
            for (var name:List.of("profileWork","profileTrials","profileRefinements","profileAdded"))
                fields.add(""+counters.getOrDefault(name,0L));
            fields.add(paths.isEmpty() ? "-" : paths.getFirst().source());
            fields.add(""+paths.stream().anyMatch(t->Compare.passes(test,t.proposal())));
            fields.add(""+paths.stream().anyMatch(t->t.selected() || t.originalSelected()));
            fields.add(""+result.ranked().stream().anyMatch(t->Compare.passes(test,t.model()::predict)));
            fields.add(""+(System.nanoTime()-start));
            for (var name:List.of("profileRobust","profileRecursive","profileWeighted"))
                fields.add(""+counters.getOrDefault(name,0L));
            System.out.println(String.join("\t",fields));
            if (System.out.checkError()) throw new java.io.IOException();
        }
    }
}
