package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;

/** Bounded continuous-time state-space fitting with explicit segment states and continuity residuals. */
public final class MultipleShooting {
    private MultipleShooting() {}

    /**
     * A deterministic model; fitting calls receive copies and may not consult selection or evaluation observations.
     * Derivative callbacks may reuse their result buffers; the solver owns copies of retained RK4 stages.
     */
    public interface Model {
        int stateDimension();
        int parameterDimension();
        int outputDimension();
        double[] derivative(double time, double[] state, double[] parameters);
        double[] output(double time, double[] state, double[] parameters);
        /** Optional series context for known masses, controls or forcing; parameters remain shared. */
        default double[] derivative(int series, double time, double[] state, double[] parameters) {
            return derivative(time, state, parameters);
        }
        default double[] output(int series, double time, double[] state, double[] parameters) {
            return output(time, state, parameters);
        }
    }

    public record Bounds(double[] lower, double[] upper) {
        public Bounds {
            lower = lower.clone();
            upper = upper.clone();
            if (lower.length != upper.length || lower.length > 128 || !finite(lower) || !finite(upper))
                throw new IllegalArgumentException("matching finite bounds required");
            for (int i = 0; i < lower.length; i++) if (lower[i] > upper[i]) throw new IllegalArgumentException("ordered bounds required");
        }
        @Override public double[] lower() { return lower.clone(); }
        @Override public double[] upper() { return upper.clone(); }
        public BoxBounds toBoxBounds() { return new BoxBounds(lower, upper); }
        public static Bounds fromBoxBounds(BoxBounds bounds) { return new Bounds(bounds.lower(), bounds.upper()); }
        public static Bounds uniform(int dimension, double lower, double upper) {
            if (dimension < 0 || dimension > 128) throw new IllegalArgumentException("bounded dimension required");
            double[] lo = new double[dimension], hi = new double[dimension];
            Arrays.fill(lo, lower);
            Arrays.fill(hi, upper);
            return new Bounds(lo, hi);
        }
    }

    /** The initial state is an optimization seed at the first time, including unobserved state coordinates. */
    public record Segment(double[] times, double[][] observations, double[] initialState) {
        public Segment {
            times = times.clone();
            observations = copy(observations);
            initialState = initialState.clone();
            if (times.length < 2 || times.length > 1024 || observations.length != times.length
                    || initialState.length < 1 || initialState.length > 128 || !finite(initialState)
                    || observations[0].length < 1 || observations[0].length > 128)
                throw new IllegalArgumentException("invalid shooting segment dimensions");
            for (int k = 0; k < times.length; k++) if (!Double.isFinite(times[k])
                    || k > 0 && (!(times[k] > times[k - 1]) || !Double.isFinite(times[k] - times[k - 1]))
                    || observations[k].length != observations[0].length || !finite(observations[k]))
                throw new IllegalArgumentException("finite rectangular observations and increasing times required");
        }
        @Override public double[] times() { return times.clone(); }
        @Override public double[][] observations() { return copy(observations); }
        @Override public double[] initialState() { return initialState.clone(); }
    }

    /** Independent series; adjacent segments must share their endpoint time and observation exactly. */
    public record Series(List<Segment> segments) {
        public Series {
            segments = List.copyOf(segments);
            if (segments.isEmpty() || segments.size() > 64) throw new IllegalArgumentException("one to 64 segments required");
            for (int i = 1; i < segments.size(); i++) {
                var previous = segments.get(i - 1);
                var next = segments.get(i);
                if (previous.times[previous.times.length - 1] != next.times[0]
                        || !Arrays.equals(previous.observations[previous.observations.length - 1], next.observations[0]))
                    throw new IllegalArgumentException("adjacent segments must share time and observation");
            }
        }
    }

    public record Problem(Model model, List<Series> series, double[] initialParameters,
                          Bounds parameterBounds, Bounds stateBounds) {
        public Problem {
            Objects.requireNonNull(model);
            series = List.copyOf(series);
            initialParameters = initialParameters.clone();
            Objects.requireNonNull(parameterBounds);
            Objects.requireNonNull(stateBounds);
            if (series.isEmpty() || series.size() > 32 || model.stateDimension() < 1 || model.stateDimension() > 128
                    || model.parameterDimension() < 0 || model.parameterDimension() > 128
                    || model.outputDimension() < 1 || model.outputDimension() > 128
                    || initialParameters.length != model.parameterDimension() || !finite(initialParameters)
                    || parameterBounds.lower.length != initialParameters.length || stateBounds.lower.length != model.stateDimension())
                throw new IllegalArgumentException("matching bounded model, parameters, states and observations required");
            int segments = 0;
            for (var trajectory : series) for (var segment : trajectory.segments) {
                if (segment.initialState.length != model.stateDimension() || segment.observations[0].length != model.outputDimension())
                    throw new IllegalArgumentException("segment and model dimensions differ");
                requireWithin(segment.initialState, stateBounds);
                segments++;
            }
            if (segments > 64) throw new IllegalArgumentException("total shooting segment limit exceeded");
            requireWithin(initialParameters, parameterBounds);
        }
        @Override public double[] initialParameters() { return initialParameters.clone(); }
    }

    /** Work counts cover every objective evaluation and every RK4 step, including finite differences and rejected trials. */
    public record Options(int maximumIterations, int maximumEvaluations, int maximumVariables,
                          int maximumResiduals, long maximumIntegrationSteps, double maximumStep,
                          double continuityWeight, double continuityTolerance,
                          double finiteDifferenceStep, double convergenceTolerance) {
        public Options {
            if (maximumIterations < 1 || maximumIterations > 200 || maximumEvaluations < 1 || maximumEvaluations > 20_000
                    || maximumVariables < 1 || maximumVariables > 512 || maximumResiduals < 1 || maximumResiduals > 20_000
                    || maximumIntegrationSteps < 1 || maximumIntegrationSteps > 10_000_000
                    || !(maximumStep > 0) || !Double.isFinite(maximumStep)
                    || !(continuityWeight > 0) || continuityWeight > 1e12 || !Double.isFinite(continuityWeight)
                    || !(continuityTolerance > 0) || !Double.isFinite(continuityTolerance)
                    || !(finiteDifferenceStep > 0) || finiteDifferenceStep > .1 || !Double.isFinite(finiteDifferenceStep)
                    || !(convergenceTolerance > 0) || convergenceTolerance > .1 || !Double.isFinite(convergenceTolerance))
                throw new IllegalArgumentException("invalid bounded shooting options");
        }
        public static Options defaults() { return new Options(30, 500, 128, 4096, 250_000, .05, 1e4, 1e-5, 1e-5, 1e-8); }
    }

    /** Pure rollout limits: no finite differences, convergence criteria or Jacobian allocation. */
    public record EvaluationOptions(int maximumVariables, int maximumResiduals, long maximumIntegrationSteps,
                                    double maximumStep, double continuityWeight, double continuityTolerance) {
        public EvaluationOptions {
            if (maximumVariables < 1 || maximumVariables > 8192 || maximumResiduals < 1 || maximumResiduals > 20_000
                    || maximumIntegrationSteps < 1 || maximumIntegrationSteps > 10_000_000
                    || !(maximumStep > 0) || !Double.isFinite(maximumStep)
                    || !(continuityWeight > 0) || continuityWeight > 1e12 || !Double.isFinite(continuityWeight)
                    || !(continuityTolerance > 0) || !Double.isFinite(continuityTolerance))
                throw new IllegalArgumentException("invalid bounded evaluation options");
        }
        public static EvaluationOptions defaults() { return new EvaluationOptions(128, 4096, 250_000, .05, 1e4, 1e-5); }
        public static EvaluationOptions from(Options options) {
            return new EvaluationOptions(options.maximumVariables, options.maximumResiduals,
                    options.maximumIntegrationSteps, options.maximumStep, options.continuityWeight, options.continuityTolerance);
        }
    }

    public enum Status { CONVERGED, ITERATION_LIMIT, CONTINUITY_NOT_SATISFIED, RESOURCE_LIMIT, NUMERICAL_FAILURE }

    public record Boundary(int series, int segment, double time, double[] state) {
        public Boundary { state = state.clone(); }
        @Override public double[] state() { return state.clone(); }
    }

    public record Estimate(double[] parameters, List<Boundary> boundaries, double observationRms,
                           double maximumContinuityError, double objective) {
        public Estimate { parameters = parameters.clone(); boundaries = List.copyOf(boundaries); }
        @Override public double[] parameters() { return parameters.clone(); }
    }

    public record Result(Optional<Estimate> estimate, Status status, int iterations, int evaluations,
                         long integrationSteps, Options limits) {}

    public enum EvaluationStatus { EVALUATED, CONTINUITY_NOT_SATISFIED, RESOURCE_LIMIT, NUMERICAL_FAILURE }

    /** A single forward evaluation of the supplied parameters and segment states; no optimization is performed. */
    public record ForwardEvaluation(Optional<Estimate> estimate, EvaluationStatus status, int evaluations,
                                    long integrationSteps, Options limits) {}

    /** Evaluation-only result retains exactly the supplied rollout limits. */
    public record EvaluationResult(Optional<Estimate> estimate, EvaluationStatus status, int evaluations,
                                   long integrationSteps, EvaluationOptions limits) {}

    public static EvaluationResult evaluate(Problem problem, EvaluationOptions options) {
        return evaluate(problem, options, null);
    }

    /** Shares an operation ledger; each objective attempt and RK4 step costs one work unit. */
    public static EvaluationResult evaluate(Problem problem, EvaluationOptions options, CertificateWork work) {
        Objects.requireNonNull(problem);
        Objects.requireNonNull(options);
        checkCancelled();
        if (work != null) work.charge(0);
        var solver = new Solver(problem, null, options, work);
        return solver.pureResult(evaluateOnce(solver));
    }

    /**
     * Evaluates the supplied seeds once using the same RK4, residual and continuity calculation as {@link #fit}.
     * Bounds and work limits still apply, but free parameters and segment states remain unchanged. EVALUATED
     * means a finite evaluation with acceptable continuity, not that the observation error meets any target.
     * An interrupted thread throws {@link CancellationException} without clearing its interrupt flag.
     */
    public static ForwardEvaluation evaluate(Problem problem, Options options) {
        Objects.requireNonNull(problem);
        Objects.requireNonNull(options);
        checkCancelled();
        var solver = new Solver(problem, options);
        return solver.forwardResult(evaluateOnce(solver));
    }

    private static EvaluationStatus evaluateOnce(Solver solver) {
        if (solver.exceedsEvaluationDimensions()) return EvaluationStatus.RESOURCE_LIMIT;
        try {
            solver.best = solver.evaluate(solver.point);
            checkCancelled();
            if (solver.work != null) solver.work.charge(0);
            return EvaluationStatus.EVALUATED;
        } catch (Limit exhausted) {
            return EvaluationStatus.RESOURCE_LIMIT;
        } catch (ArithmeticException numerical) {
            return EvaluationStatus.NUMERICAL_FAILURE;
        }
    }

    /** Damped finite-difference Gauss-Newton with projected box bounds, shared QR and fixed-step RK4. */
    public static Result fit(Problem problem, Options options) {
        Objects.requireNonNull(problem);
        Objects.requireNonNull(options);
        checkCancelled();
        var solver = new Solver(problem, options);
        if (solver.exceedsDimensions()) return solver.result(Status.RESOURCE_LIMIT);
        try {
            solver.best = solver.evaluate(solver.point);
            double damping = 1e-5;
            for (int iteration = 0; iteration < options.maximumIterations; iteration++) {
                checkCancelled();
                if (solver.best.objective <= options.convergenceTolerance * options.convergenceTolerance)
                    return solver.result(Status.CONVERGED);
                double[][] jacobian = solver.jacobian();
                double[] step = solver.step(jacobian, damping);
                if (step == null) return solver.result(Status.NUMERICAL_FAILURE);
                boolean accepted = false;
                double before = solver.best.objective;
                for (int attempt = 0; attempt < 8; attempt++) {
                    double[] trial = solver.point.clone();
                    double fraction = Math.scalb(1.0, -attempt);
                    for (int j = 0; j < trial.length; j++) trial[j] = Math.clamp(trial[j] + fraction * step[j], solver.lower[j], solver.upper[j]);
                    Evaluation evaluation;
                    try { evaluation = solver.evaluate(trial); }
                    catch (ArithmeticException invalidTrial) { continue; }
                    if (evaluation.objective < solver.best.objective) {
                        solver.point = trial;
                        solver.best = evaluation;
                        accepted = true;
                        break;
                    }
                }
                solver.iterations++;
                if (accepted) {
                    damping = Math.max(1e-12, damping * .3);
                    if (before - solver.best.objective <= options.convergenceTolerance * Math.max(1, before))
                        return solver.result(Status.CONVERGED);
                } else {
                    damping *= 10;
                    if (damping > 1e8) return solver.result(Status.ITERATION_LIMIT);
                }
            }
            return solver.result(Status.ITERATION_LIMIT);
        } catch (Limit exhausted) {
            return solver.result(Status.RESOURCE_LIMIT);
        } catch (ArithmeticException numerical) {
            return solver.result(Status.NUMERICAL_FAILURE);
        }
    }

    private record Evaluation(double[] residual, double objective, double observationRms, double continuity) {}

    private static final class Solver {
        private final Problem problem;
        private final Options options;
        private final EvaluationOptions evaluationOptions;
        private final CertificateWork work;
        private final int variables;
        private final int residuals;
        private final int observed;
        private final double[] lower;
        private final double[] upper;
        private double[] point;
        private Evaluation best;
        private int evaluations;
        private int iterations;
        private long integrationSteps;

        Solver(Problem problem, Options options) {
            this(problem, options, EvaluationOptions.from(options), null);
        }

        Solver(Problem problem, Options options, EvaluationOptions evaluationOptions, CertificateWork work) {
            this.problem = problem;
            this.options = options;
            this.evaluationOptions = evaluationOptions;
            this.work = work;
            int segmentCount = 0, observationCount = 0, continuityCount = 0;
            for (var series : problem.series) {
                for (var segment : series.segments) { segmentCount++; observationCount += segment.times.length; }
                observationCount -= series.segments.size() - 1;
                continuityCount += series.segments.size() - 1;
            }
            observed = observationCount * problem.model.outputDimension();
            residuals = observed + continuityCount * problem.model.stateDimension();
            variables = problem.initialParameters.length + segmentCount * problem.model.stateDimension();
            point = new double[variables];
            lower = new double[variables];
            upper = new double[variables];
            int index = append(problem.initialParameters, problem.parameterBounds, 0);
            for (var series : problem.series) for (var segment : series.segments)
                index = append(segment.initialState, problem.stateBounds, index);
        }

        private int append(double[] values, Bounds bounds, int offset) {
            System.arraycopy(values, 0, point, offset, values.length);
            System.arraycopy(bounds.lower, 0, lower, offset, values.length);
            System.arraycopy(bounds.upper, 0, upper, offset, values.length);
            return offset + values.length;
        }

        private boolean exceedsEvaluationDimensions() {
            return variables > evaluationOptions.maximumVariables || residuals > evaluationOptions.maximumResiduals;
        }

        private boolean exceedsDimensions() {
            return exceedsEvaluationDimensions() || (long) variables * (residuals + variables) > 8_000_000;
        }

        private Evaluation evaluate(double[] trial) {
            checkCancelled();
            if (evaluations == (options == null ? 1 : options.maximumEvaluations)) throw new Limit();
            if (work != null) work.charge(1);
            evaluations++;
            double[] residual = new double[residuals];
            double[] parameters = Arrays.copyOf(trial, problem.initialParameters.length);
            int offset = parameters.length, row = 0;
            double observationNorm = 0, continuity = 0, norm = 0;
            for (int seriesIndex = 0; seriesIndex < problem.series.size(); seriesIndex++) {
                var series = problem.series.get(seriesIndex);
                for (int s = 0; s < series.segments.size(); s++) {
                var segment = series.segments.get(s);
                double[] state = Arrays.copyOfRange(trial, offset, offset + problem.model.stateDimension());
                offset += state.length;
                for (int k = 0; k < segment.times.length; k++) {
                    if (k > 0) state = integrate(seriesIndex, segment.times[k - 1], segment.times[k], state, parameters);
                    if (k == segment.times.length - 1 && s < series.segments.size() - 1) continue;
                    var output = problem.model.output(seriesIndex, segment.times[k], state.clone(), parameters.clone());
                    requireDimension(output, problem.model.outputDimension());
                    for (int a = 0; a < output.length; a++) {
                        double difference = output[a] - segment.observations[k][a];
                        observationNorm = Math.hypot(observationNorm, difference);
                        residual[row++] = difference;
                    }
                }
                if (s < series.segments.size() - 1) for (int a = 0; a < state.length; a++) {
                    double difference = state[a] - trial[offset + a];
                    continuity = Math.max(continuity, Math.abs(difference));
                    residual[row++] = Math.sqrt(evaluationOptions.continuityWeight) * difference;
                }
                }
            }
            for (double value : residual) norm = Math.hypot(norm, value);
            double objective = norm * norm;
            if (!Double.isFinite(objective)) throw new ArithmeticException("nonfinite shooting objective");
            return new Evaluation(residual, objective, observationNorm / Math.sqrt(observed), continuity);
        }

        private double[] integrate(int series, double begin, double end, double[] state, double[] parameters) {
            double requested = Math.max(1, Math.ceil((end - begin) / evaluationOptions.maximumStep));
            if (requested > evaluationOptions.maximumIntegrationSteps - integrationSteps) throw new Limit();
            int steps = (int) requested;
            double dt = (end - begin) / steps;
            double[] current = state.clone();
            for (int i = 0; i < steps; i++) {
                checkCancelled();
                if (work != null) work.charge(1);
                integrationSteps++;
                double t = begin + i * dt;
                double[] k1 = derivative(series, t, current, parameters);
                double[] k2 = derivative(series, t + .5 * dt, shifted(current, k1, .5 * dt), parameters);
                double[] k3 = derivative(series, t + .5 * dt, shifted(current, k2, .5 * dt), parameters);
                double[] k4 = derivative(series, t + dt, shifted(current, k3, dt), parameters);
                for (int a = 0; a < current.length; a++) current[a] += dt * (k1[a] + 2 * k2[a] + 2 * k3[a] + k4[a]) / 6;
                if (!finite(current)) throw new ArithmeticException("nonfinite integrated state");
            }
            return current;
        }

        private double[] derivative(int series, double time, double[] state, double[] parameters) {
            var value = problem.model.derivative(series, time, state.clone(), parameters.clone());
            requireDimension(value, state.length);
            return value.clone();
        }

        private double[][] jacobian() {
            double[][] result = new double[variables][residuals];
            for (int j = 0; j < variables; j++) {
                if (lower[j] == upper[j]) continue;
                double h = options.finiteDifferenceStep * Math.max(1, Math.abs(point[j]));
                double[] trial = point.clone();
                trial[j] = Math.min(upper[j], point[j] + h);
                if (trial[j] == point[j]) trial[j] = Math.max(lower[j], point[j] - h);
                double actual = trial[j] - point[j];
                if (actual == 0) continue;
                var evaluation = evaluate(trial);
                for (int r = 0; r < residuals; r++) result[j][r] = (evaluation.residual[r] - best.residual[r]) / actual;
            }
            return result;
        }

        private double[] step(double[][] jacobian, double damping) {
            double[][] columns = new double[variables][residuals + variables];
            double[] target = new double[residuals + variables];
            for (int r = 0; r < residuals; r++) target[r] = -best.residual[r];
            for (int j = 0; j < variables; j++) {
                System.arraycopy(jacobian[j], 0, columns[j], 0, residuals);
                double norm = 0;
                for (double value : jacobian[j]) norm = Math.hypot(norm, value);
                columns[j][residuals + j] = Math.sqrt(damping) * Math.max(1, norm);
            }
            var delta = CenteredLeastSquares.solveUncenteredFullRank(columns, target);
            return delta != null && finite(delta) ? delta : null;
        }

        private Result result(Status status) {
            if (best != null && (status == Status.CONVERGED || status == Status.ITERATION_LIMIT)
                    && best.continuity > evaluationOptions.continuityTolerance)
                status = Status.CONTINUITY_NOT_SATISFIED;
            return new Result(estimate(), status, iterations, evaluations, integrationSteps, options);
        }

        private EvaluationResult pureResult(EvaluationStatus status) {
            if (best != null && status == EvaluationStatus.EVALUATED && best.continuity > evaluationOptions.continuityTolerance)
                status = EvaluationStatus.CONTINUITY_NOT_SATISFIED;
            return new EvaluationResult(estimate(), status, evaluations, integrationSteps, evaluationOptions);
        }

        private ForwardEvaluation forwardResult(EvaluationStatus status) {
            if (best != null && status == EvaluationStatus.EVALUATED && best.continuity > evaluationOptions.continuityTolerance)
                status = EvaluationStatus.CONTINUITY_NOT_SATISFIED;
            return new ForwardEvaluation(estimate(), status, evaluations, integrationSteps, options);
        }

        private Optional<Estimate> estimate() {
            if (best == null) return Optional.empty();
            var boundaries = new ArrayList<Boundary>();
            int offset = problem.initialParameters.length;
            for (int t = 0; t < problem.series.size(); t++) {
                var segments = problem.series.get(t).segments;
                for (int s = 0; s < segments.size(); s++) {
                    var state = Arrays.copyOfRange(point, offset, offset + problem.model.stateDimension());
                    offset += state.length;
                    boundaries.add(new Boundary(t, s, segments.get(s).times[0], state));
                }
            }
            return Optional.of(new Estimate(Arrays.copyOf(point, problem.initialParameters.length), boundaries,
                    best.observationRms, best.continuity, best.objective));
        }
    }

    private static final class Limit extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private static double[] shifted(double[] state, double[] derivative, double step) {
        double[] result = state.clone();
        for (int a = 0; a < result.length; a++) result[a] += step * derivative[a];
        return result;
    }
    private static void requireWithin(double[] values, Bounds bounds) {
        for (int i = 0; i < values.length; i++) if (values[i] < bounds.lower[i] || values[i] > bounds.upper[i])
            throw new IllegalArgumentException("initial values must lie inside bounds");
    }
    private static void requireDimension(double[] values, int dimension) {
        if (values.length != dimension || !finite(values)) throw new ArithmeticException("nonfinite or mismatching model output");
    }
    private static boolean finite(double[] values) { return Arrays.stream(values).allMatch(Double::isFinite); }
    private static double[][] copy(double[][] values) { return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new); }
    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("multiple shooting interrupted");
    }
}
