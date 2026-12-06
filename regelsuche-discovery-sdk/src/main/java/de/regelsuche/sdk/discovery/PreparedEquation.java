package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificEvaluationPlan;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.ToDoubleFunction;

/** Immutable, reusable predictor. Source and selected costs count arithmetic and Math calls
 * in the source evaluator and selected representation, respectively, including existing local reuse.
 * Models supplied only as executable callbacks retain their original evaluator. */
public final class PreparedEquation implements ToDoubleFunction<double[]> {
    public enum Representation { SHARED_PLAN, DIRECT_FORMULA, ORIGINAL_EVALUATOR }
    private final Representation representation;
    private final ToDoubleFunction<double[]> evaluator;
    private final int sourceOperations;
    private final int selectedOperations;

    private PreparedEquation(Representation representation, ToDoubleFunction<double[]> evaluator,
                             int sourceOperations, int selectedOperations) {
        this.representation = representation;
        this.evaluator = evaluator;
        this.sourceOperations = sourceOperations;
        this.selectedOperations = selectedOperations;
    }

    static PreparedEquation from(EquationModel model) {
        var structure = Objects.requireNonNull(model, "model").formula();
        if (structure.isEmpty()) return new PreparedEquation(Representation.ORIGINAL_EVALUATOR, model.evaluator(), -1, -1);
        var formula = structure.orElseThrow();
        int operations = formula.directOperationCount();
        var plan = ScientificEvaluationPlan.prepare(formula);
        if (plan.isPresent() && plan.get().operationCount() < operations) {
            return new PreparedEquation(Representation.SHARED_PLAN, plan.get(), operations, plan.get().operationCount());
        }
        return new PreparedEquation(Representation.DIRECT_FORMULA, model.evaluator(), operations, operations);
    }

    public Representation representation() { return representation; }
    public OptionalInt sourceOperations() { return sourceOperations < 0 ? OptionalInt.empty() : OptionalInt.of(sourceOperations); }
    public OptionalInt selectedOperations() { return selectedOperations < 0 ? OptionalInt.empty() : OptionalInt.of(selectedOperations); }

    /** Creates a predictor for a single consumer. Each call gets separate primitive registers
     * for a shared plan. Reuse one per stream to avoid per-observation register allocations.
     * A callback supplied by an external model retains its own concurrency and allocation behavior. */
    public ToDoubleFunction<double[]> newEvaluator() {
        return evaluator instanceof ScientificEvaluationPlan plan ? plan.newEvaluator() : evaluator;
    }

    /** Evaluates one measurement in column order, with the model's Java double semantics. */
    public double predict(double[] inputs) { return evaluator.applyAsDouble(inputs); }
    @Override public double applyAsDouble(double[] inputs) { return predict(inputs); }
}
