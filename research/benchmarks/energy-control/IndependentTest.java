import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Input rows hold x0, terminal price, then r, lower, upper, two kinks and three slopes per step. */
final class IndependentTest {
    private IndependentTest() {}

    public static void main(String[] args) throws IOException {
        var in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            double[] values = Arrays.stream(line.split(" ")).mapToDouble(Double::parseDouble).toArray();
            if ((values.length - 2) % 8 != 0) throw new IllegalArgumentException("Invalid case width");
            var stages = new ExactMpc.Stage[(values.length - 2) / 8];
            for (int j = 0; j < stages.length; j++) {
                int k = 2 + 8 * j;
                stages[j] = new ExactMpc.Stage(values[k], values[k + 1], values[k + 2],
                        Arrays.copyOfRange(values, k + 3, k + 5), Arrays.copyOfRange(values, k + 5, k + 8));
            }
            double state = values[0];
            for (int j = 0; j < stages.length; j++) {
                state = ExactMpc.next(state, Arrays.copyOfRange(stages, j, stages.length), values[1]);
                System.out.print(state + " ");
            }
            System.out.println();
        }
    }
}
