import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Read-only replay of archived portable trees. No fitting or model selection. */
public final class ResidualAstTrace {
    private static final ObjectMapper JSON = new ObjectMapper();
    private record Node(String path, String name, int variable, double literal, List<Node> children) {
        double evaluate(double[] x) {
            if (variable >= 0) return x[variable];
            if (name.startsWith("binary64_")) return literal;
            double a = children.get(0).evaluate(x);
            double b = children.size() > 1 ? children.get(1).evaluate(x) : 0;
            return switch (name) {
                case "add" -> a + b;
                case "subtract" -> a - b;
                case "multiply" -> a * b;
                case "divide" -> a / b;
                case "power" -> Math.pow(a, b);
                case "sin" -> Math.sin(a);
                case "cos" -> Math.cos(a);
                case "tanh" -> Math.tanh(a);
                case "atan" -> Math.atan(a);
                case "sign" -> Math.signum(a);
                case "exp" -> Math.exp(a);
                case "log" -> Math.log(a);
                case "abs" -> Math.abs(a);
                case "sqrt" -> Math.sqrt(a);
                default -> throw new IllegalArgumentException("Unsupported archived operation " + name);
            };
        }
    }
    private static Node parse(JsonNode node, String path) {
        String name = node.required("name").textValue();
        if (node.required("type").textValue().equals("variable")) {
            if (!name.matches("x[0-7]")) throw new IllegalArgumentException("Bad variable " + name);
            return new Node(path, name, Integer.parseInt(name.substring(1)), 0, List.of());
        }
        var children = new ArrayList<Node>();
        for (JsonNode child : node.required("arguments")) children.add(parse(child, path + "/" + children.size()));
        double literal = name.startsWith("binary64_")
                ? Double.longBitsToDouble(Long.parseUnsignedLong(name.substring(9), 16)) : 0;
        return new Node(path, name, -1, literal, List.copyOf(children));
    }
    private static double[][] inputs(Path file) throws Exception {
        try (var in = new DataInputStream(Files.newInputStream(file))) {
            int n = in.readInt(), d = in.readInt();
            if (n < 1 || n > 10000 || d < 1 || d > 8) throw new IllegalArgumentException("Bad matrix dimensions");
            double[][] result = new double[n][d];
            for (double[] row : result) {
                for (int j = 0; j < d; j++) row[j] = in.readDouble();
                in.readDouble(); // external target ignored by expression evaluation
            }
            if (in.read() != -1) throw new IllegalArgumentException("Trailing matrix bytes");
            return result;
        }
    }
    private static void trace(Node node, double[][] x, ArrayNode output) {
        ObjectNode item = output.addObject().put("path", node.path).put("name", node.name);
        ArrayNode children = item.putArray("children");
        for (Node child : node.children) children.add(child.path);
        ArrayNode bits = item.putArray("bits");
        for (double[] row : x) bits.add(String.format("%016x", Double.doubleToRawLongBits(node.evaluate(row))));
        for (Node child : node.children) trace(child, x, output);
    }
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("request.json output.json");
        JsonNode request = JSON.readTree(Files.readAllBytes(Path.of(args[0])));
        ArrayNode output = JSON.createArrayNode();
        for (JsonNode item : request) {
            JsonNode tree = item.required("tree");
            if (!tree.required("schema").textValue().equals("regelsuche.typed-move-expression/v1"))
                throw new IllegalArgumentException("Unsupported tree schema");
            ObjectNode result = output.addObject().put("id", item.required("id").textValue());
            trace(parse(tree.required("expression"), "root"), inputs(Path.of(item.required("external").textValue())), result.putArray("nodes"));
        }
        Files.write(Path.of(args[1]), JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(output));
    }
}
