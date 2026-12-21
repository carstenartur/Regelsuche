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
            case "raw" -> List.of(new AdaptivePortfolio(Learn.load(),Train.load(),true,true));
            case "carry" -> List.of(new AdaptivePortfolio(Learn.load(),Train.load(),true));
            case "new" -> List.of(new AdaptivePortfolio(Learn.load(),Train.load()));
            case "paths" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveDenominatorCandidates(), new InverseTreeCandidates(),
                    new AdaptiveInverseCandidates(), new AdaptiveBranchCandidates());
            case "base","extended" -> List.of(Learn.load().withGenerationLimit(120_000), new PhaseBlockCandidates(),
                    new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveDenominatorCandidates(), new InverseTreeCandidates(),
                    new AdaptiveInverseCandidates(), new AdaptiveBranchCandidates());
            case "early","earlyCold","earlyLarge" -> List.of((args[2].equals("earlyCold") ? new JointBlockCandidates() : Learn.load())
                    .withGenerationLimit(args[2].equals("earlyLarge") ? 2_400_000 : 120_000),
                    new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveDenominatorCandidates(), new InverseTreeCandidates(),
                    new AdaptiveInverseCandidates(), new AdaptiveBranchCandidates());
            case "joint","cold","lateSmall" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveDenominatorCandidates(), new InverseTreeCandidates(),
                    new AdaptiveInverseCandidates(), args[2].equals("cold") ? new JointBlockCandidates()
                            : Learn.load().withGenerationLimit(args[2].equals("lateSmall") ? 120_000 : 2_400_000),
                    new AdaptiveBranchCandidates());
            default -> throw new IllegalArgumentException("Unexpected arm");
        };
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
        long start = System.nanoTime();
        var run = ScientificEquationSearch.discoverWithEvidence(train.x, train.y, options, providers,
                EquationCandidateBudget.standard().withGenerationEvaluations(20000000),
                EquationSearchDeadline.afterMillis(30000));
        var result=run.result();
        var chosen=result.parsimonious().or(result::best).orElseThrow().model();
        var report=ExtrapolationAudit.assess(result,train.x,train.y);
        var view=FamilyShortlist.from(result);
        var models=List.of(chosen,report.validationOnly(),view.selected().model());
        var work=run.evidence().optionalWork().orElseThrow();
        var fields=new java.util.ArrayList<String>();
        fields.add(result.diagnostics().termination().name());
        fields.add(""+work.generationEvaluations());
        fields.add(""+work.fittingEvaluations());
        fields.add(""+view.eligibleFamilies());
        fields.add(""+view.entries().size());
        long elapsed = System.nanoTime()-start;
        var test=read(args[1]);
        fields.add(""+result.ranked().stream().anyMatch(r -> passes(test,r.model()::predict)));
        fields.add(""+report.alternatives().stream().anyMatch(r -> passes(test,r.model()::predict)));
        fields.add(""+view.entries().stream().anyMatch(r -> passes(test,r.model()::predict)));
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
        fields.add(view.selected().model().expression());
        var gen=run.evidence().generations().stream().filter(g->g.provider().equals("joint_blocks_v1")).findFirst();
        fields.add(""+gen.map(g->g.consumedUnits()).orElse(0L));
        fields.add(""+gen.map(g->g.counters().get("proposed")).orElse(0L));
        fields.add(""+elapsed);
        fields.add(""+result.ranked().size());
        fields.add(""+result.diagnostics().stages().stream().filter(s->s.generator().startsWith("provider_")).mapToLong(s->s.rejections().getOrDefault(EquationSearchDiagnostics.Rejection.PROVIDER_FAILURE,0L)).sum());
        if (providers.getFirst() instanceof AdaptivePortfolio adaptive) {
            var paths=adaptive.paths(result,view);
            var events=new java.util.ArrayList<String>();
            for (var path:paths) {
                events.add(path.index()+":"+path.source()+":"+path.fitStatus()+":"+path.rank()+":"+
                    path.retained()+":"+path.selected()+":"+passes(test,path.proposal())+":"+
                    path.fitted().map(m->passes(test,m::predict)).orElse(false)+
                    (args[2].equals("raw") ? ":"+path.originalRank()+":"+path.originalRetained()+":"+path.originalSelected() : ""));
            }
            fields.add(String.join(";",events));
            fields.add(run.evidence().generations().stream().findFirst().map(g->new java.util.TreeMap<>(g.counters()).toString()).orElse("-"));
        }
        System.out.println(String.join("\t",fields));
    }
}
