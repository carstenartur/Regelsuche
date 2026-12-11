package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.scientific.MultipleShooting;
import de.regelsuche.math.algorithms.scientific.InverseOscillatorDesign;
import de.regelsuche.math.algorithms.scientific.NoiseAwareParticleDynamics;
import de.regelsuche.math.algorithms.scientific.ParticleDynamics;
import de.regelsuche.math.algorithms.scientific.WeakErrorsInVariables;
import java.util.List;

/** Public experimental dynamics contracts; all mathematical work is delegated to the shared core. */
public final class DynamicsDiscovery {
    private DynamicsDiscovery() {}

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
