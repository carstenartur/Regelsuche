package de.regelsuche.math.algorithms.polynomial;

import java.util.List;
import java.util.Objects;

/**
 * A candidate common-denominator program. Slot zero is the evaluation of the
 * common base polynomial. Each step appends one slot. The two output slots
 * must hold the reciprocals of the source's square and cube denominators.
 */
public record RationalDenominatorPlan(RationalDenominatorSearch.Request source,
        RationalDenominatorReduction.Plan commonBase, List<Step> steps, List<Integer> outputs) {
    public RationalDenominatorPlan {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(commonBase, "commonBase");
        steps = List.copyOf(steps);
        outputs = List.copyOf(outputs);
    }

    public sealed interface Step permits Invert, Square, Multiply {}

    public record Invert(int operand) implements Step {}

    public record Square(int operand) implements Step {}

    public record Multiply(int left, int right) implements Step {}
}
