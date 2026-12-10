package de.regelsuche.sdk.discovery.computation;

import de.regelsuche.search.program.CompiledAstReplayCodec;
import de.regelsuche.search.program.JointComputationPlan;
import de.regelsuche.sdk.optimization.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Pure typed value expressions; a synthetic trace is never a statement/source-effect contract. */
public record JavaComputationInput(Map<String, NumericKind> inputs, List<Binding> outputs,
        String expression, Set<NumericKind> selectedKinds, List<SemanticAssumption> assumptions,
        OptimizationGoal goal, OptimizationBudget budget) {
    public static final int MAX_CHARACTERS = 262_144;
    public record Binding(String name, NumericKind kind) {
        public Binding { name = JavaComputationInput.name(name); Objects.requireNonNull(kind); }
    }
    public JavaComputationInput {
        if (inputs == null || inputs.size() > 64 || outputs == null || outputs.isEmpty() || outputs.size() > 32
                || assumptions == null || assumptions.size() > 64 || selectedKinds == null || selectedKinds.isEmpty())
            throw new IllegalArgumentException("COMPUTATION_INPUT_SHAPE");
        var sorted = new TreeMap<String, NumericKind>();
        inputs.forEach((key, value) -> sorted.put(name(key), Objects.requireNonNull(value)));
        inputs = Collections.unmodifiableMap(sorted); outputs = List.copyOf(outputs);
        if (outputs.stream().map(Binding::name).distinct().count() != outputs.size())
            throw new IllegalArgumentException("DUPLICATE_COMPUTATION_OUTPUT");
        text(expression, MAX_CHARACTERS); selectedKinds = Collections.unmodifiableSet(new TreeSet<>(selectedKinds));
        assumptions.forEach(a -> { text(a.subject(), 512); text(a.parameter(), 512); text(a.provenance(), 512); });
        assumptions = assumptions.stream().distinct().sorted(Comparator.comparing(SemanticAssumption::kind)
            .thenComparing(SemanticAssumption::subject).thenComparing(SemanticAssumption::parameter)
            .thenComparing(SemanticAssumption::provenance)).toList();
        Objects.requireNonNull(goal); Objects.requireNonNull(budget);
        if (budget.maximumWork() > 10_000_000 || budget.maximumStates() > 256 || budget.maximumCandidates() > 64
                || budget.timeoutMillis() > 10_000) throw new IllegalArgumentException("COMPUTATION_LIMITS_OUTSIDE_DOMAIN");
    }
    public static JavaComputationInput fromPlan(JointComputationPlan plan, Set<NumericKind> kinds,
            Set<SemanticAssumption> assumptions, OptimizationGoal goal, OptimizationBudget budget) {
        var inputs = new TreeMap<String, NumericKind>();
        plan.inputs().forEach((name, type) -> inputs.put(name, NumericKind.fromType(type)));
        return new JavaComputationInput(inputs, plan.outputs().stream().map(o -> new Binding(o.name(), NumericKind.fromType(o.type()))).toList(),
            new CompiledAstReplayCodec().encodeExpression(plan.expression()), kinds, List.copyOf(assumptions), goal, budget);
    }
    /** Decode data only. ComputationOptimizer remains responsible for typing, totality and proof. */
    public JointComputationPlan toPlan() {
        var types = new TreeMap<String, de.regelsuche.search.program.ComputationBackend.Type>();
        inputs.forEach((name, kind) -> types.put(name, kind.type()));
        var bindings = new ArrayList<JointComputationPlan.Output>();
        outputs.forEach(o -> bindings.add(new JointComputationPlan.Output(o.name(), o.kind().type(), JavaExpressions.literal(0))));
        return new JointComputationPlan(types, Map.of(), bindings)
            .withExpression(new CompiledAstReplayCodec().decodeExpression(expression));
    }
    public JavaComputationInput withExpression(String replacement) {
        return new JavaComputationInput(inputs, outputs, replacement, selectedKinds, assumptions, goal, budget);
    }
    private static String name(String value) {
        if (value == null || !value.matches("[A-Za-z_][A-Za-z0-9_]{0,63}")) throw new IllegalArgumentException("COMPUTATION_BINDING_NAME");
        return value;
    }
    private static void text(String value, int maximum) {
        if (value == null || value.length() > maximum) throw new IllegalArgumentException("COMPUTATION_TEXT_BOUND");
    }
}
