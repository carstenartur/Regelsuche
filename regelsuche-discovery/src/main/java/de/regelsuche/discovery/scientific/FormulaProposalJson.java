package de.regelsuche.discovery.scientific;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.regelsuche.math.algorithms.scientific.EquationCandidateContext;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Bounded data serialization only; evaluation and parameter fitting stay in the math module. */
final class FormulaProposalJson {
    private static final ObjectMapper JSON = new ObjectMapper(JsonFactory.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .streamReadConstraints(StreamReadConstraints.builder().maxNestingDepth(96)
                    .maxNumberLength(128).maxStringLength(1_048_576).build()).build())
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private static final Set<String> UNARY = Set.of("sin", "cos", "tanh", "atan", "sign", "exp", "log", "abs", "sqrt");
    private static final Set<String> BINARY = Set.of("add", "subtract", "multiply", "divide", "power");
    private static final String INSTRUCTION = "Propose real-valued formulas from fitting observations. Respond only with JSON "
            + "{\"formulas\":[TREE,...]}. TREE must be exactly {\"input\":column_index}, {\"constant\":finite_number}, "
            + "or {\"op\":NAME,\"args\":[TREE,...]}. Unary operators: sin,cos,tanh,atan,sign,exp,log,abs,sqrt. "
            + "Binary operators: add,subtract,multiply,divide,power. Respect all supplied limits. "
            + "Return no code, markdown or proof claims.";

    private FormulaProposalJson() {}
    record Request(byte[] body, int rows, int maxProposals) {}

    static Request request(EquationCandidateContext context, String model, ConfiguredFormulaProvider.Limits limits) {
        var x = context.measurements();
        var y = context.targets();
        int count = Math.min(limits.maxRows(), y.length);
        int proposals = Math.min(limits.maxProposals(), context.budget().maxCandidates());
        var observations = JSON.createObjectNode();
        observations.put("columns", context.featureCount());
        var bounds = observations.putObject("limits");
        bounds.put("formulas", proposals).put("nodes_per_formula", context.budget().maxNodes())
                .put("depth", context.budget().maxDepth()).put("parameters", context.budget().maxParameters());
        var rows = observations.putArray("rows");
        for (int i = 0; i < count; i++) {
            int index = i * (y.length - 1) / (count - 1);
            var row = rows.addObject();
            var inputs = row.putArray("x");
            for (var value : x[index]) inputs.add(value);
            row.put("y", y[index]);
        }
        var request = JSON.createObjectNode();
        request.put("model", model).put("temperature", 0).put("stream", false).put("max_tokens", limits.maxOutputTokens());
        var messages = request.putArray("messages");
        messages.addObject().put("role", "system").put("content", INSTRUCTION);
        messages.addObject().put("role", "user").put("content", observations.toString());
        try {
            byte[] bytes = JSON.writeValueAsBytes(request);
            if (bytes.length > limits.maxRequestBytes()) throw invalid();
            return new Request(bytes, count, proposals);
        } catch (IOException ex) { throw invalid(); }
    }

    static List<ScientificFormula> response(byte[] body, EquationCandidateContext context, int maxProposals) throws IOException {
        var envelope = JSON.readTree(body);
        var choices = envelope == null ? null : envelope.get("choices");
        if (choices == null || !choices.isArray() || choices.isEmpty()) throw invalid();
        var content = choices.get(0).path("message").path("content");
        if (!content.isTextual()) throw invalid();
        var root = JSON.readTree(content.textValue());
        if (root == null || !root.isObject() || root.size() != 1 || !root.has("formulas")) throw invalid();
        var formulas = root.get("formulas");
        if (!formulas.isArray() || formulas.size() > maxProposals) throw invalid();
        var result = new ArrayList<ScientificFormula>();
        for (var node : formulas) {
            result.add(formula(node, context.featureCount(), 0, context.budget().maxDepth(),
                    new int[]{context.budget().maxNodes()}));
        }
        return List.copyOf(result);
    }

    private static ScientificFormula formula(JsonNode node, int columns, int depth, int maxDepth, int[] remaining) {
        if (depth > maxDepth || --remaining[0] < 0 || !node.isObject()) throw invalid();
        if (node.size() == 1 && node.has("input")) return input(node.get("input"), columns);
        if (node.size() == 1 && node.has("constant")) return constant(node.get("constant"));
        if (node.size() != 2 || !node.has("op") || !node.get("op").isTextual() || !node.has("args")) throw invalid();
        String operation = node.get("op").textValue();
        var arguments = node.get("args");
        int arity = arity(operation);
        if (!arguments.isArray() || arguments.size() != arity) throw invalid();
        var first = formula(arguments.get(0), columns, depth + 1, maxDepth, remaining);
        if (arity == 1) return unary(operation, first);
        return binary(operation, first, formula(arguments.get(1), columns, depth + 1, maxDepth, remaining));
    }

    private static ScientificFormula input(JsonNode node, int columns) {
        if (!node.isIntegralNumber() || !node.canConvertToInt() || node.intValue() < 0 || node.intValue() >= columns) throw invalid();
        return ScientificFormula.input(node.intValue());
    }

    private static ScientificFormula constant(JsonNode node) {
        if (!node.isNumber() || !Double.isFinite(node.doubleValue())) throw invalid();
        return ScientificFormula.literal(node.doubleValue());
    }

    private static int arity(String operation) {
        if (UNARY.contains(operation)) return 1;
        if (BINARY.contains(operation)) return 2;
        throw invalid();
    }

    private static ScientificFormula unary(String operation, ScientificFormula input) {
        return switch (operation) {
            case "sin" -> input.sin();
            case "cos" -> input.cos();
            case "tanh" -> input.tanh();
            case "atan" -> input.atan();
            case "sign" -> input.sign();
            case "exp" -> input.exp();
            case "log" -> input.log();
            case "abs" -> input.abs();
            case "sqrt" -> input.sqrt();
            default -> throw invalid();
        };
    }

    private static ScientificFormula binary(String operation, ScientificFormula left, ScientificFormula right) {
        return switch (operation) {
            case "add" -> left.add(right);
            case "subtract" -> left.subtract(right);
            case "multiply" -> left.multiply(right);
            case "divide" -> left.divide(right);
            case "power" -> left.pow(right);
            default -> throw invalid();
        };
    }

    private static IllegalArgumentException invalid() { return new IllegalArgumentException("invalid bounded formula proposal data"); }
}
