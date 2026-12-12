package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.function.DoubleUnaryOperator;

/**
 * Bounded inverse design of x'' + damping(t) x' + stiffness(t) x = forcing(t).
 * Adapted from Paul, Wong, Chaplain, Li and Horsley (2026),
 * <a href="https://arxiv.org/abs/2612.12898v1">Inverse-designed acoustic scattering
 * through time-varying oscillator dynamics</a>, equations (9), (10) and (13)
 * (bibliography key {@code paul2026inverse}). This supplied-forcing model omits
 * the paper's acoustic feedback, propagation and delays; forward validation is separate.
 */
public final class InverseOscillatorDesign {
    private InverseOscillatorDesign() {}

    /** Stiffness is squared angular frequency, not angular frequency. Negative controls require explicit bounds. */
    public record Control(double damping, double stiffness) {
        public Control {
            if (!Double.isFinite(damping) || !Double.isFinite(stiffness))
                throw new IllegalArgumentException("finite oscillator controls required");
        }
    }

    /** Prescribed trajectory and derivatives; the caller owns differentiation and forcing calibration. */
    public record Sample(double time, double displacement, double velocity, double acceleration, double forcing) {
        public Sample {
            if (!Double.isFinite(time) || !Double.isFinite(displacement) || !Double.isFinite(velocity)
                    || !Double.isFinite(acceleration) || !Double.isFinite(forcing)
                    || !Double.isFinite(forcing - acceleration))
                throw new IllegalArgumentException("finite trajectory and forcing samples required");
        }
    }

    public record Problem(List<Sample> samples, MultipleShooting.Bounds bounds, Control reference, Control scales) {
        public Problem {
            samples = List.copyOf(samples);
            Objects.requireNonNull(bounds);
            Objects.requireNonNull(reference);
            Objects.requireNonNull(scales);
            if (samples.size() < 2 || samples.size() > 16384 || bounds.lower().length != 2
                    || !(scales.damping > 0) || !(scales.stiffness > 0))
                throw new IllegalArgumentException("bounded samples, two controls and positive scales required");
            double[] lo = bounds.lower(), hi = bounds.upper();
            if (reference.damping < lo[0] || reference.damping > hi[0]
                    || reference.stiffness < lo[1] || reference.stiffness > hi[1])
                throw new IllegalArgumentException("reference must satisfy control bounds");
            for (int i = 1; i < samples.size(); i++) {
                double difference = samples.get(i).time - samples.get(i - 1).time;
                if (!(difference > 0) || !Double.isFinite(difference))
                    throw new IllegalArgumentException("strictly increasing finite sample times required");
            }
        }
    }

    public record Options(int maximumSamples, int maximumProjectionEvaluations, BoundedAffineProjection.Options projection) {
        public Options {
            Objects.requireNonNull(projection);
            if (maximumSamples < 2 || maximumSamples > 16384
                    || maximumProjectionEvaluations < 1 || maximumProjectionEvaluations > 4_000_000)
                throw new IllegalArgumentException("bounded inverse-design work required");
        }
        public static Options defaults() { return new Options(4096, 262144, BoundedAffineProjection.Options.defaults()); }
    }

    /** Optional physical slew limits couple both controls across the entire requested interval. */
    public record RateConstraints(Control maximumRates, BoundedAffineScheduleProjection.Options projection) {
        public RateConstraints {
            Objects.requireNonNull(maximumRates);
            Objects.requireNonNull(projection);
            if (maximumRates.damping < 0 || maximumRates.stiffness < 0)
                throw new IllegalArgumentException("nonnegative physical control rates required");
        }
    }

    /** Linear interpolation retains the sampled box bounds; it does not certify continuous trajectory accuracy. */
    public record Schedule(double[] times, List<Control> controls) {
        public Schedule {
            times = times.clone();
            controls = List.copyOf(controls);
            if (times.length < 2 || times.length > 16384 || times.length != controls.size())
                throw new IllegalArgumentException("matching bounded schedule required");
            for (int i = 0; i < times.length; i++) {
                if (!Double.isFinite(times[i]) || i > 0 && (!(times[i] > times[i - 1])
                        || !Double.isFinite(times[i] - times[i - 1])))
                    throw new IllegalArgumentException("increasing finite schedule times required");
            }
        }
        @Override public double[] times() { return times.clone(); }

        /** No extrapolation: a control schedule is valid only on its explicit time interval. */
        public Control at(double time) {
            if (!Double.isFinite(time) || time < times[0] || time > times[times.length - 1])
                throw new IllegalArgumentException("time outside the control schedule");
            if (time == times[0]) return controls.getFirst();
            if (time == times[times.length - 1]) return controls.getLast();
            int index = Arrays.binarySearch(times, time);
            if (index >= 0) return controls.get(index);
            int right = -index - 1, left = right - 1;
            double fraction = (time - times[left]) / (times[right] - times[left]);
            Control a = controls.get(left), b = controls.get(right);
            return new Control(interpolate(a.damping, b.damping, fraction),
                    interpolate(a.stiffness, b.stiffness, fraction));
        }

        private static double interpolate(double a, double b, double fraction) {
            if (a == b) return a;
            return Math.clamp((1 - fraction) * a + fraction * b, Math.min(a, b), Math.max(a, b));
        }

        /** Adapter for the shared forward evaluator; forcing is prescribed, without hidden feedback or delay. */
        public MultipleShooting.Model model(DoubleUnaryOperator forcing) {
            Objects.requireNonNull(forcing);
            return new MultipleShooting.Model() {
                @Override public int stateDimension() { return 2; }
                @Override public int parameterDimension() { return 0; }
                @Override public int outputDimension() { return 1; }
                @Override public double[] derivative(double time, double[] state, double[] parameters) {
                    double boundedTime = endpointRoundoff(time);
                    Control control = at(boundedTime);
                    return new double[] {state[1], forcing.applyAsDouble(boundedTime)
                            - control.damping * state[1] - control.stiffness * state[0]};
                }
                @Override public double[] output(double time, double[] state, double[] parameters) {
                    return new double[] {state[0]};
                }
            };
        }

        private double endpointRoundoff(double time) {
            double first = times[0], last = times[times.length - 1];
            double firstSlack = 4 * Math.max(Math.ulp(first), Math.ulp(times[1]));
            double lastSlack = 4 * Math.max(Math.ulp(last), Math.ulp(times[times.length - 2]));
            if (time < first && first - time <= firstSlack) return first;
            if (time > last && time - last <= lastSlack) return last;
            return time;
        }
    }

    /** Empty schedule on any failed row; work counters also include failed projections. */
    public record Result(Optional<Schedule> schedule, BoundedAffineProjection.Status status,
                         int samplesSolved, int failedSample, int projectionEvaluations, double maximumResidual) {}

    public static Result design(Problem problem, Options options) {
        return design(problem, options, null);
    }

    /** Joint construction; the independent forward validation remains the caller's responsibility. */
    public static Result designWithRates(Problem problem, Options options, RateConstraints rates) {
        return designWithRates(problem, options, rates, null);
    }

    public static Result designWithRates(Problem problem, Options options, RateConstraints rates, CertificateWork work) {
        Objects.requireNonNull(problem); Objects.requireNonNull(options); Objects.requireNonNull(rates);
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("inverse design interrupted");
        if (work != null) work.charge(0);
        int count = problem.samples.size();
        if (count > options.maximumSamples || count > 4096)
            return new Result(Optional.empty(), BoundedAffineProjection.Status.RESOURCE_LIMIT, 0, -1, 0, 0);
        if (work != null) work.cells(40L * count + 32);
        double[] times = new double[count], targets = new double[count];
        double[][] coefficients = new double[count][2];
        for (int i = 0; i < count; i++) {
            if (work != null) work.charge(0);
            Sample sample = problem.samples.get(i);
            times[i] = sample.time; targets[i] = sample.forcing - sample.acceleration;
            coefficients[i][0] = sample.velocity; coefficients[i][1] = sample.displacement;
        }
        var request = new BoundedAffineScheduleProjection.Request(times, coefficients, targets,
                new double[]{problem.reference.damping, problem.reference.stiffness},
                new double[]{problem.scales.damping, problem.scales.stiffness}, problem.bounds.toBoxBounds(),
                new double[]{rates.maximumRates.damping, rates.maximumRates.stiffness});
        var p = rates.projection;
        var bounded = new BoundedAffineScheduleProjection.Options(p.maximumSweeps(),
                Math.min(options.maximumProjectionEvaluations, p.maximumEvaluations()),
                p.absoluteTolerance(), p.relativeTolerance(), p.dualityTolerance());
        var result = BoundedAffineScheduleProjection.project(request, bounded, work);
        if (result.schedule().isEmpty()) return new Result(Optional.empty(), result.status(), 0, -1, result.evaluations(), 0);
        var found = result.schedule().orElseThrow();
        double[][] values = found.controls();
        var controls = new ArrayList<Control>();
        for (double[] value : values) controls.add(new Control(value[0], value[1]));
        return new Result(Optional.of(new Schedule(times, controls)), result.status(), count, -1,
                result.evaluations(), found.maximumEquationResidual());
    }

    /** Shares cancellation and projection work with the caller's subsequent forward evaluation. */
    public static Result design(Problem problem, Options options, CertificateWork work) {
        Objects.requireNonNull(problem);
        Objects.requireNonNull(options);
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("inverse design interrupted");
        if (work != null) work.charge(0);
        if (problem.samples.size() > options.maximumSamples)
            return new Result(Optional.empty(), BoundedAffineProjection.Status.RESOURCE_LIMIT, 0, 0, 0, 0);
        List<Control> controls = new ArrayList<>();
        double[] times = new double[problem.samples.size()];
        int evaluations = 0;
        double maximumResidual = 0;
        for (int i = 0; i < times.length; i++) {
            if (Thread.currentThread().isInterrupted()) throw new CancellationException("inverse design interrupted");
            int remaining = options.maximumProjectionEvaluations - evaluations;
            if (remaining <= 0) return new Result(Optional.empty(), BoundedAffineProjection.Status.RESOURCE_LIMIT,
                    controls.size(), i, evaluations, maximumResidual);
            Sample sample = problem.samples.get(i);
            var equation = new BoundedAffineProjection.Request(new double[] {sample.velocity, sample.displacement},
                    sample.forcing - sample.acceleration,
                    new double[] {problem.reference.damping, problem.reference.stiffness},
                    new double[] {problem.scales.damping, problem.scales.stiffness}, problem.bounds.toBoxBounds());
            var projectionOptions = new BoundedAffineProjection.Options(Math.min(remaining, options.projection.maximumEvaluations()),
                    options.projection.absoluteTolerance(), options.projection.relativeTolerance());
            var result = BoundedAffineProjection.project(equation, projectionOptions, work);
            evaluations += result.evaluations();
            if (result.control().isEmpty()) return new Result(Optional.empty(), result.status(), controls.size(),
                    i, evaluations, maximumResidual);
            double[] values = result.control().orElseThrow().values();
            controls.add(new Control(values[0], values[1]));
            times[i] = sample.time;
            maximumResidual = Math.max(maximumResidual, result.control().orElseThrow().absoluteResidual());
        }
        return new Result(Optional.of(new Schedule(times, controls)), BoundedAffineProjection.Status.FEASIBLE,
                controls.size(), -1, evaluations, maximumResidual);
    }
}
