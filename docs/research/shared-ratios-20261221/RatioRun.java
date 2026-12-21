import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;
import java.nio.file.*;
public class RatioRun {
    public static void main(String[] args) throws Exception {
        var in=new Scanner(System.in,java.nio.charset.StandardCharsets.UTF_8);
        while (in.hasNextLine()) {
            var row=in.nextLine().split("\t");
            var train=Compare.read(row[1]);
            var p=new AdaptivePortfolio(Learn.load(),Train.load(),true,true,args.length==0);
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
            var guard=ExtrapolationGuard.select(result,train.x(),train.y());
            var after=guard.selected();
            var fields=new ArrayList<String>(List.of(row[0],result.diagnostics().termination().name(),
                    ""+work.generationEvaluations(),""+work.fittingEvaluations(),guard.originalRisk().name(),
                    ""+guard.resolved(),""+guard.modelCount(),""+guard.probes(),""+(before!=after)));
            if (result.diagnostics().stages().stream().anyMatch(s->s.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
                throw new IllegalStateException("provider");
            var menu=FamilyShortlist.from(result);
            var paths=p.paths(result,menu).stream().filter(t->t.source().startsWith("shared_")).toList();
            var counters=run.evidence().generations().getFirst().counters();
            var test=Compare.read(row[2]);
            appendErrors(fields,test,before,after,guard);
            fields.add(before.expression()); fields.add(after.expression());
            for (var name:List.of("sharedWork","sharedSystems","sharedRefinements","sharedProposals"))
                fields.add(""+counters.getOrDefault(name,0L));
            fields.add(paths.isEmpty() ? "-" : paths.getFirst().source());
            fields.add(""+paths.stream().anyMatch(t->Compare.passes(test,t.proposal())));
            fields.add(""+paths.stream().anyMatch(t->t.selected() || t.originalSelected()));
            fields.add(""+result.ranked().stream().anyMatch(t->Compare.passes(test,t.model()::predict)));
            fields.add(""+(System.nanoTime()-start));
            System.out.println(String.join("\t",fields));
            if (System.out.checkError()) throw new java.io.IOException();
        }
    }

    private static void appendErrors(List<String> fields, Compare.Data test, EquationModel before,
            EquationModel after, ExtrapolationGuard guard) {
        var counts=new PredictionCounts();
        appendMode(fields,test,before::predict);
        appendMode(fields,test,after::predict);
        appendMode(fields,test,x->counts.guarded(guard.predict(x)));
        appendMode(fields,test,x->counts.forecast(guard.forecast(x)));
        counts.appendTo(fields);
    }

    private static void appendMode(List<String> fields, Compare.Data test,
            java.util.function.ToDoubleFunction<double[]> predict) {
        double error=0,norm=0;
        int invalid=0,miss=0;
        for (int i=0;i<test.y().length;i++) {
            double y=test.y()[i],v=predict.applyAsDouble(test.x()[i]);
            if (!Double.isFinite(v)) invalid++;
            if (!(Math.abs(y-v)<=1e-8+1e-6*Math.abs(y))) miss++;
            error=Math.hypot(error,v-y);
            norm=Math.hypot(norm,y);
        }
        fields.add(""+invalid); fields.add(""+miss); fields.add(""+(error/norm));
    }

    private static final class PredictionCounts {
        int fallback,abstain,alternative,median,switched;

        double guarded(ExtrapolationGuard.Prediction pred) {
            if (pred.index()>0) fallback++;
            if (pred.value().isEmpty()) abstain++;
            return pred.value().orElse(Double.NaN);
        }

        double forecast(ExtrapolationGuard.Forecast pred) {
            if (pred.source()==ExtrapolationGuard.Source.ALTERNATIVE) alternative++;
            if (pred.source()==ExtrapolationGuard.Source.TRAINING_MEDIAN) median++;
            if (pred.reason()==ExtrapolationGuard.Risk.DOMAIN) switched++;
            return pred.value();
        }

        void appendTo(List<String> fields) {
            fields.add(""+fallback); fields.add(""+abstain);
            fields.add(""+alternative); fields.add(""+median); fields.add(""+switched);
        }
    }
}
