import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.math.algorithms.scientific.ScientificEquationSearch;
import de.regelsuche.math.algorithms.scientific.EquationCandidateBudget;
import de.regelsuche.math.algorithms.scientific.EquationCandidateWorkBudget;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import java.util.List;
import java.util.Random;

public final class SyntheticSearchProbe {
    public static void main(String[] args) {
        int width = Integer.parseInt(args[0]);
        int rows = Integer.parseInt(args[1]);
        int family = Integer.parseInt(args[2]);
        var random = new Random(20261212L);
        double[][] x = new double[rows][width];
        double[] y = new double[rows];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < width; j++) x[i][j] = 0.3 + random.nextDouble() * 1.4;
            y[i] = switch (family) {
                case 0 -> 1.3 + Math.exp(x[i][0] * x[i][1] - 0.3 * x[i][0]);
                case 1 -> Math.sin(2.1 * x[i][0]) + 0.7 * x[i][1] * x[i][1];
                default -> (x[i][0] + x[i][1]) / (1.0 + x[i][0] * x[i][1]);
            };
        }
        var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs()
                .withRecombinedResponses().withExpandedCoordinateLaws().withProjectedCoordinateLaws()
                .withShortDecimalCoefficients().withNestedCoordinateLaws().withInnerCoordinateCoefficients()
                .withSharedSubexpressions().withTranslatedResponses().withSearchDiagnostics();
        long start = System.nanoTime();
        var result = args.length < 4 ? ScientificEquationSearch.discoverWithOptions(x, y, options)
                : ScientificEquationSearch.discoverWithEvidence(x, y, options, List.of(),
                        EquationCandidateWorkBudget.from(EquationCandidateBudget.standard()),
                        EquationSearchDeadline.afterMillis(Long.parseLong(args[3]))).result();
        long elapsed = System.nanoTime() - start;
        System.out.println("ELAPSED_NANOS\t" + elapsed);
        System.out.println("CANDIDATES\t" + result.ranked().size());
        System.out.println("TERMINATION\t" + result.diagnostics().termination());
        System.out.println("FORMULA\t" + result.parsimonious().or(result::best).orElseThrow().model().expression());
        for (var stage : result.diagnostics().stages()) {
            System.out.println("STAGE\t" + stage.generator() + "\t" + stage.elapsedNanos());
        }
        long hash = 1;
        for (var ranked : result.ranked()) {
            hash = 31 * hash + ranked.model().expression().hashCode();
            for (var row : x) hash = 31 * hash + Double.doubleToLongBits(ranked.model().predict(row));
        }
        System.out.println("PORTFOLIO_HASH\t" + Long.toUnsignedString(hash));
        var selected = result.parsimonious().or(result::best).orElseThrow().model();
        double maxRelativeError = 0;
        for (int i = 0; i < rows; i++) {
            maxRelativeError = Math.max(maxRelativeError, Math.abs(selected.predict(x[i]) - y[i]) / Math.max(1, Math.abs(y[i])));
        }
        System.out.println("SELECTED_MAX_TRAINING_ERROR\t" + maxRelativeError);
    }
}
