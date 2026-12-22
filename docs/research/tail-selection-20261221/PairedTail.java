import de.regelsuche.math.algorithms.scientific.*;
import java.util.*;

/** One invocation per arm/profile. The input lists contain ID, fit path, external path. */
public class PairedTail {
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

            if (result.diagnostics().stages().stream().anyMatch(s->s.rejections().containsKey(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE)))
                throw new IllegalStateException("provider");
            long fitted=System.nanoTime();
            var old=DomainSelection.select(result,train.x(),train.y());
            long split=System.nanoTime();
            var chosen=TailSelection.select(result,train.x(),train.y(),point -> true);
            long end=System.nanoTime();
            if(old.selected()!=chosen.original()) throw new IllegalStateException("baseline");
            var out=new ArrayList<String>(List.of(row[0],result.diagnostics().termination().name(),
                ""+work.generationEvaluations(),""+work.fittingEvaluations(),""+old.checks(),""+chosen.checks(),
                ""+chosen.inspected(),chosen.warning().name(),""+(chosen.original()!=chosen.selected()),
                ""+(fitted-start),""+(split-fitted),""+(end-split)));
            var test=Matrix.read(row[2]);
            score(out,train,test,chosen);
            System.out.println(String.join("\t",out));
            if(System.out.checkError())throw new java.io.IOException();
        }
    }

    private static void score(List<String> out,Matrix.Data train,Matrix.Data test,TailSelection chosen) {
        double[] order=train.y().clone();
        Arrays.sort(order);
        double center=.5*order[(order.length-1)/2]+.5*order[order.length/2];
        double scale=1e-12;
        for(double v:order)scale=Math.max(scale,Math.abs(v-center));
        for(var model:List.of(chosen.original(),chosen.selected())){
            int invalid=0,miss=0;
            double norm=0;
            for(int i=0;i<test.y().length;i++){
                double y=test.y()[i],v=model.predict(test.x()[i]);
                if(!Double.isFinite(v))invalid++;
                if(!(Math.abs(v-y)<=1e-8+1e-6*Math.abs(y)))miss++;
                norm=Math.hypot(norm,(v-y)/scale);
            }
            out.addAll(List.of(""+invalid,""+miss,""+(norm/Math.sqrt(test.y().length)),model.family(),model.expression()));
        }
        stableScore(out,test,chosen,scale);
    }

    private static void stableScore(List<String> out,Matrix.Data test,TailSelection chosen,double scale) {
        var portable=chosen.selected().archiveFormula().filter(f->f.portableTree().isPresent());
        int extended=0,domain=0,range=0,different=0,stableMiss=0;
        double stableNorm=0;
        for(int i=0;i<test.y().length;i++) {
            double[] x=test.x()[i];
            double v=chosen.selected().predict(x);
            double value=v;
            if(portable.isPresent()){
                var eval=RealFormulaEvaluation.evaluate(portable.get(),x);
                if(eval.status()==RealFormulaEvaluation.Status.DOMAIN) domain++;
                if(eval.status()==RealFormulaEvaluation.Status.RANGE) range++;
                value=eval.value().orElse(Double.NaN);
                if(eval.status()==RealFormulaEvaluation.Status.DOMAIN){
                    var limit=ConditionedFormula.extension(portable.get(),x);
                    if(limit.isPresent()){value=limit.getAsDouble(); extended++;}
                }
                if(Double.compare(value,v)!=0) different++;
            }
            double y=test.y()[i];
            if(!(Math.abs(value-y)<=1e-8+1e-6*Math.abs(y)))stableMiss++;
            stableNorm=Math.hypot(stableNorm,(value-y)/scale);
        }
        out.addAll(List.of(""+extended,""+domain,""+range,""+different,""+stableMiss,
                ""+(stableNorm/Math.sqrt(test.y().length))));
    }
}
