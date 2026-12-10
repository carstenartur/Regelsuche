package de.regelsuche.math.algorithms.power;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.math.BigInteger;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;

/** Immutable, source-verified addition chain with reusable slots. Nodes zero and one are identity and base. */
public final class CompiledPower {
    public record Compilation(Optional<CompiledPower> schedule, String reason, long work) {}
    public record Execution<T>(Optional<T> value, String reason, long work) {}

    private final int[] left, right, target;
    private final int slots, result;

    private CompiledPower(int[] left, int[] right, int[] target, int slots, int result) {
        this.left = left;
        this.right = right;
        this.target = target;
        this.slots = slots;
        this.result = result;
    }

    /** Reusable value cells, including the two slots reserved for identity and base. */
    public int slotCount() { return slots; }

    /** Verification and allocation share a ledger. Charge all six integer arrays before allocation. */
    public static Compilation compile(BigInteger expected, FixedPowerPlan plan, boolean monoid,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new PowerWork(limits, cancellation);
        try {
            FixedPowerVerifier.checkSource(expected, plan, monoid, work);
            int count = plan.multiplications().size();
            int nodes = count + 2;
            long cells = 3L * count + 3L * nodes;
            if (cells > limits.maximumTerms()) throw new PowerWork.Unavailable("STATE_LIMIT");
            FixedPowerVerifier.replay(expected, plan, work);
            work.charge(cells);
            var left = new int[count];
            var right = new int[count];
            var target = new int[count];
            var references = new int[nodes];
            var nodeSlot = new int[nodes];
            var available = new int[nodes];
            for (var step : plan.multiplications()) {
                work.charge(1);
                references[step.left()]++;
                references[step.right()]++;
            }
            references[plan.resultIndex()]++;
            nodeSlot[1] = 1;
            int free = 0;
            if (references[1] == 0) available[free++] = 1;
            if (references[0] == 0) available[free++] = 0;
            int slots = 2;
            for (int i = 0; i < count; i++) {
                work.charge(1);
                var step = plan.multiplications().get(i);
                left[i] = nodeSlot[step.left()];
                right[i] = nodeSlot[step.right()];
                if (--references[step.left()] == 0) available[free++] = left[i];
                if (--references[step.right()] == 0) available[free++] = right[i];
                target[i] = free == 0 ? slots++ : available[--free];
                nodeSlot[i + 2] = target[i];
                if (references[i + 2] == 0) available[free++] = target[i];
            }
            var compiled = new CompiledPower(left, right, target, slots, nodeSlot[plan.resultIndex()]);
            return new Compilation(Optional.of(compiled), "VERIFIED_CONDITIONAL_FIXED_POWER", work.used);
        } catch (PowerWork.Unavailable stop) {
            return new Compilation(Optional.empty(), stop.getMessage(), work.used);
        }
    }

    /** Values must be nonnull and operations total and pure. square(a) must equal multiply(a,a).
     * Charges one operation per step. Domain-specific costs may be charged by the supplied operations.
     */
    public <T> Execution<T> execute(T identity, T base, BinaryOperator<T> multiply, UnaryOperator<T> square,
            IterationLimits limits, BooleanSupplier cancellation) {
        var work = new PowerWork(limits, cancellation);
        try {
            work.charge(0);
            if (slots > limits.maximumTerms() || left.length > limits.maximumTerms()) throw new PowerWork.Unavailable("STATE_LIMIT");
            work.charge(slots);
            Object[] cells = new Object[slots];
            cells[0] = Objects.requireNonNull(identity);
            cells[1] = Objects.requireNonNull(base);
            for (int i = 0; i < left.length; i++) {
                work.charge(1);
                @SuppressWarnings("unchecked") T a = (T) cells[left[i]];
                @SuppressWarnings("unchecked") T b = (T) cells[right[i]];
                cells[target[i]] = Objects.requireNonNull(left[i] == right[i] ? square.apply(a) : multiply.apply(a, b));
            }
            work.charge(0);
            @SuppressWarnings("unchecked") T value = (T) cells[result];
            return new Execution<>(Optional.of(value), "VERIFIED", work.used);
        } catch (PowerWork.Unavailable stop) {
            return new Execution<>(Optional.empty(), stop.getMessage(), work.used);
        }
    }
}
