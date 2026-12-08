package de.regelsuche.mining;

import de.regelsuche.ast.BinaryExpr;
import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.NumberExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.parse.ExpressionFormatter;
import de.regelsuche.parse.ExpressionParser;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PatternGeneralizer {
    private static final Pattern TEMPORARY_PLACEHOLDER = Pattern.compile("\\b(?:v|tmp)\\d+\\b");
    private static final Pattern MACRO_PLACEHOLDER = Pattern.compile("\\b[A-Z]\\b");
    private final AstNormalizer normalizer;
    private final ParameterRelationMiner relationMiner;
    private final ExpressionParser expressionParser = new ExpressionParser();

    public PatternGeneralizer() {
        this(new AstNormalizer(), new ParameterRelationMiner());
    }

    PatternGeneralizer(AstNormalizer normalizer, ParameterRelationMiner relationMiner) {
        this.normalizer = normalizer;
        this.relationMiner = relationMiner;
    }

    public String skeleton(SuccessfulTransformationPath path) {
        NormalizedNode left = normalizer.normalize(path.originalExpression());
        NormalizedNode right = normalizer.normalize(path.targetExpression());
        Map<String, String> canonicalVariableBindings = canonicalVariableBindings(path.originalExpression(), path.targetExpression());
        return left.skeletonString() + "->" + right.skeletonString();
    }

    public Optional<GeneralizedPattern> generalize(List<SuccessfulTransformationPath> paths) {
        if (paths.isEmpty()) {
            return Optional.empty();
        }
        List<NormalizedNode> leftNodes = new ArrayList<>();
        List<NormalizedNode> rightNodes = new ArrayList<>();
        for (SuccessfulTransformationPath path : paths) {
            leftNodes.add(normalizer.normalize(path.originalExpression()));
            rightNodes.add(normalizer.normalize(path.targetExpression()));
        }
        PlaceholderState state = new PlaceholderState();
        Optional<NormalizedNode> leftPattern = generalizeNodes(leftNodes, state);
        Optional<NormalizedNode> rightPattern = generalizeNodes(rightNodes, state);
        if (leftPattern.isEmpty() || rightPattern.isEmpty()) {
            return Optional.empty();
        }
        // Mine integer relations if any integer placeholders exist.
        ParameterRelationMiner.RelationResult relations = state.values.isEmpty()
            ? ParameterRelationMiner.RelationResult.empty()
            : relationMiner.mine(state.values, state.expressionValues.keySet());
        // Require at least one kind of abstraction: integer relations or expression placeholders.
        boolean hasIntegerRelation = !relations.isEmpty();
        if (!state.values.isEmpty() && !hasIntegerRelation) {
            // A successful expression abstraction cannot rescue unsupported or
            // namespace-refused numeric relations as raw N... parameters.
            return Optional.empty();
        }
        boolean hasExpressionPlaceholders = !state.expressionValues.isEmpty();
        if (!hasIntegerRelation && !hasExpressionPlaceholders) {
            return Optional.empty();
        }
        String left = relations.apply(leftPattern.orElseThrow()).canonicalString();
        String right = relations.apply(rightPattern.orElseThrow()).canonicalString();
        // Build combined descriptions: integer relations + expression placeholder notes.
        List<String> descriptions = new ArrayList<>(relations.descriptions());
        for (Map.Entry<String, List<String>> entry : state.expressionValues.entrySet()) {
            descriptions.add(GeneralizedPattern.observedBindings(entry.getKey(), entry.getValue()));
        }
        return Optional.of(normalizeGeneratedPlaceholders(new GeneralizedPattern(
            left, right, state.values, descriptions, state.expressionValues
        )));
    }

    public Optional<GeneralizedPattern> generalizeSingleExampleSchema(SuccessfulTransformationPath path) {
        if (path == null) {
            return Optional.empty();
        }
        Optional<GeneralizedPattern> variableSchema = generalizeSingleVariableSchema(path);
        if (variableSchema.isPresent()) {
            return variableSchema;
        }
        NormalizedNode left = normalizer.normalize(path.originalExpression());
        NormalizedNode right = normalizer.normalize(path.targetExpression());
        Map<String, String> canonicalVariableBindings = canonicalVariableBindings(path.originalExpression(), path.targetExpression());
        Optional<NormalizedNode> placeholderSubtree = commonExpressionSubtrees(left, right).stream()
            .max(Comparator
                .comparingInt(this::nodeCount)
                .thenComparing(NormalizedNode::canonicalString));
        if (placeholderSubtree.isEmpty()) {
            return Optional.empty();
        }

        String placeholder = "A";
        NormalizedNode generalizedLeft = replaceSubtree(left, placeholderSubtree.orElseThrow(), placeholder);
        NormalizedNode generalizedRight = replaceSubtree(right, placeholderSubtree.orElseThrow(), placeholder);
        Map<String, String> generatedPlaceholders = new LinkedHashMap<>();
        String reservedVariable = placeholderSubtree.orElseThrow().kind() == NormalizedNode.Kind.VARIABLE
            ? placeholderSubtree.orElseThrow().name()
            : null;
        generalizedLeft = promoteRemainingVariables(generalizedLeft, reservedVariable, generatedPlaceholders);
        generalizedRight = promoteRemainingVariables(generalizedRight, reservedVariable, generatedPlaceholders);
        if (!containsPlaceholder(generalizedLeft, placeholder) || !containsPlaceholder(generalizedRight, placeholder)) {
            return Optional.empty();
        }
        String leftPattern = generalizedLeft.canonicalString();
        String rightPattern = generalizedRight.canonicalString();
        if (leftPattern.equals(left.canonicalString()) && rightPattern.equals(right.canonicalString())) {
            return Optional.empty();
        }
        Map<String, List<String>> expressionValues = new LinkedHashMap<>();
        expressionValues.put(placeholder, List.of(bindingFor(placeholderSubtree.orElseThrow(), canonicalVariableBindings)));
        for (Map.Entry<String, String> entry : generatedPlaceholders.entrySet()) {
            expressionValues.put(entry.getValue(), List.of(canonicalVariableBindings.getOrDefault(entry.getKey(), entry.getKey())));
        }
        return Optional.of(normalizeGeneratedPlaceholders(new GeneralizedPattern(
            leftPattern,
            rightPattern,
            Map.of(),
            expressionValues.entrySet().stream()
                .map(entry -> GeneralizedPattern.observedBindings(entry.getKey(), entry.getValue()))
                .toList(),
            expressionValues
        )));
    }

    private GeneralizedPattern normalizeGeneratedPlaceholders(GeneralizedPattern pattern) {
        Map<String, String> renames = temporaryPlaceholderRenames(pattern);
        if (renames.isEmpty()) {
            return pattern;
        }
        Map<String, List<Integer>> placeholderValues = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> entry : pattern.placeholderValues().entrySet()) {
            placeholderValues.put(renames.getOrDefault(entry.getKey(), entry.getKey()), entry.getValue());
        }
        Map<String, List<String>> expressionValues = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> entry : pattern.expressionPlaceholderValues().entrySet()) {
            expressionValues.put(
                renames.getOrDefault(entry.getKey(), entry.getKey()),
                entry.getValue().stream().map(value -> replaceTemporaryPlaceholders(value, renames)).toList()
            );
        }
        return new GeneralizedPattern(
            replaceTemporaryPlaceholders(pattern.leftPattern(), renames),
            replaceTemporaryPlaceholders(pattern.rightPattern(), renames),
            placeholderValues,
            pattern.parameterRelations().stream()
                .map(relation -> replaceTemporaryPlaceholders(relation, renames))
                .toList(),
            expressionValues
        );
    }

    private Map<String, String> temporaryPlaceholderRenames(GeneralizedPattern pattern) {
        Set<String> existingMacroPlaceholders = new LinkedHashSet<>();
        collectMacroPlaceholders(pattern.leftPattern(), existingMacroPlaceholders);
        collectMacroPlaceholders(pattern.rightPattern(), existingMacroPlaceholders);
        pattern.parameterRelations().forEach(relation -> collectMacroPlaceholders(relation, existingMacroPlaceholders));
        Map<String, String> renames = new LinkedHashMap<>();
        collectTemporaryPlaceholders(pattern.leftPattern(), renames, existingMacroPlaceholders);
        collectTemporaryPlaceholders(pattern.rightPattern(), renames, existingMacroPlaceholders);
        pattern.parameterRelations().forEach(relation -> collectTemporaryPlaceholders(relation, renames, existingMacroPlaceholders));
        pattern.expressionPlaceholderValues().forEach((key, values) -> {
            collectTemporaryPlaceholders(key, renames, existingMacroPlaceholders);
            values.forEach(value -> collectTemporaryPlaceholders(value, renames, existingMacroPlaceholders));
        });
        return renames;
    }

    private void collectMacroPlaceholders(String text, Set<String> placeholders) {
        Matcher matcher = MACRO_PLACEHOLDER.matcher(text == null ? "" : text);
        while (matcher.find()) {
            placeholders.add(matcher.group());
        }
    }

    private void collectTemporaryPlaceholders(String text, Map<String, String> renames, Set<String> existingMacroPlaceholders) {
        Matcher matcher = TEMPORARY_PLACEHOLDER.matcher(text == null ? "" : text);
        while (matcher.find()) {
            renames.computeIfAbsent(matcher.group(), ignored -> nextStableMacroPlaceholder(existingMacroPlaceholders));
        }
    }

    private String nextStableMacroPlaceholder(Set<String> existingMacroPlaceholders) {
        for (char name = 'B'; name <= 'Z'; name++) {
            String candidate = String.valueOf(name);
            if (existingMacroPlaceholders.add(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("exhausted stable macro placeholders");
    }

    private String replaceTemporaryPlaceholders(String text, Map<String, String> renames) {
        String result = text;
        for (Map.Entry<String, String> entry : renames.entrySet()) {
            result = result.replaceAll("\\b" + Pattern.quote(entry.getKey()) + "\\b", entry.getValue());
        }
        return result;
    }

    private Optional<GeneralizedPattern> generalizeSingleVariableSchema(SuccessfulTransformationPath path) {
        Expr left;
        Expr right;
        try {
            left = expressionParser.parseTerm(path.originalExpression());
            right = expressionParser.parseTerm(path.targetExpression());
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
        Set<String> variables = new LinkedHashSet<>();
        collectVariables(left, variables);
        collectVariables(right, variables);
        if (variables.size() != 1) {
            return Optional.empty();
        }
        String variable = variables.iterator().next();
        Expr placeholder = new VariableExpr("A");
        Expr generalizedLeft = replaceVariable(left, variable, placeholder);
        Expr generalizedRight = replaceVariable(right, variable, placeholder);
        String leftPattern = compactPower(ExpressionFormatter.format(generalizedLeft));
        String rightPattern = compactPower(ExpressionFormatter.format(generalizedRight));
        if (leftPattern.equals(path.originalExpression()) && rightPattern.equals(path.targetExpression())) {
            return Optional.empty();
        }
        return Optional.of(new GeneralizedPattern(
            leftPattern,
            rightPattern,
            Map.of(),
            List.of(GeneralizedPattern.observedBindings("A", List.of(variable))),
            Map.of("A", List.of(variable))
        ));
    }

    private String compactPower(String expression) {
        return expression.replace(" ^ ", "^");
    }

    private void collectVariables(Expr expression, Set<String> variables) {
        if (expression instanceof VariableExpr variable) {
            variables.add(variable.name());
            return;
        }
        if (expression instanceof FunctionExpr function) {
            for (Expr argument : function.arguments()) {
                collectVariables(argument, variables);
            }
            return;
        }
        if (expression instanceof BinaryExpr binary) {
            collectVariables(binary.left(), variables);
            collectVariables(binary.right(), variables);
        }
    }

    private Expr replaceVariable(Expr expression, String variable, Expr placeholder) {
        if (expression instanceof VariableExpr variableExpr) {
            return variableExpr.name().equals(variable) ? placeholder : variableExpr;
        }
        if (expression instanceof NumberExpr) {
            return expression;
        }
        if (expression instanceof FunctionExpr function) {
            return new FunctionExpr(function.name(), function.arguments().stream()
                .map(argument -> replaceVariable(argument, variable, placeholder))
                .toList());
        }
        BinaryExpr binary = (BinaryExpr) expression;
        return new BinaryExpr(
            replaceVariable(binary.left(), variable, placeholder),
            binary.operator(),
            replaceVariable(binary.right(), variable, placeholder)
        );
    }

    private Map<String, String> canonicalVariableBindings(String originalExpression, String targetExpression) {
        Map<String, String> bindings = new LinkedHashMap<>();
        collectCanonicalVariableBindings(originalExpression, bindings);
        collectCanonicalVariableBindings(targetExpression, bindings);
        return bindings;
    }

    private void collectCanonicalVariableBindings(String expression, Map<String, String> canonicalBindings) {
        try {
            collectCanonicalVariableBindings(expressionParser.parseTerm(expression), new LinkedHashMap<>(), canonicalBindings);
        } catch (IllegalArgumentException exception) {
            // Keep normalization-based bindings only; callers fall back to canonical variable names.
        }
    }

    private void collectCanonicalVariableBindings(
        Expr expression,
        Map<String, String> localVariables,
        Map<String, String> canonicalBindings
    ) {
        if (expression instanceof VariableExpr variable) {
            String canonical = localVariables.computeIfAbsent(
                variable.name(),
                key -> localVariables.isEmpty() ? "x" : "v" + localVariables.size()
            );
            canonicalBindings.putIfAbsent(canonical, variable.name());
            return;
        }
        if (expression instanceof FunctionExpr function) {
            for (Expr argument : function.arguments()) {
                collectCanonicalVariableBindings(argument, localVariables, canonicalBindings);
            }
            return;
        }
        if (expression instanceof BinaryExpr binary) {
            collectCanonicalVariableBindings(binary.left(), localVariables, canonicalBindings);
            collectCanonicalVariableBindings(binary.right(), localVariables, canonicalBindings);
        }
    }

    private String bindingFor(NormalizedNode node, Map<String, String> canonicalVariableBindings) {
        if (node.kind() == NormalizedNode.Kind.VARIABLE) {
            return canonicalVariableBindings.getOrDefault(node.name(), node.name());
        }
        return node.canonicalString();
    }

    private NormalizedNode promoteRemainingVariables(
        NormalizedNode node,
        String reservedVariable,
        Map<String, String> generatedPlaceholders
    ) {
        if (node.kind() == NormalizedNode.Kind.VARIABLE && !node.name().equals(reservedVariable)) {
            return NormalizedNode.placeholder(generatedPlaceholders.computeIfAbsent(
                node.name(),
                key -> nextStableExpressionPlaceholder(generatedPlaceholders.size())
            ));
        }
        List<NormalizedNode> children = node.children().stream()
            .map(child -> promoteRemainingVariables(child, reservedVariable, generatedPlaceholders))
            .toList();
        return switch (node.kind()) {
            case NUMBER -> NormalizedNode.number(node.number());
            case VARIABLE -> NormalizedNode.variable(node.name());
            case PLACEHOLDER -> NormalizedNode.placeholder(node.name());
            case ADD -> NormalizedNode.add(children);
            case MUL -> NormalizedNode.multiply(children);
            case POW -> NormalizedNode.pow(children.get(0), children.get(1));
            case FUNCTION -> NormalizedNode.function(node.name(), children);
        };
    }

    private String nextStableExpressionPlaceholder(int index) {
        return String.valueOf((char) ('B' + index));
    }

    private Optional<NormalizedNode> generalizeNodes(List<NormalizedNode> nodes, PlaceholderState state) {
        NormalizedNode first = nodes.getFirst();
        boolean allEqual = nodes.stream().allMatch(first::equals);
        if (allEqual) {
            return Optional.of(first);
        }

        boolean allNumbers = nodes.stream().allMatch(node -> node.kind() == NormalizedNode.Kind.NUMBER);
        if (allNumbers) {
            String placeholder = state.nextPlaceholder();
            state.values.put(placeholder, nodes.stream().map(NormalizedNode::number).toList());
            return Optional.of(NormalizedNode.placeholder(placeholder));
        }
        // Anti-unification over variables: different variable names become expression placeholders.
        boolean allVariables = nodes.stream().allMatch(node -> node.kind() == NormalizedNode.Kind.VARIABLE);
        if (allVariables) {
            boolean allSameName = nodes.stream().allMatch(n -> first.name().equals(n.name()));
            if (!allSameName) {
                return state.generalizeExpression(nodes);
            }
        }
        boolean sameShape = nodes.stream().allMatch(first::sameShape);
        if (!sameShape) {
            // Anti-unification over subtrees: structurally different subtrees become expression placeholders.
            return state.generalizeExpression(nodes);
        }
        if (first.kind() == NormalizedNode.Kind.NUMBER || first.kind() == NormalizedNode.Kind.VARIABLE) {
            return Optional.empty();
        }
        List<NormalizedNode> generalizedChildren = new ArrayList<>();
        for (int childIndex = 0; childIndex < first.children().size(); childIndex++) {
            List<NormalizedNode> childNodes = new ArrayList<>();
            for (NormalizedNode node : nodes) {
                childNodes.add(node.children().get(childIndex));
            }
            Optional<NormalizedNode> child = generalizeNodes(childNodes, state);
            if (child.isEmpty()) {
                return Optional.empty();
            }
            generalizedChildren.add(child.orElseThrow());
        }
        return switch (first.kind()) {
            case ADD -> Optional.of(NormalizedNode.add(generalizedChildren));
            case MUL -> Optional.of(NormalizedNode.multiply(generalizedChildren));
            case POW -> Optional.of(NormalizedNode.pow(generalizedChildren.get(0), generalizedChildren.get(1)));
            case FUNCTION -> Optional.of(NormalizedNode.function(first.name(), generalizedChildren));
            case PLACEHOLDER -> Optional.of(first);
            case NUMBER, VARIABLE -> Optional.empty();
        };
    }

    private List<NormalizedNode> commonExpressionSubtrees(NormalizedNode left, NormalizedNode right) {
        Map<String, NormalizedNode> leftSubtrees = new LinkedHashMap<>();
        collectExpressionSubtrees(left, left, leftSubtrees);
        Map<String, NormalizedNode> rightSubtrees = new LinkedHashMap<>();
        collectExpressionSubtrees(right, right, rightSubtrees);
        List<NormalizedNode> common = new ArrayList<>();
        for (Map.Entry<String, NormalizedNode> entry : leftSubtrees.entrySet()) {
            if (rightSubtrees.containsKey(entry.getKey())) {
                common.add(entry.getValue());
            }
        }
        return common;
    }

    private void collectExpressionSubtrees(
        NormalizedNode node,
        NormalizedNode root,
        Map<String, NormalizedNode> subtrees
    ) {
        if (node.kind() != NormalizedNode.Kind.NUMBER && node != root) {
            subtrees.putIfAbsent(node.canonicalString(), node);
        }
        for (NormalizedNode child : node.children()) {
            collectExpressionSubtrees(child, root, subtrees);
        }
    }

    private NormalizedNode replaceSubtree(NormalizedNode node, NormalizedNode target, String placeholder) {
        if (node.equals(target)) {
            return NormalizedNode.placeholder(placeholder);
        }
        List<NormalizedNode> children = node.children().stream()
            .map(child -> replaceSubtree(child, target, placeholder))
            .toList();
        return switch (node.kind()) {
            case NUMBER -> NormalizedNode.number(node.number());
            case VARIABLE -> NormalizedNode.variable(node.name());
            case PLACEHOLDER -> NormalizedNode.placeholder(node.name());
            case ADD -> NormalizedNode.add(children);
            case MUL -> NormalizedNode.multiply(children);
            case POW -> NormalizedNode.pow(children.get(0), children.get(1));
            case FUNCTION -> NormalizedNode.function(node.name(), children);
        };
    }

    private boolean containsPlaceholder(NormalizedNode node, String placeholder) {
        if (node.kind() == NormalizedNode.Kind.PLACEHOLDER && placeholder.equals(node.name())) {
            return true;
        }
        return node.children().stream().anyMatch(child -> containsPlaceholder(child, placeholder));
    }

    private int nodeCount(NormalizedNode node) {
        int total = 1;
        for (NormalizedNode child : node.children()) {
            total += nodeCount(child);
        }
        return total;
    }

    private static final class PlaceholderState {
        private int integerIndex;
        private int expressionIndex;
        private final Map<String, List<Integer>> values = new LinkedHashMap<>();
        private final Map<String, List<String>> expressionValues = new LinkedHashMap<>();
        private final Map<List<NormalizedNode>, String> expressionBindings = new LinkedHashMap<>();

        private Optional<NormalizedNode> generalizeExpression(List<NormalizedNode> nodes) {
            // Keep the ordered, complete TRAIN vector as the key. Its distinct
            // value set would alias columns that disagree on individual examples.
            List<NormalizedNode> observations = List.copyOf(nodes);
            String placeholder = expressionBindings.get(observations);
            if (placeholder == null) {
                if (expressionIndex >= 'Z' - 'A') {
                    return Optional.empty();
                }
                placeholder = nextExpressionPlaceholder();
                expressionBindings.put(observations, placeholder);
                expressionValues.put(placeholder,
                    nodes.stream().map(NormalizedNode::canonicalString).distinct().toList());
            }
            return Optional.of(NormalizedNode.placeholder(placeholder));
        }

        private String nextPlaceholder() {
            integerIndex++;
            return "N" + integerIndex;
        }

        private String nextExpressionPlaceholder() {
            // Use single uppercase letters (B, C, D, ...) for expression-level placeholders.
            // We skip 'A' since ParameterRelationMiner uses 'A' as its canonical parameter name.
            expressionIndex++;
            return String.valueOf((char) ('A' + expressionIndex)); // 1→B, 2→C, ...
        }
    }
}
