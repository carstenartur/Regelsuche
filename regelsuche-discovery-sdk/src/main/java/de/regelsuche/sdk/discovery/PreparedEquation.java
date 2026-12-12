package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.EquationModel;
import de.regelsuche.math.algorithms.scientific.ScientificEvaluationPlan;
import de.regelsuche.math.algorithms.scientific.ScientificNativeProgram;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.ToDoubleFunction;

/** Immutable, reusable predictor. Source and selected costs count arithmetic and Math calls
 * in the source evaluator and selected representation, respectively, including existing local reuse.
 * Models supplied only as executable callbacks retain their original evaluator. */
public final class PreparedEquation implements ToDoubleFunction<double[]> {
    /** NATIVE_PROGRAM denotes an available native description; prediction may retain the family's direct evaluator. */
    public enum Representation { SHARED_PLAN, DIRECT_FORMULA, NATIVE_PROGRAM, ORIGINAL_EVALUATOR }
    private final Representation representation;
    private final ToDoubleFunction<double[]> evaluator;
    private final int sourceOperations;
    private final int selectedOperations;
    private final Optional<ScientificNativeProgram> sourceProgram;

    private PreparedEquation(Representation representation, ToDoubleFunction<double[]> evaluator,
                             int sourceOperations, int selectedOperations,
                             Optional<ScientificNativeProgram> sourceProgram) {
        this.representation = representation;
        this.evaluator = evaluator;
        this.sourceOperations = sourceOperations;
        this.selectedOperations = selectedOperations;
        this.sourceProgram = sourceProgram;
    }

    static PreparedEquation from(EquationModel model) {
        var structure = Objects.requireNonNull(model, "model").formula();
        var source = model.nativeProgram();
        if (structure.isEmpty()) return new PreparedEquation(source.isPresent()
                ? Representation.NATIVE_PROGRAM : Representation.ORIGINAL_EVALUATOR, model.evaluator(), -1, -1, source);
        var formula = structure.orElseThrow();
        int operations = formula.directOperationCount();
        var plan = ScientificEvaluationPlan.prepare(formula);
        if (plan.isPresent() && plan.get().operationCount() < operations) {
            return new PreparedEquation(Representation.SHARED_PLAN, plan.get(), operations, plan.get().operationCount(), source);
        }
        return new PreparedEquation(Representation.DIRECT_FORMULA, model.evaluator(), operations, operations, source);
    }

    public Representation representation() { return representation; }
    public OptionalInt sourceOperations() { return sourceOperations < 0 ? OptionalInt.empty() : OptionalInt.of(sourceOperations); }
    public OptionalInt selectedOperations() { return selectedOperations < 0 ? OptionalInt.empty() : OptionalInt.of(selectedOperations); }

    /**
     * Bounded executable description of the source model, when available. A typed direct loop
     * may supply an output-equivalent ordered pure expansion, retaining signed zero and nonfinite
     * classification but not promising raw NaN payload preservation. This is not a description
     * of a selected shared-register plan or an algebraic search seed. Opaque callbacks and
     * descriptions exceeding native bounds remain absent.
     */
    public Optional<ScientificNativeProgram> sourceNativeProgram() { return sourceProgram; }

    /** Bounded diagnostic replay; event counts measure the description's work, not optimized source-loop work. */
    public Optional<ScientificNativeProgram.Trace> traceSource(double[] inputs, int maximumEvents) {
        Objects.requireNonNull(inputs, "inputs");
        if (maximumEvents < 0 || maximumEvents > ScientificNativeProgram.MAX_TRACE_EVENTS) {
            throw new IllegalArgumentException("native trace limit outside range");
        }
        return sourceProgram.map(program -> program.trace(inputs, maximumEvents));
    }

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
