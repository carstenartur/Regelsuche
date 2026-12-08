package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Optional;

/** Finite-duration sinusoidal experiments; the caller supplies attainable settings. */
public final class SinusoidalExcitation {
    private SinusoidalExcitation() {}

    public record Drive(double amplitude, double omega, int cycles, int samplesPerCycle) {
        public Drive {
            if (!Double.isFinite(amplitude)
                    || !(omega > 0)
                    || !Double.isFinite(omega)
                    || cycles < 1
                    || samplesPerCycle < 8
                    || (long) cycles * samplesPerCycle > 1_000_000) {
                throw new IllegalArgumentException("invalid drive or integration budget");
            }
        }
    }

    public record State(double displacement, double velocity) {
        public State {
            if (!Double.isFinite(displacement) || !Double.isFinite(velocity))
                throw new IllegalArgumentException("nonfinite state");
        }
    }

    /**
     * Fundamental phase is relative to the cosine input. The state can initialize the next drive.
     */
    public record Response(State end, double amplitude, double phase) {}

    public record Choice(int index, double first, double second, double separation) {}

    /**
     * Simulate with classical fourth-order Runge-Kutta, measuring the fundamental in the final
     * period.
     */
    public static Optional<Response> predict(
            OscillatorBalance.Law law, Drive drive, State initial) {
        double y = initial.displacement, v = initial.velocity, re = 0, im = 0;
        int n = drive.samplesPerCycle;
        double step = 2 * Math.PI / (drive.omega * n);
        for (int i = 0; i < n * drive.cycles; i++) {
            int j = i % n;
            double angle = 2 * Math.PI * j / n;
            if (i >= (drive.cycles - 1) * n) {
                re += y * Math.cos(angle);
                im -= y * Math.sin(angle);
            }
            double mid = drive.amplitude * Math.cos(angle + Math.PI / n);
            double a1 = law.acceleration(y, v, drive.amplitude * Math.cos(angle));
            double v2 = v + .5 * step * a1;
            double a2 = law.acceleration(y + .5 * step * v, v2, mid);
            double v3 = v + .5 * step * a2;
            double a3 = law.acceleration(y + .5 * step * v2, v3, mid);
            double v4 = v + step * a3;
            double a4 =
                    law.acceleration(
                            y + step * v3, v4, drive.amplitude * Math.cos(angle + 2 * Math.PI / n));
            y += (step / 6) * (v + 2 * v2 + 2 * v3 + v4);
            v += (step / 6) * (a1 + 2 * a2 + 2 * a3 + a4);
            if (!Double.isFinite(y) || !Double.isFinite(v)) return Optional.empty();
        }
        if (!Double.isFinite(re) || !Double.isFinite(im)) return Optional.empty();
        return Optional.of(
                new Response(new State(y, v), 2 * Math.hypot(re, im) / n, Math.atan2(im, re)));
    }

    /**
     * Picks the largest amplitude separation exceeding two absolute error bounds, with frozen
     * initial state.
     */
    public static Optional<Choice> distinguish(
            OscillatorBalance.Law first,
            OscillatorBalance.Law second,
            List<Drive> menu,
            State initial,
            double absoluteError) {
        if (absoluteError < 0 || !Double.isFinite(absoluteError))
            throw new IllegalArgumentException("invalid absolute error");
        Choice best = null;
        for (int i = 0; i < menu.size(); i++) {
            var a = predict(first, menu.get(i), initial);
            var b = predict(second, menu.get(i), initial);
            if (a.isEmpty() || b.isEmpty()) continue;
            double x = a.orElseThrow().amplitude(),
                    z = b.orElseThrow().amplitude(),
                    gap = Math.abs(x - z);
            if (gap > 2 * absoluteError && (best == null || gap > best.separation()))
                best = new Choice(i, x, z, gap);
        }
        return Optional.ofNullable(best);
    }
}
