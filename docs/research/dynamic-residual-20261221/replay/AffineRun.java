import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;

/** One invocation per arm/profile. The input lists contain ID, fit path, external path. */
public class AffineRun {
    private static AdaptivePortfolio portfolio(String arm) throws java.io.IOException {
        var learned=Learn.load();
        var sources=Train.load();
        if (arm.equals("robust")) return AdaptivePortfolio.robust(learned,sources);
        if (arm.startsWith("improved")) return AdaptivePortfolio.reversible(learned,sources);
        if (arm.startsWith("signal")) return AdaptivePortfolio.signalAware(learned,sources);
        if (arm.startsWith("base")) return AdaptivePortfolio.modulated(learned,sources);
        if (arm.startsWith("next")) return AdaptivePortfolio.recursiveModulated(learned,sources,true);
        if (arm.startsWith("spare")) return AdaptivePortfolio.recursiveModulated(learned,sources);
        throw new IllegalArgumentException("unknown arm");
    }

    public static void main(String[] args) throws Exception {
        var in=new Scanner(System.in,java.nio.charset.StandardCharsets.UTF_8);
        while (in.hasNextLine()) {
            var row=in.nextLine().split("\t");
            var train=Matrix.read(row[1]);
            var p=portfolio(args[0]);
            var budget=switch(args[1]) {
                case "expanded" -> new EquationCandidateBudget(768,96,24,18,20,20_000_000,32,6,4721);
                case "standard" -> EquationCandidateBudget.standard();
                default -> throw new IllegalArgumentException("unknown profile");
            };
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
            var before=FamilyShortlist.from(result).selected().model();
            var guard=IntervalSelection.select(result,train.x(),train.y());
            var after=guard.selected();
            var fields=new ArrayList<String>(List.of(row[0],result.diagnostics().termination().name(),
                    ""+work.generationEvaluations(),""+work.fittingEvaluations(),""+guard.windows(),
                    ""+guard.checks(),""+result.ranked().size(),""+result.diagnostics().stages().size(),""+(before!=after)));
            if (result.diagnostics().stages().stream().anyMatch(s->s.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
                throw new IllegalStateException("provider");
            var menu=FamilyShortlist.from(result);
            var paths=p.paths(result,menu).stream().filter(t->t.source().startsWith("fm_")).toList();
            var counters=run.evidence().generations().getFirst().counters();
            var test=Matrix.read(row[2]);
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
            for (var name:List.of("fmWork","fmscreened","fmaxes","fmAdded"))
                fields.add(""+counters.getOrDefault(name,0L));
            fields.add(paths.isEmpty() ? "-" : paths.getFirst().source());
            fields.add(""+paths.stream().anyMatch(t->Matrix.passes(test,t.proposal())));
            fields.add(""+paths.stream().anyMatch(t->t.selected() || t.originalSelected()));
            fields.add(""+result.ranked().stream().anyMatch(t->Matrix.passes(test,t.model()::predict)));
            fields.add(""+(System.nanoTime()-start));
            for (var name:List.of("fmreassigned","fmnested","fmseparations","fmpll","fmnarrow","fmprior","inverseWork","invlayers","invbranches","invevolutions","invphase","invpairs","invdownweighted","invadded","invphaseMadMicrorad","inverseReserve","signalWork","signalCrossings","signalExact","joinWork","joinChecks","joinAdded"))
                fields.add(""+counters.getOrDefault(name,0L));
            fields.add(p.paths(result,menu).stream().anyMatch(t->t.source().equals("reversible_affine"))?"1":"0");
            fields.add(""+counters.getOrDefault("robustWork",0L));
            fields.add(after.family());
            System.out.println(String.join("\t",fields));
            if (System.out.checkError()) throw new java.io.IOException();
        }
    }
}
