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
            case "priority","route" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new AdaptiveBranchCandidates(args[2].equals("priority")));
            case "before" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new ShiftedFactorCandidates(), new RecursiveBranchCandidates());
            case "strict","adaptive","expanded" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveBranchCandidates(), new ShiftedFactorCandidates(!args[2].equals("strict")));
            case "recursive" -> List.of(new StructureReconstructionCandidates(), new RecursiveStructureCandidates(),
                    NestedDecompositionCandidates.guarded(), NestedDecompositionCandidates.chains(7),
                    new CoupledSubtreeCandidates(), new RecursiveBranchCandidates());
            default -> throw new IllegalArgumentException("Unexpected arm");
        };
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs().withSearchDiagnostics()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses().withStableFormulaCandidates();
        var run = ScientificEquationSearch.discoverWithEvidence(train.x, train.y, options, providers,
                EquationCandidateBudget.standard().withGenerationEvaluations(args[2].equals("expanded") ? 40000000 : 20000000),
                EquationSearchDeadline.afterMillis(30000));
        var result=run.result();
        for (var g:run.evidence().generations()) {
            if (g.provider().equals("adaptive_branches_v1"))
                System.err.println(args[0]+" "+g.assignedUnits()+" "+g.consumedUnits()+" "+g.counters());
        }
        var chosen = result.parsimonious().or(result::best).orElseThrow().model();
        var test = read(args[1]);
        double err = 0, norm = 0;
        for (int i = 0; i < test.y.length; i++) {
            err = Math.hypot(err, chosen.predict(test.x[i]) - test.y[i]);
            norm = Math.hypot(norm, test.y[i]);
        }
        var direct = result.ranked().stream().filter(r -> r.model().family().startsWith("provider_")).toList();
        long hits = result.ranked().stream().filter(r -> passes(test, r.model()::predict)).count();
        long extra = direct.stream().filter(r -> passes(test, r.model()::predict)).count();
        System.out.println(String.join("\t", result.diagnostics().termination().name(), chosen.family(),
                Boolean.toString(passes(test, chosen::predict)), Double.toString(err / norm),
                Integer.toString(direct.size()), Long.toString(hits), Long.toString(extra), chosen.expression()));
    }
}
