package de.regelsuche.math.algorithms.scientific;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;

/** Post-search replay. Only arithmetic expressions produced by the polynomial reference arms. */
public final class WitnessProbe {
    static ScientificFormula read(String text) {
        var stack = new ArrayDeque<ScientificFormula>();
        for (String token : text.split(" ")) {
            if (token.startsWith("x")) stack.push(ScientificFormula.input(Integer.parseInt(token.substring(1))));
            else if (Character.isUpperCase(token.charAt(0))) {
                var b = stack.pop();
                var a = stack.pop();
                stack.push(switch (token) {
                    case "Add" -> a.add(b);
                    case "Sub" -> a.subtract(b);
                    case "Mult" -> a.multiply(b);
                    case "Div" -> a.divide(b);
                    case "Pow" -> a.pow(b);
                    default -> throw new IllegalArgumentException(token);
                });
            } else stack.push(ScientificFormula.literal(Double.parseDouble(token)));
        }
        if (stack.size() != 1) throw new IllegalArgumentException();
        return stack.pop();
    }

    public static void main(String[] args) throws Exception {
        for (String line : Files.readAllLines(Path.of("reference.rpn"))) {
            var fields = line.split("\t");
            var rows = Files.readAllLines(Path.of("data/" + fields[0] + ".csv")).stream().map(s ->
                    Arrays.stream(s.split(",")).mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
            int p = rows[0].length - 1;
            var x = Arrays.stream(rows).map(r -> Arrays.copyOf(r, p)).toArray(double[][]::new);
            var y = Arrays.stream(rows).mapToDouble(r -> r[p]).toArray();
            var formula = read(fields[1]);
            var w = new SearchTrace().examine(formula, x, y);
            System.out.println(fields[0] + "," + w.rmse() + "," + w.nodes() + "," + w.gate() + "," + formula.operationCount());
        }
    }
}
