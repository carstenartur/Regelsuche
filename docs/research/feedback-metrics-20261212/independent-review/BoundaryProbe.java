import de.regelsuche.math.algorithms.numeric.RootMeanSquareError;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Read-only numeric probe; each input line carries an id, count and two arrays. */
public final class BoundaryProbe {
    private BoundaryProbe() {}

    public static void main(String[] args) throws Exception {
        try (var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            for (String line; (line = input.readLine()) != null;) {
                String[] fields = line.split("\\t");
                int id = Integer.parseInt(fields[0]);
                int n = Integer.parseInt(fields[1]);
                if (fields.length != 2 + 2 * n) throw new IllegalArgumentException("invalid probe row");
                double[] observed = new double[n];
                double[] predicted = new double[n];
                for (int i = 0; i < n; i++) {
                    observed[i] = Double.parseDouble(fields[2 + i]);
                    predicted[i] = Double.parseDouble(fields[2 + n + i]);
                }
                double result = RootMeanSquareError.compute(observed, predicted, 0);
                System.out.println(id + "\t" + Double.toHexString(result));
            }
        }
    }
}
