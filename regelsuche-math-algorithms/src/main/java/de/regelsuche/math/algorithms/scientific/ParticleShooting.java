package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Particle adaptation of the common multiple-shooting model; force evaluation remains in ParticleDynamics. */
final class ParticleShooting {
    private ParticleShooting() {}

    static MultipleShooting.Result refine(List<ParticleDynamics.Trajectory> fitting, ParticleWeakRows.Definition definition,
                                          double[] coefficients, NoiseAwareParticleDynamics.Refinement configuration) {
        int n = fitting.get(0).masses().length, d = fitting.get(0).positions()[0][0].length;
        int stateDimension = 2 * n * d;
        if (!fitsLimits(fitting, coefficients.length, stateDimension, configuration))
            return failure(MultipleShooting.Status.RESOURCE_LIMIT, configuration);
        for (double coefficient : coefficients) if (Math.abs(coefficient) > configuration.parameterBound())
            return failure(MultipleShooting.Status.NUMERICAL_FAILURE, configuration);
        final List<MultipleShooting.Series> series;
        try { series = series(fitting, definition.fixed(), d, configuration); }
        catch (ArithmeticException invalidSeed) { return failure(MultipleShooting.Status.NUMERICAL_FAILURE, configuration); }
        var masses = fitting.stream().map(ParticleDynamics.Trajectory::masses).toList();
        var model = new ParticleModel(n, d, definition, masses);
        var problem = new MultipleShooting.Problem(model, series, coefficients,
                MultipleShooting.Bounds.uniform(coefficients.length, -configuration.parameterBound(), configuration.parameterBound()),
                stateBounds(definition.fixed(), d, configuration.stateBound()));
        return MultipleShooting.fit(problem, configuration.options());
    }

    private static boolean fitsLimits(List<ParticleDynamics.Trajectory> fitting, int parameters, int stateDimension,
                                      NoiseAwareParticleDynamics.Refinement configuration) {
        long segments = 0, residuals = 0;
        for (var t : fitting) {
            int count = (t.times().length - 2) / configuration.segmentIntervals() + 1;
            segments += count;
            residuals += (long) t.times().length * (stateDimension / 2) + (long) (count - 1) * stateDimension;
        }
        long variables = parameters + segments * stateDimension;
        return stateDimension <= 128 && segments <= 64 && variables <= configuration.options().maximumVariables()
                && residuals <= configuration.options().maximumResiduals()
                && variables * (residuals + variables) <= 8_000_000;
    }

    private static List<MultipleShooting.Series> series(List<ParticleDynamics.Trajectory> fitting, boolean[] fixed, int dimension,
                                                       NoiseAwareParticleDynamics.Refinement configuration) {
        var result = new ArrayList<MultipleShooting.Series>();
        for (var trajectory : fitting) {
            double[] times = trajectory.times();
            double[][][] x = trajectory.positions(), v = trajectory.velocities();
            var parts = new ArrayList<MultipleShooting.Segment>();
            for (int start = 0; start < times.length - 1; start += configuration.segmentIntervals()) {
                int end = Math.min(times.length - 1, start + configuration.segmentIntervals());
                parts.add(segment(times, x, v, start, end, fixed, dimension, configuration.stateBound()));
            }
            result.add(new MultipleShooting.Series(parts));
        }
        return List.copyOf(result);
    }

    private static MultipleShooting.Segment segment(double[] times, double[][][] x, double[][][] v, int start, int end,
                                                     boolean[] fixed, int d, double stateBound) {
        int n = fixed.length;
        double[][] observations = new double[end - start + 1][n * d];
        for (int k = start; k <= end; k++) for (int p = 0; p < n; p++)
            System.arraycopy(x[k][p], 0, observations[k - start], p * d, d);
        double[] initial = new double[2 * n * d];
        for (int p = 0; p < n; p++) {
            System.arraycopy(x[start][p], 0, initial, p * d, d);
            if (!fixed[p]) System.arraycopy(v[start][p], 0, initial, n * d + p * d, d);
        }
        for (double value : initial) if (Math.abs(value) > stateBound) throw new ArithmeticException("state seed exceeds bound");
        return new MultipleShooting.Segment(Arrays.copyOfRange(times, start, end + 1), observations, initial);
    }

    private static MultipleShooting.Bounds stateBounds(boolean[] fixed, int d, double bound) {
        int half = fixed.length * d;
        double[] lower = new double[2 * half], upper = new double[2 * half];
        Arrays.fill(lower, -bound);
        Arrays.fill(upper, bound);
        for (int p = 0; p < fixed.length; p++) if (fixed[p]) for (int a = 0; a < d; a++) {
            lower[half + p * d + a] = 0;
            upper[half + p * d + a] = 0;
        }
        return new MultipleShooting.Bounds(lower, upper);
    }

    private static MultipleShooting.Result failure(MultipleShooting.Status status, NoiseAwareParticleDynamics.Refinement configuration) {
        return new MultipleShooting.Result(Optional.empty(), status, 0, 0, 0, configuration.options());
    }

    private static final class ParticleModel implements MultipleShooting.Model {
        private final int particles;
        private final int dimension;
        private final ParticleWeakRows.Definition definition;
        private final List<double[]> masses;

        ParticleModel(int particles, int dimension, ParticleWeakRows.Definition definition, List<double[]> masses) {
            this.particles = particles;
            this.dimension = dimension;
            this.definition = definition;
            this.masses = List.copyOf(masses);
        }

        @Override public int stateDimension() { return 2 * particles * dimension; }
        @Override public int parameterDimension() { return definition.columns().length; }
        @Override public int outputDimension() { return particles * dimension; }
        @Override public double[] derivative(double time, double[] state, double[] parameters) {
            return derivative(0, time, state, parameters);
        }
        @Override public double[] derivative(int series, double time, double[] state, double[] parameters) {
            var law = ParticleWeakRows.law(definition, parameters, dimension);
            double[][] positions = new double[particles][dimension];
            for (int p = 0; p < particles; p++) System.arraycopy(state, p * dimension, positions[p], 0, dimension);
            double[][] acceleration = law.acceleration(positions, masses.get(series));
            double[] result = new double[state.length];
            boolean[] fixed = definition.fixed();
            for (int p = 0; p < particles; p++) if (!fixed[p]) for (int a = 0; a < dimension; a++) {
                result[p * dimension + a] = state[particles * dimension + p * dimension + a];
                result[particles * dimension + p * dimension + a] = acceleration[p][a];
            }
            return result;
        }
        @Override public double[] output(double time, double[] state, double[] parameters) {
            return Arrays.copyOf(state, particles * dimension);
        }
    }
}
