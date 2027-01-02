package de.regelsuche.math.algorithms.scientific;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;

/**
 * Preserves a known family's direct predictor alongside its independently executable
 * native description. Only the listed families' private constructors can attach one;
 * callers cannot mark an arbitrary callback as native. Replay events describe the
 * native expansion, while normal predictions retain the source's sharing and guards.
 */
abstract sealed class NativeSourcePredictor implements ToDoubleFunction<double[]>
        permits GrowthProfileSearch.NativePredictor, SeparableEquationSearch.NativePredictor,
                FactoredResponseSearch.NativePredictor, ResidualEquationSearch.NativePredictor,
                SparseAdditiveSearch.NativePredictor {
    private final Optional<ScientificNativeProgram> nativeProgram;

    private final ToDoubleFunction<double[]> prediction;

    @Override public final double applyAsDouble(double[] row) { return prediction.applyAsDouble(row); }

    NativeSourcePredictor(ToDoubleFunction<double[]> prediction, Supplier<ScientificNativeProgram> factory) {
        this.prediction = prediction;
        Optional<ScientificNativeProgram> described;
        try { described = Optional.of(Objects.requireNonNull(factory.get(), "native program")); }
        catch (IllegalArgumentException ex) { described = Optional.empty(); }
        nativeProgram = described;
    }

    final Optional<ScientificNativeProgram> nativeProgram() { return nativeProgram; }
}
