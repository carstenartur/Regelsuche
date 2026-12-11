package de.regelsuche.math.algorithms.scientific;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
public final class RecursiveBudgetProbe {
    private RecursiveBudgetProbe() {}
    public static void main(String[] args) throws java.io.IOException {
        var retained = args.length == 0 ? java.util.Set.<String>of() : java.nio.file.Files.readAllLines(java.nio.file.Path.of(args[0])).stream().skip(2).map(line -> line.split("\\t",5)[4]).collect(java.util.stream.Collectors.toSet());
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
                var seeds = context.seeds().stream().filter(seed -> retained.isEmpty() || retained.contains(seed.expression())).toList();
                var diagnosticContext = new EquationCandidateContext(context.measurements(),context.targets(),seeds,context.budget());
                var diagnostics = new SearchDiagnostics(true);
                var result = RecursiveFormulaSearch.search(diagnosticContext,new FormulaSearchWork(context.budget()),diagnostics);
                System.out.println("seeds\t"+seeds.size());
                System.out.println("result\t"+result.proposed()+"\t"+result.evaluations()+"\t"+result.generations()+"\t"+result.termination());
                for (var stage:diagnostics.snapshot(result.termination()).stages()) System.out.println("STAGE\t"+stage);
                var inside = ProjectedResponseStudyTest.data(13,19009^0x71a4d39L,256,1,false);
                var outside = ProjectedResponseStudyTest.data(13,19009^0x72a4d39L,256,1.4,false);
                for (var model:result.models()) System.out.println("MODEL\t"+ProjectedResponseStudyTest.nmse(model,inside)+"\t"+ProjectedResponseStudyTest.nmse(model,outside)+"\t"+model.expression());
                return List.of();
            }
        };
        ScientificEquationSearch.discoverWithOptions(x,y,EquationSearchOptions.standard(),List.of(callback),EquationCandidateBudget.standard());
    }
}
