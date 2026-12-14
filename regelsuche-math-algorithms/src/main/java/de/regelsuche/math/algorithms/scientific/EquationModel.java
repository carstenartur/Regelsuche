package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

/**
 * A fitted numerical hypothesis with variables x0, x1, … in measurement-column order.
 * The fitted parameter count records continuous response-fitted coefficients, excluding discrete
 * operator choices and fixed rational powers. A value of -1 means the count was not supplied.
 */
public record EquationModel(String family, String expression, int complexity, int fittedParameterCount,
                            ToDoubleFunction<double[]> evaluator, Optional<SignalComponent> signalComponent) {
    public EquationModel {
        Objects.requireNonNull(family, "family");
        Objects.requireNonNull(expression, "expression");
        Objects.requireNonNull(evaluator, "evaluator");
        Objects.requireNonNull(signalComponent, "signalComponent");
        if (fittedParameterCount < -1) throw new IllegalArgumentException("invalid fitted parameter count");
        if (complexity < 1) {
            throw new IllegalArgumentException("complexity must be positive");
        }
    }

    public EquationModel(String family, String expression, int complexity, int fittedParameterCount,
                         ToDoubleFunction<double[]> evaluator) {
        this(family, expression, complexity, fittedParameterCount, evaluator, Optional.empty());
    }

    public EquationModel(String family, String expression, int complexity, int fittedParameterCount,
                         ToDoubleFunction<double[]> evaluator, SignalComponent component) {
        this(family, expression, complexity, fittedParameterCount, evaluator, Optional.of(component));
    }

    EquationModel(String family, String expression, int complexity, int fittedParameterCount,
                  ToDoubleFunction<double[]> evaluator, SignalComponent.Periodic component, List<SignalComponent.Tone> tones) {
        this(family, expression, complexity, fittedParameterCount, new FittedTones(evaluator, tones), component);
        if (!component.angularFrequencies().equals(tones.stream().map(SignalComponent.Tone::angularFrequency).toList())) {
            throw new IllegalArgumentException("fitted tones must match the reported frequencies");
        }
    }

    private record FittedTones(ToDoubleFunction<double[]> prediction, List<SignalComponent.Tone> tones)
            implements ToDoubleFunction<double[]> {
        private FittedTones {
            Objects.requireNonNull(prediction, "prediction");
            tones = List.copyOf(tones);
        }

        @Override
        public double applyAsDouble(double[] inputs) {
            return prediction.applyAsDouble(inputs);
        }
    }

    /** Stationary tones with their fitted cosine amplitudes, phases and reference coordinates;
     * empty for models without quadrature estimates. */
    public List<SignalComponent.Tone> tones() {
        return evaluator instanceof FittedTones fit ? fit.tones() : List.of();
    }

    /** Executable structure supplied by the discovery family, when available. */
    public Optional<ScientificFormula> formula() {
        var prediction = evaluator instanceof FittedTones fit ? fit.prediction() : evaluator;
        return prediction instanceof ScientificFormula formula ? Optional.of(formula) : Optional.empty();
    }

    /** The currently executing scalar predictor, including a fitted model wrapped with a separate simple-constant proposal. */
    public Optional<ScientificFormula> archiveFormula() {
        var raw = SimpleConstantSearch.underlyingPredictor(evaluator);
        return raw instanceof ScientificFormula formula ? Optional.of(formula) : formula();
    }

    /**
     * Executable native description, including guards. Typed direct loops can supply an
     * output-equivalent ordered pure expansion; its trace counts replay operations only.
     * This accessor does not add algebraic search seeds.
     */
    public Optional<ScientificNativeProgram> nativeProgram() {
        var prediction = evaluator instanceof FittedTones fit ? fit.prediction() : evaluator;
        return ScientificNativeProgram.of(prediction);
    }

    /** Distinguishes consumer representations without treating display text as an executable contract. */
    public EquationModelCapabilities capabilities() {
        return EquationModelCapabilities.inspect(this);
    }

    /** Removes only this class's prediction-preserving fitted-tone metadata wrapper. */
    static ToDoubleFunction<double[]> underlyingPredictor(ToDoubleFunction<double[]> evaluator) {
        return evaluator instanceof FittedTones fit ? fit.prediction() : evaluator;
    }

    /** Constructs a hypothesis whose continuous parameter count is unknown. */
    public EquationModel(String family, String expression, int complexity, ToDoubleFunction<double[]> evaluator) {
        this(family, expression, complexity, -1, evaluator);
    }

    /** Evaluates one observation. An undefined real value can produce NaN or infinity. */
    public double predict(double[] inputs) {
        return evaluator.applyAsDouble(inputs);
    }
}
