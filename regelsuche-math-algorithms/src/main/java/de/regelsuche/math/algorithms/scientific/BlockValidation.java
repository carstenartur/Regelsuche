package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Evidence on complete, caller-specified validation blocks for one frozen equation.
 * Within each block the score averages the largest ceil(sqrt(n)) symmetric relative errors,
 * |prediction-target| / max(|prediction|, |target|), with zero error when both are zero.
 */
public record BlockValidation(RankedEquation equation, List<BlockError> blocks) {
    public BlockValidation {
        Objects.requireNonNull(equation, "equation");
        blocks = List.copyOf(blocks);
        if (blocks.isEmpty()) throw new IllegalArgumentException("at least one validation block is required");
    }

    /** Relative tail error in one condition or time interval. */
    public record BlockError(long blockId, int rows, double relativeTailError) {}

    public double worstRelativeTailError() {
        return blocks.stream().mapToDouble(BlockError::relativeTailError).max().orElseThrow();
    }

    /**
     * Selects by the worst relative tail error across the original two discovery holdouts and all
     * additional blocks. Entries without the original relative evidence cannot be compared.
     * For scores equal within the roundoff floor, ties follow the order of the supplied validations.
     */
    public static Optional<BlockValidation> selectIncludingDiscovery(List<BlockValidation> validations) {
        return validations.stream().filter(v -> Double.isFinite(v.combinedError()))
                .min(Comparator.comparingDouble(v -> Math.max(32 * Math.ulp(1.0), v.combinedError())));
    }

    private double combinedError() {
        return Math.max(worstRelativeTailError(), Math.max(equation.interiorRelativeTailError(),
                equation.edgeRelativeTailError()));
    }

    static List<BlockValidation> rank(EquationSearchResult result, double[][] inputs, double[] targets, long[] blockIds) {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(targets, "targets");
        Objects.requireNonNull(blockIds, "blockIds");
        if (inputs.length == 0 || inputs.length != targets.length || inputs.length != blockIds.length) {
            throw new IllegalArgumentException("one target and block ID per nonempty validation row are required");
        }
        var groups = new LinkedHashMap<Long, List<Integer>>();
        for (int i = 0; i < inputs.length; i++) {
            if (inputs[i] == null || inputs[i].length != result.featureCount()
                    || !Arrays.stream(inputs[i]).allMatch(Double::isFinite) || !Double.isFinite(targets[i])) {
                throw new IllegalArgumentException("invalid validation observation at index " + i);
            }
            groups.computeIfAbsent(blockIds[i], ignored -> new ArrayList<>()).add(i);
        }
        var ranking = new ArrayList<BlockValidation>();
        for (var equation : result.ranked()) {
            var errors = new ArrayList<BlockError>(groups.size());
            for (var group : groups.entrySet()) {
                double score = scoreBlock(equation.model(), inputs, targets, group.getValue());
                if (!Double.isFinite(score)) break;
                errors.add(new BlockError(group.getKey(), group.getValue().size(), score));
            }
            if (errors.size() == groups.size()) ranking.add(new BlockValidation(equation, errors));
        }
        // The stable sort preserves the training ranking in numerical ties.
        ranking.sort(Comparator.comparingDouble(v -> Math.max(32 * Math.ulp(1.0), v.worstRelativeTailError())));
        return List.copyOf(ranking);
    }

    private static double scoreBlock(EquationModel model, double[][] inputs, double[] targets, List<Integer> rows) {
        double[] errors = new double[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            int row = rows.get(i);
            double prediction = model.predict(inputs[row]);
            if (!Double.isFinite(prediction)) return Double.NaN;
            errors[i] = ModelValidation.relativeDiscrepancy(prediction, targets[row]);
        }
        return ModelValidation.relativeTail(errors);
    }
}
