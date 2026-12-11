package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;

/** Shared assembly of particle weak rows and analytic observation sensitivities. */
final class ParticleWeakRows {
    private ParticleWeakRows() {}

    record Definition(ParticleDynamics.Spec spec, int[] columns, int[] activeSources, boolean[] fixed) {
        Definition { columns = columns.clone(); activeSources = activeSources.clone(); fixed = fixed.clone(); }
        @Override public int[] columns() { return columns.clone(); }
        @Override public int[] activeSources() { return activeSources.clone(); }
        @Override public boolean[] fixed() { return fixed.clone(); }
    }

    static int[] columns(ParticleDynamics.Spec spec, int[] sources, int n, int d) {
        int sourceTerms = spec.individual() ? sources.length : 1;
        int[] columns = new int[sourceTerms + (spec.linear() ? 1 : 0) + (spec.drift() ? d : 0)];
        for (int i = 0; i < sourceTerms; i++) columns[i] = spec.individual() ? sources[i] : 0;
        int original = spec.individual() ? n : 1, index = sourceTerms;
        if (spec.linear()) columns[index++] = original++;
        if (spec.drift()) for (int a = 0; a < d; a++) columns[index++] = original + a;
        return columns;
    }

    static ParticleDynamics.Law law(Definition definition, double[] coefficients, int dimension) {
        double[] full = new double[definition.spec.terms(definition.fixed.length, dimension)];
        for (int i = 0; i < coefficients.length; i++) full[definition.columns[i]] = coefficients[i];
        return ParticleDynamics.fittedLaw(definition.spec, definition.fixed, full, dimension).law();
    }

    static WeakErrorsInVariables.Problem build(List<ParticleDynamics.Trajectory> observations, Definition definition,
                                              NoiseAwareParticleDynamics.Options options, boolean sensitivities) {
        return build(observations, definition, options, sensitivities, false);
    }

    /** Every held-out particle is scored, including the zero acceleration claimed for a fixed particle. */
    static WeakErrorsInVariables.Problem selectionRows(List<ParticleDynamics.Trajectory> observations, Definition definition,
                                                      NoiseAwareParticleDynamics.Options options) {
        return build(observations, definition, options, false, true);
    }

    private static WeakErrorsInVariables.Problem build(List<ParticleDynamics.Trajectory> observations, Definition definition,
                                                       NoiseAwareParticleDynamics.Options options, boolean sensitivities,
                                                       boolean includeFixed) {
        int n = definition.fixed.length, d = observations.get(0).positions()[0][0].length;
        int window = options.structure().windowIntervals();
        long rowCount = 0, observationCount = 0;
        int evaluated = 0;
        for (boolean fixed : definition.fixed) if (includeFixed || !fixed) evaluated++;
        for (var trajectory : observations) {
            int samples = trajectory.times().length;
            rowCount += (long) ((samples - 1 - window) / options.windowStride() + 1) * evaluated * d * options.testFunctions().size();
            observationCount += (long) samples * n * d;
        }
        long entries = sensitivities ? rowCount * (window + 1) * n * d * (definition.columns.length + 1) : 0;
        if (rowCount < 1 || rowCount > options.regression().maximumRows()
                || observationCount > options.regression().maximumObservations()
                || entries > options.regression().maximumDerivativeEntries()) throw new Limit();
        double[] variances = new double[(int) observationCount];
        if (sensitivities) Arrays.fill(variances, options.positionStandardDeviation() * options.positionStandardDeviation());
        var rows = new ArrayList<WeakErrorsInVariables.Row>();
        int offset = 0;
        for (var trajectory : observations) {
            appendTrajectory(trajectory, definition, options, sensitivities, includeFixed, offset, rows);
            offset += trajectory.times().length * n * d;
        }
        return new WeakErrorsInVariables.Problem(rows, variances);
    }

    private static void appendTrajectory(ParticleDynamics.Trajectory trajectory, Definition definition,
                                         NoiseAwareParticleDynamics.Options options, boolean sensitivities, boolean includeFixed, int offset,
                                         List<WeakErrorsInVariables.Row> rows) {
        double[] times = trajectory.times(), masses = trajectory.masses();
        double[][][] positions = trajectory.positions();
        int window = options.structure().windowIntervals(), d = positions[0][0].length;
        for (int start = 0; start + window < times.length; start += options.windowStride()) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("particle weak rows interrupted");
            double[] localTimes = Arrays.copyOfRange(times, start, start + window + 1);
            for (var function : options.testFunctions()) {
                var weights = WeakTestFunctions.weights(localTimes, function);
                double[] targetWeights = weights.target(), featureWeights = weights.feature();
                for (int i = 0; i < masses.length; i++) if (includeFixed || !definition.fixed[i]) for (int a = 0; a < d; a++)
                    rows.add(row(positions, masses, localTimes, start, i, a, definition, targetWeights,
                            featureWeights, offset, sensitivities));
            }
        }
    }

    private static WeakErrorsInVariables.Row row(double[][][] positions, double[] masses, double[] times, int start,
                                                 int particle, int axis, Definition definition, double[] targetWeights,
                                                 double[] featureWeights, int offset, boolean derivatives) {
        int n = masses.length, d = positions[0][0].length, window = times.length - 1;
        double[] design = new double[definition.columns.length];
        double target = target(positions, times, start, particle, axis, targetWeights);
        // Fixed particles enter selection only: their actual law has no force features.
        if (definition.fixed[particle]) return new WeakErrorsInVariables.Row(design, target, List.of());
        var sensitivities = new ArrayList<WeakErrorsInVariables.Sensitivity>();
        for (int k = 0; k <= window; k++) {
            double[] features = ParticleDynamics.features(positions[start + k], masses, particle, axis, definition.spec);
            for (int c = 0; c < design.length; c++) design[c] += featureWeights[k] * features[definition.columns[c]];
            if (!derivatives) continue;
            double[][] jacobian = ParticleDynamics.featureJacobian(positions[start + k], masses, particle, axis, definition.spec);
            for (int coordinate = 0; coordinate < n * d; coordinate++) {
                double targetDerivative = coordinate == particle * d + axis ? targetWeights[k] : 0;
                double[] featureDerivative = new double[design.length];
                boolean nonzero = targetDerivative != 0;
                for (int c = 0; c < design.length; c++) {
                    featureDerivative[c] = featureWeights[k] * jacobian[coordinate][definition.columns[c]];
                    nonzero |= featureDerivative[c] != 0;
                }
                if (!Arrays.stream(featureDerivative).allMatch(Double::isFinite)) throw new ArithmeticException("nonfinite force sensitivity");
                if (nonzero) sensitivities.add(new WeakErrorsInVariables.Sensitivity(offset + (start + k) * n * d + coordinate,
                        targetDerivative, featureDerivative));
            }
        }
        if (!Arrays.stream(design).allMatch(Double::isFinite)) throw new ArithmeticException("nonfinite particle weak equation");
        return new WeakErrorsInVariables.Row(design, target, sensitivities);
    }

    private static double target(double[][][] positions, double[] times, int start, int particle, int axis, double[] weights) {
        int window = times.length - 1;
        double initial = positions[start][particle][axis];
        double displacement = positions[start + window][particle][axis] - initial, target = 0;
        for (int k = 0; k <= window; k++) {
            double u = (times[k] - times[0]) / (times[window] - times[0]);
            target += weights[k] * Math.fma(-u, displacement, positions[start + k][particle][axis] - initial);
        }
        if (!Double.isFinite(target)) throw new ArithmeticException("nonfinite particle weak target");
        return target;
    }

    static final class Limit extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
