package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.numeric.RootMeanSquareError;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;

/**
 * A scalar Hammerstein model: a symbolic input map followed by a stable two-pole filter.
 * The linear denominator is stable; an undefined or overflowing input expression can still
 * make an evaluation fail. This is not a stability certificate for nonlinear feedback.
 */
public final class StableSecondOrderDynamics {
    private StableSecondOrderDynamics() {}

    /** A numerical margin also protects repeated poles when coefficients are rounded to binary64. */
    public static final double MAXIMUM_POLE_RADIUS = .999999;

    public record Limits(int maximumSamples, long maximumMatrixCells, long maximumWork) {
        public Limits {
            if (maximumSamples < 2 || maximumSamples > 200_000
                    || maximumMatrixCells < 1 || maximumMatrixCells > 32_000_000
                    || maximumWork < 1 || maximumWork > 1_000_000_000) {
                throw new IllegalArgumentException("invalid bounded dynamics limits");
            }
        }

        public static Limits defaults() { return new Limits(8192, 200_000, 1_000_000); }
    }

    /**
     * Reservations count formula calls, scalar filter steps, weighted basis entries, residual
     * entries, copies and QR design cells. QR arithmetic is bounded separately by dimensions;
     * these units are not FLOPs or an equal-cost measure against other fitters. Failed attempts
     * retain their full reservation. Counts describe only this call, including initialization.
     */
    public record Work(long reserved, long formulaEvaluations, long filterSteps,
                       int qrSolves, int denominatorEvaluations) {}

    public enum Status { COMPLETED, CONVERGED, RESOURCE_LIMIT, NUMERICAL_FAILURE }

    /** Coefficients of q^2 + first*q + second; construction checks the stored coefficients. */
    public record Denominator(double first, double second) {
        public Denominator {
            if (!Double.isFinite(first) || !Double.isFinite(second)
                    || !(Math.abs(second) < 1) || !(1 + first + second > 0)
                    || !(1 - first + second > 0) || !(radius(first, second) < 1)) {
                throw new IllegalArgumentException("denominator must have both poles strictly inside the unit circle");
            }
        }

        /** Binary64 estimate for the stored coefficients, not an outward-rounded interval certificate. */
        public double poleRadius() { return radius(first, second); }

        /** Covers real, repeated and conjugate poles, checking the supplied radius in binary64. */
        public static Denominator fromReflection(double firstReflection, double secondReflection,
                                                  double maximumPoleRadius) {
            checkRadius(maximumPoleRadius);
            if (!Double.isFinite(firstReflection) || !Double.isFinite(secondReflection)
                    || Math.abs(firstReflection) > 1 || Math.abs(secondReflection) > 1) {
                throw new IllegalArgumentException("reflection coordinates must lie in [-1,1]");
            }
            double first = maximumPoleRadius * firstReflection * (1 + secondReflection);
            double second = maximumPoleRadius * maximumPoleRadius * secondReflection;
            // A rounded repeated-root polynomial can have slightly separated roots. Check the
            // actual coefficients, then shrink radially when needed; keep the computed radius <= R.
            for (int attempt = 0; attempt < 8; attempt++) {
                double actual = radius(first, second);
                if (actual <= maximumPoleRadius) return new Denominator(first, second);
                double factor = Math.min(Math.nextDown(maximumPoleRadius / actual), 1 - 32 * Math.ulp(1.0));
                first *= factor;
                second *= factor * factor;
            }
            throw new ArithmeticException("could not preserve the requested pole-radius bound");
        }
    }

    /** Transposed direct-form-II memory immediately before processing the next input. */
    public record State(double first, double second) {
        public State {
            if (!Double.isFinite(first) || !Double.isFinite(second)) {
                throw new IllegalArgumentException("state must be finite");
            }
        }

        public static State zero() { return new State(0, 0); }
    }

    public record Rollout(double[] outputs, State finalState) {
        public Rollout { outputs = outputs.clone(); Objects.requireNonNull(finalState, "finalState"); }
        @Override public double[] outputs() { return outputs.clone(); }
    }

    /** No partial output is reported as a successful forecast. */
    public record Forecast(Optional<Rollout> rollout, Status status, Work work) {}

    /** The state is at the end of the supplied past, not at the beginning of that past. */
    public record Initialization(Optional<State> state, double historyRmse, Status status, Work work) {}

    public record Model(Denominator denominator, ScientificFormula excitation) {
        public Model {
            Objects.requireNonNull(denominator, "denominator");
            checkFormula(excitation, 4096, 48);
        }

        /** Forecasts from a typed state. This API has no future-target argument. */
        public Forecast simulate(double[] futureInputs, State initial, Limits limits) {
            Objects.requireNonNull(futureInputs, "futureInputs");
            Objects.requireNonNull(initial, "initial");
            var meter = new Meter(limits);
            try {
                meter.dimensions(futureInputs.length, 3L * futureInputs.length + 8);
                finiteData(futureInputs);
                meter.reserve(5L * futureInputs.length);
                meter.formulaEvaluations += futureInputs.length;
                meter.filterSteps += futureInputs.length;
                double[] inputs = futureInputs.clone(), output = new double[inputs.length];
                double first = initial.first, second = initial.second;
                double[] row = new double[1];
                for (int i = 0; i < inputs.length; i++) {
                    cancelledAt(i);
                    row[0] = inputs[i];
                    double y = excitation.applyAsDouble(row) + first;
                    first = -denominator.first * y + second;
                    second = -denominator.second * y;
                    requireFinite(y, first, second);
                    output[i] = y;
                }
                return new Forecast(Optional.of(new Rollout(output, new State(first, second))),
                        Status.COMPLETED, meter.snapshot());
            } catch (LimitExceeded exhausted) {
                return new Forecast(Optional.empty(), Status.RESOURCE_LIMIT, meter.snapshot());
            } catch (ArithmeticException invalid) {
                return new Forecast(Optional.empty(), Status.NUMERICAL_FAILURE, meter.snapshot());
            }
        }

        /** Fits only two initial states from strictly past samples, with fixed model coefficients. */
        public Initialization initialize(double[] pastInputs, double[] pastOutputs, Limits limits) {
            matchingData(pastInputs, pastOutputs, 2);
            var meter = new Meter(limits);
            try {
                int n = pastInputs.length;
                meter.dimensions(n, 9L * n + 32);
                finiteData(pastInputs);
                finiteData(pastOutputs);
                meter.reserve(14L * n + 4);
                meter.formulaEvaluations += n;
                meter.filterSteps += 4L * n;
                double[] inputs = pastInputs.clone(), outputs = pastOutputs.clone();
                double[] drive = new double[n], response = new double[n], row = new double[1];
                for (int i = 0; i < n; i++) {
                    cancelledAt(i);
                    row[0] = inputs[i];
                    drive[i] = excitation.applyAsDouble(row);
                    requireFinite(drive[i]);
                }
                double[] forced = filter(denominator, drive, State.zero());
                double[][] columns = {
                        filter(denominator, null, new State(1, 0), n),
                        filter(denominator, null, new State(0, 1), n)};
                for (int i = 0; i < n; i++) response[i] = outputs[i] - forced[i];
                cancelled();
                meter.qrSolves++;
                double[] start = CenteredLeastSquares.solveUncenteredFullRank(columns, response);
                if (start == null) throw new ArithmeticException("unidentifiable history state");
                requireFinite(start);
                double first = start[0], second = start[1];
                double[] prediction = new double[n];
                for (int i = 0; i < n; i++) {
                    cancelledAt(i);
                    double y = drive[i] + first;
                    first = -denominator.first * y + second;
                    second = -denominator.second * y;
                    requireFinite(y, first, second);
                    prediction[i] = y;
                }
                cancelled();
                double rmse = RootMeanSquareError.compute(outputs, prediction, 0);
                requireFinite(rmse);
                return new Initialization(Optional.of(new State(first, second)), rmse,
                        Status.COMPLETED, meter.snapshot());
            } catch (LimitExceeded exhausted) {
                return new Initialization(Optional.empty(), Double.POSITIVE_INFINITY,
                        Status.RESOURCE_LIMIT, meter.snapshot());
            } catch (ArithmeticException invalid) {
                return new Initialization(Optional.empty(), Double.POSITIVE_INFINITY,
                        Status.NUMERICAL_FAILURE, meter.snapshot());
            }
        }

        /** Exact noise-free state from two past outputs; useful as an explicit initialization baseline. */
        public State stateFromPreviousOutputs(double previous, double previousPrevious) {
            requireFinite(previous, previousPrevious);
            double first = -denominator.first * previous - denominator.second * previousPrevious;
            double second = -denominator.second * previous;
            requireFinite(first, second);
            return new State(first, second);
        }
    }

    /** Basis expressions use only x0. Each has at most 256 syntax nodes and depth 32. */
    public record Configuration(List<ScientificFormula> basis, Limits limits, int maximumEvaluations,
                                double maximumPoleRadius, double parameterTolerance) {
        public Configuration {
            Objects.requireNonNull(basis, "basis");
            Objects.requireNonNull(limits, "limits");
            if (basis.isEmpty() || basis.size() > 8 || maximumEvaluations < 1 || maximumEvaluations > 10_000
                    || !(parameterTolerance > 0) || parameterTolerance > .1
                    || !Double.isFinite(parameterTolerance)) {
                throw new IllegalArgumentException("invalid bounded dynamics configuration");
            }
            checkRadius(maximumPoleRadius);
            for (var formula : basis) checkFormula(formula, 256, 32);
            basis = List.copyOf(basis);
        }

        public static Configuration defaults(List<ScientificFormula> basis) {
            return new Configuration(basis, Limits.defaults(), 64, .999, 1e-8);
        }
    }

    public record Estimate(Model model, State trainingInitialState, double trainingRmse) {}

    /** Both estimates use training data only. Empty means no finite fit was available. */
    public record Fit(Optional<Estimate> estimate, Optional<Estimate> initialEstimate,
                      Optional<Work> initialWork, Status status, Work work, Configuration configuration) {}

    public static Fit fit(double[] inputs, double[] outputs, Configuration configuration) {
        Objects.requireNonNull(configuration, "configuration");
        matchingData(inputs, outputs, configuration.basis.size() + 4);
        var meter = new Meter(configuration.limits);
        Solver solver = null;
        try {
            int n = inputs.length, width = configuration.basis.size();
            long parameters = width + 2L;
            // Includes persistent data/features, one candidate design, response, QR scratch,
            // and small coefficient vectors. No second design is live during the QR solve.
            meter.dimensions(n, n * (2L * width + 7) + parameters * parameters + 8 * parameters);
            finiteData(inputs);
            finiteData(outputs);
            meter.reserve(n * (width + 2L));
            solver = new Solver(inputs.clone(), outputs.clone(), configuration, meter);
            return solver.run();
        } catch (LimitExceeded exhausted) {
            return solver == null ? emptyFit(configuration, meter, Status.RESOURCE_LIMIT)
                    : solver.result(Status.RESOURCE_LIMIT);
        } catch (ArithmeticException invalid) {
            return solver == null ? emptyFit(configuration, meter, Status.NUMERICAL_FAILURE)
                    : solver.result(Status.NUMERICAL_FAILURE);
        }
    }

    private record Candidate(Estimate estimate, double firstReflection, double secondReflection) {}

    private static final class Solver {
        private final double[] outputs;
        private final Configuration configuration;
        private final Meter meter;
        private final double[][] features;
        private final int n, width;
        private Candidate best, initial;
        private Work initialWork;

        Solver(double[] inputs, double[] outputs, Configuration configuration, Meter meter) {
            this.outputs = outputs;
            this.configuration = configuration;
            this.meter = meter;
            n = inputs.length;
            width = configuration.basis.size();
            meter.formulaEvaluations += (long) n * width;
            features = new double[width][n];
            double[] row = new double[1];
            for (int j = 0; j < width; j++) {
                for (int i = 0; i < n; i++) {
                    cancelledAt(i);
                    row[0] = inputs[i];
                    features[j][i] = configuration.basis.get(j).applyAsDouble(row);
                    requireFinite(features[j][i]);
                }
            }
        }

        Fit run() {
            double[] seed = arxSeed();
            best = evaluate(seed[0], seed[1]);
            initial = best;
            if (best == null) return result(Status.NUMERICAL_FAILURE);
            initialWork = meter.snapshot();
            double step = .1;
            while (step >= configuration.parameterTolerance) {
                cancelled();
                if (best.estimate.trainingRmse == 0) {
                    return result(Status.CONVERGED);
                }
                Candidate origin = best;
                poll(origin, step);
                if (best == origin) step *= .5;
            }
            return result(Status.CONVERGED);
        }

        private void poll(Candidate origin, double step) {
            consider(origin, clamp(origin.firstReflection - step), origin.secondReflection);
            consider(origin, clamp(origin.firstReflection + step), origin.secondReflection);
            consider(origin, origin.firstReflection, clamp(origin.secondReflection - step));
            consider(origin, origin.firstReflection, clamp(origin.secondReflection + step));
        }

        private void consider(Candidate origin, double first, double second) {
            if (first == origin.firstReflection && second == origin.secondReflection) return;
            Candidate candidate;
            try { candidate = evaluate(first, second); }
            catch (ArithmeticException invalid) { return; }
            if (candidate != null && candidate.estimate.trainingRmse < best.estimate.trainingRmse) best = candidate;
        }

        private double[] arxSeed() {
            int rows = n - 2, parameters = width + 2;
            meter.reserve((long) rows * (parameters + 1) + (long) parameters * parameters);
            double[][] columns = new double[parameters][rows];
            double[] response = new double[rows];
            for (int i = 0; i < rows; i++) {
                cancelledAt(i);
                for (int j = 0; j < width; j++) columns[j][i] = features[j][i + 2];
                columns[width][i] = -outputs[i + 1];
                columns[width + 1][i] = -outputs[i];
                response[i] = outputs[i + 2];
            }
            cancelled();
            meter.qrSolves++;
            double[] coefficients = CenteredLeastSquares.solveUncenteredFullRank(columns, response);
            if (coefficients == null || !finite(coefficients)) return new double[]{0, 0};
            double radius = configuration.maximumPoleRadius;
            double second = clamp(coefficients[width + 1] / (radius * radius));
            double divisor = radius * (1 + second);
            double first = divisor == 0 ? 0 : clamp(coefficients[width] / divisor);
            return new double[]{first, second};
        }

        private Candidate evaluate(double firstReflection, double secondReflection) {
            cancelled();
            if (meter.denominatorEvaluations == configuration.maximumEvaluations) throw new LimitExceeded();
            int parameters = width + 2;
            meter.reserve(n * (3L * width + 9) + (long) parameters * parameters);
            meter.denominatorEvaluations++;
            meter.filterSteps += n * (parameters + 1L);
            Denominator denominator = Denominator.fromReflection(firstReflection, secondReflection,
                    configuration.maximumPoleRadius);
            double[][] columns = new double[parameters][];
            for (int j = 0; j < width; j++) columns[j] = filter(denominator, features[j], State.zero());
            columns[width] = filter(denominator, null, new State(1, 0), n);
            columns[width + 1] = filter(denominator, null, new State(0, 1), n);
            cancelled();
            meter.qrSolves++;
            double[] coefficients = CenteredLeastSquares.solveUncenteredFullRank(columns, outputs.clone());
            if (coefficients == null || !finite(coefficients)) return null;
            double first = coefficients[width], second = coefficients[width + 1];
            double[] prediction = new double[n];
            for (int i = 0; i < n; i++) {
                cancelledAt(i);
                double drive = 0;
                for (int j = 0; j < width; j++) drive += coefficients[j] * features[j][i];
                double y = drive + first;
                first = -denominator.first * y + second;
                second = -denominator.second * y;
                requireFinite(y, first, second);
                prediction[i] = y;
            }
            cancelled();
            double rmse = RootMeanSquareError.compute(outputs, prediction, 0);
            requireFinite(rmse);
            ScientificFormula excitation = ScientificFormula.literal(0);
            for (int j = 0; j < width; j++) {
                excitation = excitation.add(ScientificFormula.literal(coefficients[j])
                        .multiply(configuration.basis.get(j)));
            }
            var estimate = new Estimate(new Model(denominator, excitation),
                    new State(coefficients[width], coefficients[width + 1]), rmse);
            return new Candidate(estimate, firstReflection, secondReflection);
        }

        Fit result(Status status) {
            return new Fit(Optional.ofNullable(best).map(Candidate::estimate),
                    Optional.ofNullable(initial).map(Candidate::estimate), Optional.ofNullable(initialWork),
                    status, meter.snapshot(), configuration);
        }
    }

    private static Fit emptyFit(Configuration configuration, Meter meter, Status status) {
        return new Fit(Optional.empty(), Optional.empty(), Optional.empty(), status, meter.snapshot(), configuration);
    }

    private static double[] filter(Denominator denominator, double[] drive, State initial) {
        return filter(denominator, drive, initial, drive.length);
    }

    private static double[] filter(Denominator denominator, double[] drive, State initial, int count) {
        double[] output = new double[count];
        double first = initial.first, second = initial.second;
        for (int i = 0; i < count; i++) {
            cancelledAt(i);
            double y = (drive == null ? 0 : drive[i]) + first;
            first = -denominator.first * y + second;
            second = -denominator.second * y;
            requireFinite(y, first, second);
            output[i] = y;
        }
        return output;
    }

    private static double radius(double first, double second) {
        if (second == 0) return Math.abs(first);
        if (Math.abs(first) < Math.sqrt(Double.MIN_NORMAL) && Math.abs(second) < Double.MIN_NORMAL) {
            double scale = Math.max(Math.abs(first), Math.sqrt(Math.abs(second)));
            double normalizedFirst = first / scale, normalizedSecond = (second / scale) / scale;
            double discriminant = Math.fma(normalizedFirst, normalizedFirst, -4 * normalizedSecond);
            return discriminant < 0 ? Math.sqrt(second)
                    : scale * ((Math.abs(normalizedFirst) + Math.sqrt(discriminant)) * .5);
        }
        double discriminant = Math.fma(first, first, -4 * second);
        return discriminant < 0 ? Math.sqrt(second) : (Math.abs(first) + Math.sqrt(discriminant)) * .5;
    }

    private static void checkRadius(double radius) {
        if (!(radius > 0) || radius > MAXIMUM_POLE_RADIUS || !Double.isFinite(radius)) {
            throw new IllegalArgumentException("maximum pole radius must lie in (0,0.999999]");
        }
    }

    private static void checkFormula(ScientificFormula formula, int maximumNodes, int maximumDepth) {
        Objects.requireNonNull(formula, "formula");
        Expr tree = formula.portableTree().orElseThrow(
                () -> new IllegalArgumentException("a portable pure input expression is required"));
        int[] remaining = {maximumNodes};
        checkNode(tree, 0, maximumDepth, remaining);
    }

    private static void checkNode(Expr tree, int depth, int maximumDepth, int[] remaining) {
        if (depth > maximumDepth || --remaining[0] < 0) {
            throw new IllegalArgumentException("input expression exceeds syntax bounds");
        }
        if (tree instanceof VariableExpr variable && !variable.name().equals("x0")) {
            throw new IllegalArgumentException("input expression must use only x0");
        }
        if (tree instanceof FunctionExpr function) {
            for (Expr child : function.arguments()) checkNode(child, depth + 1, maximumDepth, remaining);
        }
    }

    private static void matchingData(double[] inputs, double[] outputs, int minimum) {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(outputs, "outputs");
        if (inputs.length != outputs.length || inputs.length < minimum) {
            throw new IllegalArgumentException("matching input/output arrays with sufficient samples required");
        }
    }

    private static double clamp(double value) { return Math.max(-1, Math.min(1, value)); }
    private static boolean finite(double[] values) {
        for (double value : values) if (!Double.isFinite(value)) return false;
        return true;
    }
    private static void finiteData(double[] values) {
        if (!finite(values)) throw new IllegalArgumentException("observations must be finite");
    }
    private static void requireFinite(double[] values) {
        if (!finite(values)) throw new ArithmeticException("non-finite dynamics evaluation");
    }
    private static void requireFinite(double value) {
        if (!Double.isFinite(value)) throw new ArithmeticException("non-finite dynamics evaluation");
    }
    private static void requireFinite(double first, double second) {
        requireFinite(first);
        requireFinite(second);
    }
    private static void requireFinite(double first, double second, double third) {
        requireFinite(first);
        requireFinite(second);
        requireFinite(third);
    }
    private static void cancelledAt(int index) { if ((index & 255) == 0) cancelled(); }
    private static void cancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("dynamics interrupted");
    }

    private static final class LimitExceeded extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private static final class Meter {
        private final Limits limits;
        private long reserved, formulaEvaluations, filterSteps;
        private int qrSolves, denominatorEvaluations;
        Meter(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); cancelled(); }
        void dimensions(int samples, long cells) {
            cancelled();
            if (samples > limits.maximumSamples || cells > limits.maximumMatrixCells) throw new LimitExceeded();
        }
        void reserve(long amount) {
            cancelled();
            if (amount > limits.maximumWork - reserved) throw new LimitExceeded();
            reserved += amount;
        }
        Work snapshot() { return new Work(reserved, formulaEvaluations, filterSteps, qrSolves, denominatorEvaluations); }
    }
}
