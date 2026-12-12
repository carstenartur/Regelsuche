package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.dynamics.InverseControlDiscovery;
import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.NoiseAwareParticleDynamics;
import de.regelsuche.math.algorithms.scientific.ParticleDynamics;
import de.regelsuche.math.algorithms.scientific.WeakErrorsInVariables;
import de.regelsuche.math.algorithms.scientific.ScientificDerivatives;
import de.regelsuche.math.algorithms.scientific.ScientificFormula;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Stable dynamics entry points; empirical strategy qualification remains opt-in and separate from API stability. */
public final class DynamicsDiscovery {
    private DynamicsDiscovery() {}

    /** Analytic time derivatives; a noisy measurement fit is a separate, empirical modeling step. */
    public static ScientificDerivatives.Result prepareTimeDerivatives(ScientificFormula source, double lowerTime,
                                                                      double upperTime, IterationLimits limits) {
        return ScientificDerivatives.differentiate(source, lowerTime, upperTime, limits);
    }

    public static NoiseAwareParticleDynamics.Result fitParticles(List<ParticleDynamics.Trajectory> fitting,
            List<ParticleDynamics.Trajectory> selection, NoiseAwareParticleDynamics.Options options) {
        return ParticleDynamics.fit(fitting, selection, options);
    }

    public static WeakErrorsInVariables.Result fitWeakEquations(WeakErrorsInVariables.Problem problem,
                                                               WeakErrorsInVariables.Options options) {
        return WeakErrorsInVariables.fit(problem, options);
    }

    public static MultipleShooting.Result fitStateSpace(MultipleShooting.Problem problem, MultipleShooting.Options options) {
        return MultipleShooting.fit(problem, options);
    }

    /** Evaluate the supplied states and parameters once, without fitting or a convergence claim. */
    public static MultipleShooting.ForwardEvaluation evaluateStateSpace(MultipleShooting.Problem problem,
                                                                         MultipleShooting.Options options) {
        return MultipleShooting.evaluate(problem, options);
    }

    /** Pure rollout contract, without optimization controls or a Jacobian memory reservation. */
    public static MultipleShooting.EvaluationResult evaluateStateSpace(MultipleShooting.Problem problem,
                                                                      MultipleShooting.EvaluationOptions options) {
        return MultipleShooting.evaluate(problem, options);
    }

    /** Compose inverse construction and independent trajectory acceptance with one bound request. */
    public static InverseControlDiscovery.Result designAndValidateOscillator(InverseControlDiscovery.Request request) {
        return InverseControlDiscovery.execute(request);
    }

    public static InverseControlDiscovery.Result designAndValidateOscillator(InverseControlDiscovery.Request request,
                                                                            BooleanSupplier cancellation) {
        return InverseControlDiscovery.execute(request, cancellation);
    }

    /** Design bounded controls from an explicitly prescribed trajectory and its derivatives. */
    public static InverseOscillatorDesign.Result designOscillator(InverseOscillatorDesign.Problem problem,
                                                                  InverseOscillatorDesign.Options options) {
        return InverseOscillatorDesign.design(problem, options);
    }

    public static NoiseAwareParticleDynamics.RolloutSelection selectRollouts(List<ParticleDynamics.Law> hypotheses,
            List<ParticleDynamics.Trajectory> selection, NoiseAwareParticleDynamics.RolloutOptions options) {
        return NoiseAwareParticleDynamics.selectRollouts(hypotheses, selection, options);
    }
}
