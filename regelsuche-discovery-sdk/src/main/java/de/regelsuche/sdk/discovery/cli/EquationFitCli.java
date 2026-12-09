package de.regelsuche.sdk.discovery.cli;

import de.regelsuche.math.algorithms.scientific.EquationSearchOptions;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.BufferedInputStream;
import java.io.DataInputStream;

/** Fits one anonymous big-endian matrix from standard input with the public scientific SDK. */
public final class EquationFitCli {
    private EquationFitCli() { }

    public static void main(String[] args) throws Exception {
        try (var input = new DataInputStream(new BufferedInputStream(System.in))) {
            int rows = input.readInt();
            int columns = input.readInt();
            if (rows < 8 || columns < 1) {
                throw new IllegalArgumentException("Expected at least eight rows and one input column");
            }
            double[][] x = new double[rows][];
            double[] y = new double[rows];
            for (int i = 0; i < rows; i++) {
                x[i] = new double[columns];
                for (int j = 0; j < columns; j++) x[i][j] = input.readDouble();
                y[i] = input.readDouble();
            }
            if (input.read() != -1) throw new IllegalArgumentException("Unexpected trailing matrix data");
            var options = EquationSearchOptions.broadSearch().withJointCoordinatePairs();
            var result = RegelsucheDiscovery.discoverEquationsWithOptions(x, y, options);
            var candidate = result.parsimonious().or(result::best)
                    .orElseThrow(() -> new IllegalStateException("No validated equation"));
            System.out.println("FORMULA\t" + candidate.model().expression());
        }
    }
}
