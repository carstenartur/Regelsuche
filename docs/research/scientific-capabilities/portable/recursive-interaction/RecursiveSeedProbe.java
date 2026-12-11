package de.regelsuche.math.algorithms.scientific;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
public final class RecursiveSeedProbe {
    private RecursiveSeedProbe() {}
    public static void main(String[] args) {
        var random = new Random(19009);
        var x = new double[144][3];
        var y = new double[x.length];
        for (int i=0;i<x.length;i++) {
            for (int j=0;j<3;j++) x[i][j] = 2*random.nextDouble()-1;
            y[i] = -.1+1.3*Math.sin(Math.sqrt(4+.6*x[i][0]-.5*x[i][1]+.8*x[i][2]));
        }
        double mean = Arrays.stream(y).average().orElseThrow();
        double variance = Arrays.stream(y).map(v->Math.pow(v-mean,2)).average().orElseThrow();
        for (int i=0;i<y.length;i++) y[i]+=.01*Math.sqrt(variance)*random.nextGaussian();
        var callback = new EquationCandidateProvider() {
            @Override public String id() { return "capture"; }
            @Override public List<ScientificFormula> propose(EquationCandidateContext context) {
                System.out.println("rows\t"+context.observationCount());
                System.out.println("seeds\t"+context.seeds().size());
                int i=0;
                for (var seed : context.seeds()) {
                    var structure = ScientificFormulaFit.assessStructure(seed,context.featureCount(),context.observationCount(),context.budget());
                    System.out.println((i++)+"\t"+seed.operationCount()+"\t"+structure.parameterCount()+"\t"+structure.status()+"\t"+seed.expression());
                }
                return List.of();
            }
        };
        ScientificEquationSearch.discoverWithOptions(x,y,EquationSearchOptions.standard(),List.of(callback),EquationCandidateBudget.standard());
    }
}
