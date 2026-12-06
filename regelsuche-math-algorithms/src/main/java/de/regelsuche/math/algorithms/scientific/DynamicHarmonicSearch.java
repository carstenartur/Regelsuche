package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.ResidualSpectrumSearch.Axis;
import de.regelsuche.math.algorithms.scientific.ResidualSpectrumSearch.Fit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Variable projection for a quadratic background plus one harmonic with exponential damping, linear frequency drift, or both. */
final class DynamicHarmonicSearch {
    private DynamicHarmonicSearch() {}

    static void extend(Axis axis, double[] y, double scale, Fit trend, Fit stationary, double simpler, Fit bestStationary,
                       List<EquationModel> models) {
        // Exact stationary modes, including two beating frequencies, already explain the data.
        double floor = 1e-22 * trend.sse();
        if (bestStationary.sse() <= floor) return;
        double seed = stationary == null ? Double.NaN : stationary.omega()[0];
        // Charge for a frequency scan against the trend and an extra shape parameter against the stationary fit.
        double penalty = Math.exp(-2 * Math.log(y.length) / y.length);
        double ceiling = Math.min(trend.sse() * Math.exp(-(4 * Math.log(y.length) + 2 * Math.log(64)) / y.length),
                simpler * penalty);
        State damped = search(Shape.DAMPED, List.of(new Parameters(seed, 0, 0)), axis, y, scale, ceiling, models);
        var proposed = ChirpFrequencySeeds.estimate(axis.z(), trend.residual(), seed, axis.maxOmega());
        var chirpSeeds = Arrays.stream(proposed).map(p -> new Parameters(p[0], 0, p[1])).toList();
        State chirp = search(Shape.CHIRP, chirpSeeds, axis, y, scale, ceiling, models);
        if (damped == null && chirp == null) return;

        var jointSeeds = new ArrayList<Parameters>();
        double best = bestStationary.sse();
        if (damped != null) {
            jointSeeds.add(damped.parameters);
            best = Math.min(best, damped.fit.sse());
        }
        if (chirp != null) {
            jointSeeds.add(chirp.parameters);
            best = Math.min(best, chirp.fit.sse());
            if (damped != null) {
                jointSeeds.add(new Parameters(chirp.parameters.omega, damped.parameters.decay, chirp.parameters.drift));
            }
        }
        if (best > floor) search(Shape.COMBINED, jointSeeds, axis, y, scale, best * penalty, models);
    }

    private enum Shape {
        DAMPED(true, false, "damped_harmonic"), CHIRP(false, true, "linear_chirp"), COMBINED(true, true, "damped_chirp");

        final boolean damping;
        final boolean chirp;
        final String family;

        Shape(boolean damping, boolean chirp, String family) {
            this.damping = damping;
            this.chirp = chirp;
            this.family = family;
        }

        boolean resolved(Axis axis, Parameters p) {
            return p.omega >= axis.minOmega() && p.omega + Math.abs(p.drift) <= axis.maxOmega()
                    && p.omega > Math.abs(p.drift) && p.decay >= 0 && p.decay <= 5;
        }

        boolean active(Parameters p) {
            return (!damping || p.decay > 1e-6) && (!chirp || Math.abs(p.drift) > 1e-6);
        }

        double[][] columns(double[] z, Parameters p) {
            double[][] columns = new double[4][z.length];
            for (int i = 0; i < z.length; i++) {
                double t = z[i];
                columns[0][i] = t;
                columns[1][i] = t * t;
                double angle = p.omega * t + 0.5 * p.drift * t * t;
                double envelope = damping ? Math.exp(-p.decay * t) : 1;
                columns[2][i] = envelope * Math.sin(angle);
                columns[3][i] = envelope * Math.cos(angle);
            }
            return columns;
        }

        Parameters step(double[] z, double[][] columns, Fit fit) {
            int decayColumn = 5;
            int driftColumn = damping ? 6 : 5;
            int count = 5 + (damping ? 1 : 0) + (chirp ? 1 : 0);
            double[][] jacobian = Arrays.copyOf(columns, count);
            for (int j = 4; j < count; j++) jacobian[j] = new double[z.length];
            double a = fit.slopes()[2];
            double b = fit.slopes()[3];
            for (int i = 0; i < z.length; i++) {
                double t = z[i];
                double sine = columns[2][i];
                double cosine = columns[3][i];
                jacobian[4][i] = t * (a * cosine - b * sine);
                if (damping) jacobian[decayColumn][i] = -t * (a * sine + b * cosine);
                if (chirp) jacobian[driftColumn][i] = 0.5 * t * jacobian[4][i];
            }
            // Solve for linear nuisance directions alongside the two shape derivatives at every step.
            double[] delta = CenteredLeastSquares.solve(jacobian, fit.residual().clone());
            return new Parameters(Math.clamp(delta[4], -1, 1), damping ? Math.clamp(delta[decayColumn], -2, 2) : 0,
                    chirp ? Math.clamp(delta[driftColumn], -2, 2) : 0);
        }
    }

    private record Parameters(double omega, double decay, double drift) {
        Parameters shifted(Parameters delta, double fraction) {
            return new Parameters(omega + fraction * delta.omega, decay + fraction * delta.decay, drift + fraction * delta.drift);
        }
    }

    private record State(Parameters parameters, double[][] columns, Fit fit) {
        static State at(Shape shape, Parameters p, double[] z, double[] y) {
            double[][] columns = shape.columns(z, p);
            return new State(p, columns, ResidualSpectrumSearch.profile(columns, y, new double[] {p.omega}));
        }
    }

    private static State search(Shape shape, List<Parameters> seeds, Axis axis, double[] y, double scale,
                               double ceiling, List<EquationModel> models) {
        State best = null;
        for (Parameters initial : seeds) {
            if (!shape.resolved(axis, initial)) continue;
            State found = refine(shape, axis, y, State.at(shape, initial, axis.z(), y));
            if (!shape.active(found.parameters) || !(found.fit.sse() < ceiling)) continue;
            if (best == null || found.fit.sse() < best.fit.sse()) best = found;
        }
        if (best != null) {
            EquationModel model = model(shape, axis, best, scale);
            if (model == null) return null;
            models.add(model);
        }
        return best;
    }

    private static State refine(Shape shape, Axis axis, double[] y, State current) {
        for (int iteration = 0; iteration < 16; iteration++) {
            Parameters delta = shape.step(axis.z(), current.columns, current.fit);
            State next = improve(shape, axis, y, current, delta);
            if (next == current) break;
            current = next;
        }
        return current;
    }

    private static State improve(Shape shape, Axis axis, double[] y, State current, Parameters delta) {
        for (double fraction = 1; fraction >= 1.0 / 32; fraction *= 0.5) {
            Parameters updated = current.parameters.shifted(delta, fraction);
            if (!shape.resolved(axis, updated) || updated.equals(current.parameters)) continue;
            State next = State.at(shape, updated, axis.z(), y);
            if (next.fit.sse() < current.fit.sse()) return next;
        }
        return current;
    }

    private static EquationModel model(Shape shape, Axis axis, State state, double responseScale) {
        var p = state.parameters;
        double[] b = Arrays.stream(state.fit.slopes()).map(v -> v * responseScale).toArray();
        double intercept = state.fit.intercept() * responseScale;
        double scale = axis.scale();
        double omega = p.omega / scale;
        double decay = p.decay / scale;
        double acceleration = (p.drift / scale) / scale;
        if (!Double.isFinite(intercept) || !Arrays.stream(b).allMatch(Double::isFinite) || !(omega > 0)
                || !Double.isFinite(omega) || !Double.isFinite(decay) || !Double.isFinite(acceleration)
                || (shape.damping && decay == 0) || (shape.chirp && acceleration == 0)) return null;
        int index = axis.index();
        double origin = axis.origin();
        String z = "((x" + index + "-(" + origin + "))/" + scale + ")";
        String angle = "(" + p.omega + "*" + z + (shape.chirp ? "+(" + (0.5 * p.drift) + ")*" + z + "**2" : "") + ")";
        String envelope = shape.damping ? "exp(" + (-p.decay) + "*" + z + ")*" : "";
        String expression = intercept + "+(" + b[0] + ")*" + z + "+(" + b[1] + ")*" + z + "**2+" + envelope
                + "((" + b[2] + ")*sin(" + angle + ")+(" + b[3] + ")*cos(" + angle + "))";
        SignalComponent component = switch (shape) {
            case DAMPED -> new SignalComponent.Damped(index, axis.min(), axis.max(), omega, decay);
            case CHIRP -> new SignalComponent.Chirp(index, axis.min(), axis.max(), omega, acceleration);
            case COMBINED -> new SignalComponent.DampedChirp(index, axis.min(), axis.max(), omega, acceleration, decay);
        };
        var t = ScientificFormula.normalizedInput(index, origin, scale);
        var phase = ScientificFormula.literal(p.omega).multiply(t)
                .add(ScientificFormula.literal(0.5 * p.drift).multiply(t).multiply(t));
        var modulation = shape.damping ? ScientificFormula.literal(-p.decay).multiply(t).exp() : ScientificFormula.literal(1);
        var quadratures = ScientificFormula.literal(b[2]).multiply(phase.sin())
                .add(ScientificFormula.literal(b[3]).multiply(phase.cos()));
        var prediction = t.quadraticTrend(intercept, b[0], b[1]).add(modulation.multiply(quadratures));
        double halfDrift = 0.5 * p.drift;
        prediction = prediction.withDirectEvaluator(row -> {
            double coordinate = (row[index] - origin) / scale;
            double angleValue = p.omega * coordinate + halfDrift * coordinate * coordinate;
            double amplitude = shape.damping ? Math.exp(-p.decay * coordinate) : 1;
            return intercept + b[0] * coordinate + b[1] * coordinate * coordinate
                    + amplitude * (b[2] * Math.sin(angleValue) + b[3] * Math.cos(angleValue));
        }, shape.damping ? 20 : 18);
        return new EquationModel(shape.family, expression, shape == Shape.COMBINED ? 30 : 26,
                shape == Shape.COMBINED ? 8 : 7, prediction, component);
    }
}
