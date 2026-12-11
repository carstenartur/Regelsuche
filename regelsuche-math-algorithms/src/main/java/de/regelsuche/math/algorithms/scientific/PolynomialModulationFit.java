package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;

/** Profiles linear trend/quadratures while jointly refining every mode's phase. */
final class PolynomialModulationFit {
    record State(double[][] phases, int envelopeDegree, double[][] columns, ResidualSpectrumSearch.Fit fit) {}
    private PolynomialModulationFit() {}

    static State refine(double[] z, double[] y, double[][] initial, int envelopeDegree,
                        int maxIterations, double maxOmega, ModulationWork work) {
        work.refinements++;
        State current = profile(z, y, copy(initial), envelopeDegree, work);
        for (int step = 0; step < maxIterations; step++) {
            work.iterations++;
            double[][] delta = step(z, current, work);
            State better = improve(z, y, current, delta, maxOmega, work);
            if (better == null) break;
            double improvement = current.fit().sse() - better.fit().sse();
            current = better;
            if (current.fit().sse() <= 1e-27 * y.length || improvement < 1e-14 * current.fit().sse()) break;
        }
        return current;
    }

    static State profile(double[] z, double[] y, double[][] phases, int degree, ModulationWork work) {
        int count = 2 + phases.length * 2 * (degree + 1);
        work.reserve((long) z.length * (12 + phases.length * (12 + 8 * degree + 4 * maximumDegree(phases))));
        var columns = new double[count][z.length];
        for (int i = 0; i < z.length; i++) {
            columns[0][i] = z[i];
            columns[1][i] = z[i] * z[i];
            for (int mode = 0; mode < phases.length; mode++) {
                double angle = phase(phases[mode], z[i]);
                double sine = Math.sin(angle), cosine = Math.cos(angle);
                double power = 1;
                for (int d = 0; d <= degree; d++) {
                    int at = 2 + 2 * (mode * (degree + 1) + d);
                    columns[at][i] = power * sine;
                    columns[at + 1][i] = power * cosine;
                    power *= z[i];
                }
            }
        }
        work.system(y.length, count);
        work.reserve((long) y.length * (4 * count + 12));
        return new State(phases, degree, columns, ResidualSpectrumSearch.profile(columns, y, new double[0]));
    }

    private static double[][] step(double[] z, State state, ModulationWork work) {
        int linear = state.columns().length;
        int nonlinear = Arrays.stream(state.phases()).mapToInt(p -> p.length).sum();
        work.reserve((long) z.length * (linear + 12L * nonlinear));
        var jacobian = Arrays.copyOf(state.columns(), linear + nonlinear);
        int at = linear;
        for (int mode = 0; mode < state.phases().length; mode++) {
            double[] quadrature = new double[z.length];
            for (int i = 0; i < z.length; i++) {
                for (int d = 0; d <= state.envelopeDegree(); d++) {
                    int col = 2 + 2 * (mode * (state.envelopeDegree() + 1) + d);
                    quadrature[i] += state.fit().slopes()[col] * state.columns()[col + 1][i]
                            - state.fit().slopes()[col + 1] * state.columns()[col][i];
                }
            }
            double[] power = z.clone();
            for (int p = 0; p < state.phases()[mode].length; p++) {
                var derivative = new double[z.length];
                for (int i = 0; i < z.length; i++) {
                    derivative[i] = power[i] * quadrature[i];
                    power[i] *= z[i];
                }
                jacobian[at++] = derivative;
            }
        }
        work.system(z.length, jacobian.length);
        var copy = Arrays.stream(jacobian).map(double[]::clone).toArray(double[][]::new);
        double[] adjustment = CenteredLeastSquares.solve(copy, state.fit().residual().clone());
        var result = new double[state.phases().length][];
        at = linear;
        for (int mode = 0; mode < result.length; mode++) {
            result[mode] = Arrays.copyOfRange(adjustment, at, at + state.phases()[mode].length);
            at += result[mode].length;
        }
        return result;
    }

    private static State improve(double[] z, double[] y, State current, double[][] delta,
                                 double maxOmega, ModulationWork work) {
        double largest = 0;
        for (double[] mode : delta) for (double value : mode) {
            if (!Double.isFinite(value)) return null;
            largest = Math.max(largest, Math.abs(value));
        }
        if (largest < 1e-12) return null;
        double fraction = Math.min(1, 2 / largest);
        for (int line = 0; line < 7; line++, fraction *= 0.5) {
            work.reserve(128L * delta.length * maximumDegree(delta));
            var next = copy(current.phases());
            for (int mode = 0; mode < next.length; mode++) for (int p = 0; p < next[mode].length; p++) {
                next[mode][p] += fraction * delta[mode][p];
            }
            if (!resolved(next, maxOmega)) continue;
            State proposal = profile(z, y, next, current.envelopeDegree(), work);
            if (proposal.fit().sse() < current.fit().sse()) return proposal;
        }
        return null;
    }

    static boolean resolved(double[][] phases, double maxOmega) {
        for (double[] mode : phases) {
            if (!resolvedMode(mode, maxOmega)) return false;
        }
        return true;
    }

    private static boolean resolvedMode(double[] mode, double maxOmega) {
        if (!frequencyAllowed(mode, -1, maxOmega) || !frequencyAllowed(mode, 1, maxOmega)) return false;
        double a = mode.length > 3 ? 12 * mode[3] : 0;
        double b = mode.length > 2 ? 6 * mode[2] : 0;
        double c = mode.length > 1 ? 2 * mode[1] : 0;
        if (a == 0) {
            if (b != 0 && !criticalAllowed(mode, -c / b, maxOmega)) return false;
        } else {
            double discriminant = b * b - 4 * a * c;
            if (!Double.isFinite(discriminant)) return false;
            if (discriminant >= 0) {
                double q = -.5 * (b + Math.copySign(Math.sqrt(discriminant), b));
                if (q == 0) {
                    if (!frequencyAllowed(mode, 0, maxOmega)) return false;
                } else if (!criticalAllowed(mode, q / a, maxOmega)
                        || !criticalAllowed(mode, c / q, maxOmega)) return false;
            }
        }
        return true;
    }

    private static boolean criticalAllowed(double[] mode, double location, double maxOmega) {
        return !Double.isFinite(location) || location <= -1 || location >= 1
                || frequencyAllowed(mode, location, maxOmega);
    }

    private static boolean frequencyAllowed(double[] mode, double z, double maxOmega) {
        double omega = 0;
        for (int p = mode.length - 1; p >= 0; p--) omega = omega * z + (p + 1) * mode[p];
        return omega >= Math.PI / 2 && omega <= maxOmega;
    }

    static double phase(double[] coefficients, double z) {
        double result = 0;
        for (int i = coefficients.length - 1; i >= 0; i--) result = (result + coefficients[i]) * z;
        return result;
    }

    private static int maximumDegree(double[][] phases) {
        return Arrays.stream(phases).mapToInt(p -> p.length).max().orElse(0);
    }

    private static double[][] copy(double[][] values) {
        return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new);
    }
}
