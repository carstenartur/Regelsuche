package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Optional;

/** Fit a forced linear or cubic oscillator by Fourier projection of periodic input and output. */
public final class OscillatorBalance {
    private OscillatorBalance() {}

    /** Uniform observations of one complete settled period, without the repeated endpoint. */
    public record Period(double omega, double[] input, double[] output) {
        public Period {
            input = input.clone();
            output = output.clone();
            if (!(omega > 0)
                    || !Double.isFinite(omega)
                    || input.length != output.length
                    || input.length < 8) {
                throw new IllegalArgumentException("invalid angular frequency or period sampling");
            }
            for (int i = 0; i < input.length; i++) {
                if (!Double.isFinite(input[i]) || !Double.isFinite(output[i]))
                    throw new IllegalArgumentException("nonfinite samples");
            }
        }

        @Override
        public double[] input() {
            return input.clone();
        }

        @Override
        public double[] output() {
            return output.clone();
        }
    }

    /** y'' + damping*y' + stiffness*y + cubic*y^3 = gain*u. */
    public record Law(double damping, double stiffness, double cubic, double gain) {
        public Law {
            if (!Double.isFinite(damping)
                    || !Double.isFinite(stiffness)
                    || !Double.isFinite(cubic)
                    || !Double.isFinite(gain)) {
                throw new IllegalArgumentException("nonfinite law");
            }
        }

        public double acceleration(double y, double velocity, double input) {
            return gain * input - damping * velocity - stiffness * y - cubic * y * y * y;
        }
    }

    /**
     * The cubic feature is the transform of the measured cube. Its fundamental includes coupling
     * between the measured harmonics. Derivatives act as i*h*omega in Fourier coordinates.
     */
    public static Optional<Law> fit(List<Period> periods, boolean cubic, boolean includeThird) {
        int terms = cubic ? 4 : 3;
        int rows = Math.multiplyExact(periods.size(), includeThird ? 4 : 2);
        if (rows < terms) return Optional.empty();
        double[][] columns = new double[terms][rows];
        double[] target = new double[rows];
        int k = 0;
        for (Period period : periods) {
            for (int harmonic = 1; harmonic <= (includeThird ? 3 : 1); harmonic += 2) {
                double w = period.omega * harmonic;
                double yr = 0, yi = 0, cr = 0, ci = 0, ur = 0, ui = 0;
                int n = period.output.length;
                for (int j = 0; j < n; j++) {
                    double theta = 2 * Math.PI * harmonic * j / n;
                    double re = Math.cos(theta) / n, im = -Math.sin(theta) / n;
                    double y = period.output[j], y3 = y * y * y;
                    yr += re * y;
                    yi += im * y;
                    cr += re * y3;
                    ci += im * y3;
                    ur += re * period.input[j];
                    ui += im * period.input[j];
                }
                target[k] = -w * w * yr;
                target[k + 1] = -w * w * yi;
                columns[0][k] = w * yi;
                columns[0][k + 1] = -w * yr;
                columns[1][k] = -yr;
                columns[1][k + 1] = -yi;
                if (cubic) {
                    columns[2][k] = -cr;
                    columns[2][k + 1] = -ci;
                }
                columns[terms - 1][k] = ur;
                columns[terms - 1][k + 1] = ui;
                k += 2;
            }
        }
        double[] p = CenteredLeastSquares.solveUncenteredFullRank(columns, target);
        if (p == null
                || !Double.isFinite(p[0])
                || !Double.isFinite(p[1])
                || !Double.isFinite(p[terms - 1])
                || (cubic && !Double.isFinite(p[2]))) return Optional.empty();
        return Optional.of(new Law(p[0], p[1], cubic ? p[2] : 0, p[terms - 1]));
    }
}
