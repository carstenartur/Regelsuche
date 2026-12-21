import de.regelsuche.math.algorithms.scientific.*;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** One fit per invocation. Only the selected model contributes to success. */
public class Compare {
    record Data(double[][] x, double[] y) {}

    static Data read(String path) throws IOException {
        var file = Path.of(path);
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            int n = in.readInt(), d = in.readInt();
            if (n < 1 || n > 1024 || d < 1 || d > 8 || Files.size(file) != 8L + n * (d + 1) * 8L) {
                throw new IOException("Unexpected matrix shape");
            }
            double[][] x = new double[n][d];
            double[] y = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < d; j++) x[i][j] = in.readDouble();
                y[i] = in.readDouble();
                if (!Double.isFinite(y[i])) throw new IOException("Non-finite reference");
            }
            return new Data(x, y);
        }
    }

    static boolean passes(Data data, ToDoubleFunction<double[]> f) {
        for (int i = 0; i < data.y.length; i++) {
            double v = f.applyAsDouble(data.x[i]);
            if (!Double.isFinite(v) || Math.abs(v - data.y[i]) > 1e-8 + 1e-6 * Math.abs(data.y[i])) return false;
        }
        return true;
    }

    public static void main(String[] args) throws IOException {
        var train = read(args[0]);
        List<EquationCandidateProvider> providers = switch (args[2]) {
            case "tree" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveDenominatorCandidates(), new InverseTreeCandidates(), new AdaptiveBranchCandidates());
            case "paths" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveDenominatorCandidates(), new InverseTreeCandidates(),
                    new AdaptiveInverseCandidates(), new AdaptiveBranchCandidates());
            default -> throw new IllegalArgumentException("Unexpected arm");
        };
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
        var run = ScientificEquationSearch.discoverWithEvidence(train.x, train.y, options, providers,
                EquationCandidateBudget.standard().withGenerationEvaluations(20000000),
                EquationSearchDeadline.afterMillis(30000));
        var result=run.result();
        var chosen=result.parsimonious().or(result::best).orElseThrow().model();
        var report=ExtrapolationAudit.assess(result,train.x,train.y);
        var models=List.of(chosen,report.validationOnly(),report.windows(),report.rays(),
                report.consensus(),report.combined());
        var first=report.alternatives().getFirst();
        var denom=run.evidence().generations().stream().filter(g -> g.provider().equals(args[2].equals("tree") ? "inverse_tree_v1" : "adaptive_inverse_v1")).findFirst();
        var work=run.evidence().optionalWork().orElseThrow();
        var fields=new java.util.ArrayList<String>();
        fields.add(result.diagnostics().termination().name());
        fields.add(""+work.generationEvaluations());
        fields.add(""+work.fittingEvaluations());
        fields.add(""+denom.map(g -> g.consumedUnits()).orElse(0L));
        fields.add(""+denom.map(g -> g.counters().get("proposed")).orElse(0L));
        fields.add(""+report.alternatives().size());
        fields.add(""+report.alternatives().stream().mapToInt(e -> e.refits()).sum());
        fields.add(""+first.invalid());
        fields.add(""+first.possiblePoles());
        fields.add(""+first.plateaus());
        fields.add(""+first.growth());
        fields.add(""+report.maxSeparation());
        var test=read(args[1]);
        fields.add(""+result.ranked().stream().anyMatch(r -> passes(test,r.model()::predict)));
        for (var m:models) {
            double err=0,norm=0;
            for (int i=0;i<test.y.length;i++) {
                err=Math.hypot(err,m.predict(test.x[i])-test.y[i]);
                norm=Math.hypot(norm,test.y[i]);
            }
            fields.add(""+passes(test,m::predict));
            fields.add(""+(err/norm));
            fields.add(m.family());
            fields.add(""+(!m.expression().equals(chosen.expression())));
        }
        fields.add(chosen.expression());
        fields.add(report.combined().expression());
        System.out.println(String.join("\t",fields));
    }
}
