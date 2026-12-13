package example;

import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.util.Locale;
import java.util.Random;

/** Published-SDK consumer adapted from the v0.5.5 ScientificEquationDiscoveryTest. */
public final class EquationDiscovery {
    private EquationDiscovery() {}

    public static void main(String[] args) {
        var random = new Random(791);
        var inputs = new double[160][3];
        var targets = new double[inputs.length];
        for (int row = 0; row < inputs.length; row++) {
            for (int column = 0; column < inputs[row].length; column++) {
                inputs[row][column] = 0.2 + 4 * random.nextDouble();
            }
            targets[row] = reference(inputs[row]);
        }
        // Only these training observations are passed to the search.
        var result = RegelsucheDiscovery.discoverEquations(inputs, targets);
        var selected = result.best().orElseThrow(() -> new AssertionError("no candidate selected"));
        if (result.featureCount() != 3
                || result.fitRows() + result.interiorValidationRows() + result.edgeValidationRows() != 160
                || !Double.isFinite(selected.interiorNmse()) || selected.interiorNmse() >= 1e-20
                || !Double.isFinite(selected.edgeNmse()) || selected.edgeNmse() >= 1e-20) {
            throw new AssertionError("training or validation contract failed");
        }
        // These points never enter fitting or model selection.
        double[][] unseen = {{9, 4, 2.5}, {0.04, 5.5, 1.2}, {2.3, 0.1, 12}};
        for (double[] point : unseen) {
            double actual = selected.model().predict(point);
            if (!Double.isFinite(actual) || Math.abs(actual - reference(point)) > 1e-10) {
                throw new AssertionError("unused-point prediction differs from the independent formula");
            }
        }
        System.out.println("equation=FOUND");
        System.out.println("features=" + result.featureCount());
        System.out.println("rows=" + inputs.length);
        System.out.println("formula=" + selected.model().expression());
        System.out.printf(Locale.ROOT, "interior-nmse=%.6g%n", selected.interiorNmse());
        System.out.printf(Locale.ROOT, "edge-nmse=%.6g%n", selected.edgeNmse());
        System.out.println("unseen-points=VERIFIED_3");
    }

    private static double reference(double[] point) {
        return -7.25 * point[2] * Math.sqrt(point[0]) / point[1];
    }
}
