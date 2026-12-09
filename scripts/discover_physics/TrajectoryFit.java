import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;

/** Fit two scalar response coordinates, then predict the unlabeled queries from standard input. */
public class TrajectoryFit {
    public static void main(String[] args) throws Exception {
        var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        var x = new ArrayList<double[]>();
        var series = new ArrayList<Long>();
        var targets = new ArrayList<double[]>();
        String line;
        while ((line = input.readLine()) != null && !line.equals("predict")) {
            var row = Arrays.stream(line.split("\t")).mapToDouble(Double::parseDouble).toArray();
            if (row.length != 9) throw new IllegalArgumentException("Expected series, six inputs and two targets");
            series.add((long) row[0]);
            x.add(Arrays.copyOfRange(row, 1, 7));
            targets.add(Arrays.copyOfRange(row, 7, 9));
        }
        if (line == null) throw new IllegalArgumentException("Missing prediction boundary");
        var inputs = x.toArray(double[][]::new);
        var ids = series.stream().mapToLong(Long::longValue).toArray();
        var predictors = new EquationModel[2];
        for (int axis = 0; axis < 2; axis++) {
            final int column = axis;
            var target = targets.stream().mapToDouble(row -> row[column]).toArray();
            var result = RegelsucheDiscovery.discoverEquations(inputs, target, ids);
            var model = result.parsimonious().or(result::best).orElseThrow().model();
            System.out.println("LAW\t" + model.expression());
            predictors[axis] = model;
        }
        while ((line = input.readLine()) != null) {
            var query = Arrays.stream(line.split("\t")).mapToDouble(Double::parseDouble).toArray();
            if (query.length != 6) throw new IllegalArgumentException("Expected six prediction inputs");
            System.out.println(predictors[0].predict(query) + "\t" + predictors[1].predict(query));
        }
    }
}
