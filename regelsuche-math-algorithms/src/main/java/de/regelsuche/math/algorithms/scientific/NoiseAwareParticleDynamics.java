package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CancellationException;
import java.util.stream.IntStream;

/** Explicit experimental particle search with shared-noise covariance, sparse sources and untouched selection trajectories. */
public final class NoiseAwareParticleDynamics {
    private NoiseAwareParticleDynamics() {}

    public enum Selection {
        /** All particle balances plus noise-adjusted position stationarity for fixed hypotheses. */
        WEAK_BALANCE,
        ROLLOUT
    }
    public enum Status { COMPLETE, RESOURCE_LIMIT, NO_IDENTIFIABLE_CANDIDATE }

    /** The step budget covers the whole candidate portfolio, not each rollout separately. */
    public record RolloutOptions(double maximumStep, long maximumSteps, boolean includeVelocity) {
        public RolloutOptions {
            if (!(maximumStep > 0) || !Double.isFinite(maximumStep) || maximumSteps < 1 || maximumSteps > 10_000_000)
                throw new IllegalArgumentException("positive integration step and bounded total work required");
        }
        public static RolloutOptions defaults() { return new RolloutOptions(.01, 1_000_000, false); }
    }

    public record Refinement(int segmentIntervals, MultipleShooting.Options options, double parameterBound, double stateBound) {
        public Refinement {
            Objects.requireNonNull(options);
            if (segmentIntervals < 1 || segmentIntervals > 1023 || !(parameterBound > 0) || !Double.isFinite(parameterBound)
                    || !(stateBound > 0) || !Double.isFinite(stateBound)) throw new IllegalArgumentException("bounded shooting configuration required");
        }
    }

    /** All extensions are explicit. Source supports and parameter fits are generated from fitting trajectories alone. */
    public record Options(ParticleDynamics.Options structure, double positionStandardDeviation,
                          List<WeakTestFunctions.Function> testFunctions, int windowStride, boolean covarianceAware,
                          int maximumActiveSources, int maximumSparseSupports, Selection selection,
                          RolloutOptions rollout, WeakErrorsInVariables.Options regression, Optional<Refinement> refinement) {
        public Options {
            Objects.requireNonNull(structure);
            testFunctions = List.copyOf(testFunctions);
            Objects.requireNonNull(selection);
            Objects.requireNonNull(rollout);
            Objects.requireNonNull(regression);
            Objects.requireNonNull(refinement);
            if (!Double.isFinite(positionStandardDeviation) || positionStandardDeviation < 0 || positionStandardDeviation > 1e100
                    || structure.windowIntervals() < 2 || windowStride < 1 || windowStride > structure.windowIntervals()
                    || testFunctions.isEmpty() || testFunctions.size() > 33 || testFunctions.stream().distinct().count() != testFunctions.size()
                    || maximumActiveSources < 0 || maximumActiveSources > 64 || maximumSparseSupports < 0 || maximumSparseSupports > 128)
                throw new IllegalArgumentException("invalid bounded noise-aware particle options");
            for (var function : testFunctions) if (structure.windowIntervals() + 1 < 2 * function.frequency() + 3)
                throw new IllegalArgumentException("window cannot resolve test-function frequency");
        }
        public static Options defaults(ParticleDynamics.Options structure, double positionStandardDeviation) {
            return new Options(structure, positionStandardDeviation, List.of(WeakTestFunctions.Function.polynomial()),
                    Math.max(1, structure.windowIntervals() / 2), true, 0, 0, Selection.ROLLOUT,
                    RolloutOptions.defaults(), WeakErrorsInVariables.Options.defaults(), Optional.empty());
        }
        public Options withSpectral(int maximumFrequency) {
            return new Options(structure, positionStandardDeviation, WeakTestFunctions.spectralFamily(maximumFrequency), windowStride,
                    covarianceAware, maximumActiveSources, maximumSparseSupports, selection, rollout, regression, refinement);
        }
        public Options withSparseSources(int active, int supports) {
            return new Options(structure, positionStandardDeviation, testFunctions, windowStride, covarianceAware, active, supports,
                    selection, rollout, regression, refinement);
        }
        public Options withCovariance(boolean enabled) {
            return new Options(structure, positionStandardDeviation, testFunctions, windowStride, enabled, maximumActiveSources,
                    maximumSparseSupports, selection, rollout, regression, refinement);
        }
        public Options withSelection(Selection method) {
            return new Options(structure, positionStandardDeviation, testFunctions, windowStride, covarianceAware, maximumActiveSources,
                    maximumSparseSupports, method, rollout, regression, refinement);
        }
        public Options withRefinement(Refinement configuration) {
            return new Options(structure, positionStandardDeviation, testFunctions, windowStride, covarianceAware, maximumActiveSources,
                    maximumSparseSupports, selection, rollout, regression, Optional.of(configuration));
        }
    }

    public record Candidate(ParticleDynamics.Law law, double selectionError, int fittedParameters, int[] activeSources,
                            WeakErrorsInVariables.Result regression, Optional<MultipleShooting.Result> refinement) {
        public Candidate { activeSources = activeSources.clone(); }
        @Override public int[] activeSources() { return activeSources.clone(); }
    }

    public record Diagnostics(int examinedCandidates, int unidentifiableCandidates, int numericalFailures,
                              boolean candidateLimitReached, boolean sparseSupportLimitReached, boolean rowLimitReached, boolean rolloutLimitReached,
                              long rolloutSteps, long refinementSteps, int refinementFailures) {}

    /** Candidate order is generation order and independent of selection values. Selection never triggers a refit. */
    public record Result(Optional<Candidate> selected, List<Candidate> candidates, Status status, Diagnostics diagnostics, Options limits) {
        public Result { candidates = List.copyOf(candidates); }
    }

    public record RolloutSelection(OptionalInt selectedIndex, double[] errors, long integrationSteps, boolean resourceLimitReached) {
        public RolloutSelection { errors = errors.clone(); }
        @Override public double[] errors() { return errors.clone(); }
    }

    public static Result fit(List<ParticleDynamics.Trajectory> fitting, List<ParticleDynamics.Trajectory> selection, Options options) {
        checkCancelled();
        fitting = List.copyOf(fitting);
        selection = List.copyOf(selection);
        validate(fitting, selection, options);
        var state = new SearchState(options);
        var definitions = definitions(fitting, options, state);
        for (var definition : definitions) {
            checkCancelled();
            state.examined++;
            try {
                var problem = ParticleWeakRows.build(fitting, definition, options,
                        options.covarianceAware && options.positionStandardDeviation > 0);
                var regression = WeakErrorsInVariables.fit(problem, options.regression);
                if (regression.estimate().isEmpty()) {
                    if (regression.status() == WeakErrorsInVariables.Status.RESOURCE_LIMIT) state.rowLimit = true;
                    else if (regression.status() == WeakErrorsInVariables.Status.UNIDENTIFIABLE) state.unidentifiable++;
                    else state.failures++;
                    continue;
                }
                double[] coefficients = regression.estimate().orElseThrow().coefficients();
                int dimension = fitting.get(0).positions()[0][0].length;
                ParticleDynamics.Law law = ParticleWeakRows.law(definition, coefficients, dimension);
                Optional<MultipleShooting.Result> refinement = Optional.empty();
                if (options.refinement.isPresent()) {
                    var refined = ParticleShooting.refine(fitting, definition, coefficients, options.refinement.orElseThrow());
                    refinement = Optional.of(refined);
                    state.refinementSteps += refined.integrationSteps();
                    if (refined.status() == MultipleShooting.Status.CONVERGED) {
                        coefficients = refined.estimate().orElseThrow().parameters();
                        law = ParticleWeakRows.law(definition, coefficients, dimension);
                    } else state.refinementFailures++;
                }
                double error = options.selection == Selection.ROLLOUT ? rolloutError(law, selection, state.rollout)
                        : balanceError(selection, definition, coefficients, options);
                int complexity = definition.columns().length;
                for (boolean fixed : definition.fixed()) if (fixed) complexity++;
                state.candidates.add(new Candidate(law, error, complexity, definition.activeSources(), regression, refinement));
                if (!Double.isFinite(error)) state.failures++;
            } catch (ParticleWeakRows.Limit exhausted) {
                state.rowLimit = true;
            } catch (RolloutLimit exhausted) {
                state.rollout.exhausted = true;
                break;
            } catch (ArithmeticException numerical) {
                state.failures++;
            }
        }
        return state.result();
    }

    /** Evaluate prefit hypotheses on complete, independently supplied selection trajectories with no state resets. */
    public static RolloutSelection selectRollouts(List<ParticleDynamics.Law> laws, List<ParticleDynamics.Trajectory> selection,
                                                  RolloutOptions options) {
        laws = List.copyOf(laws);
        selection = List.copyOf(selection);
        if (laws.isEmpty() || laws.size() > 4096 || selection.isEmpty() || selection.size() > 32)
            throw new IllegalArgumentException("bounded hypotheses and selection trajectories required");
        var budget = new RolloutBudget(options);
        double[] errors = new double[laws.size()];
        Arrays.fill(errors, Double.POSITIVE_INFINITY);
        int selected = -1;
        try {
            for (int i = 0; i < laws.size(); i++) {
                errors[i] = rolloutError(laws.get(i), selection, budget);
                if (Double.isFinite(errors[i]) && (selected < 0 || errors[i] < errors[selected])) selected = i;
            }
        } catch (RolloutLimit exhausted) {
            budget.exhausted = true;
            selected = -1;
        }
        return new RolloutSelection(selected < 0 ? OptionalInt.empty() : OptionalInt.of(selected), errors, budget.steps, budget.exhausted);
    }

    private static List<ParticleWeakRows.Definition> definitions(List<ParticleDynamics.Trajectory> fitting, Options options, SearchState state) {
        int n = fitting.get(0).masses().length, d = fitting.get(0).positions()[0][0].length;
        int[] all = IntStream.range(0, n).toArray();
        var supports = sparseSupports(n, options.maximumActiveSources, options.maximumSparseSupports);
        state.supportLimit = options.structure.heterogeneousSources() && supports.exhausted;
        var result = new ArrayList<ParticleWeakRows.Definition>();
        for (double power : options.structure.radialPowers()) for (double softening : options.structure.softenings()) {
            if (!appendDefinitions(fitting, power, softening, supports, all, d, result, state)) return result;
        }
        return result;
    }

    private static boolean appendDefinitions(List<ParticleDynamics.Trajectory> fitting, double power, double softening,
                                              Supports supports, int[] all, int dimension,
                                              List<ParticleWeakRows.Definition> result, SearchState state) {
        var options = state.options;
        for (int flags = 0; flags < 32; flags++) {
            var spec = new ParticleDynamics.Spec(power, softening, flags / 16, (flags & 8) != 0, (flags & 4) != 0,
                    (flags & 2) != 0, (flags & 1) != 0);
            if (spec.individual() && !options.structure.heterogeneousSources()
                    || (spec.linear() || spec.drift()) && !options.structure.affineField()) continue;
            boolean[] fixed = ParticleDynamics.fixedParticles(fitting, spec, -1);
            if (spec.fixed() && (!any(fixed) || all(fixed))) continue;
            var candidates = new ArrayList<int[]>();
            candidates.add(all);
            if (spec.individual()) {
                if (options.maximumSparseSupports > 0 && (spec.linear() || spec.drift())) candidates.add(new int[0]);
                candidates.addAll(supports.values);
            }
            for (int[] source : candidates) {
                if (result.size() == options.structure.maximumCandidates()) { state.candidateLimit = true; return false; }
                int[] columns = ParticleWeakRows.columns(spec, source, all.length, dimension);
                if (columns.length != 0) result.add(new ParticleWeakRows.Definition(spec, columns, source, fixed));
            }
        }
        return true;
    }

    private record Supports(List<int[]> values, boolean exhausted) {}

    private static Supports sparseSupports(int n, int maximumActive, int maximumSupports) {
        var result = new ArrayList<int[]>();
        if (maximumSupports == 0) return new Supports(result, false);
        for (int size = 1; size <= Math.min(n - 1, maximumActive); size++) {
            int[] indices = IntStream.range(0, size).toArray();
            while (true) {
                if (result.size() == maximumSupports) return new Supports(result, true);
                result.add(indices.clone());
                int i = size - 1;
                while (i >= 0 && indices[i] == n - size + i) i--;
                if (i < 0) break;
                indices[i]++;
                for (int j = i + 1; j < size; j++) indices[j] = indices[j - 1] + 1;
            }
        }
        return new Supports(result, false);
    }

    private static double balanceError(List<ParticleDynamics.Trajectory> selection, ParticleWeakRows.Definition definition,
                                       double[] coefficients, Options options) {
        var problem = ParticleWeakRows.selectionRows(selection, definition, options);
        double residualNorm = 0, targetNorm = 0;
        for (var row : problem.rows()) {
            double value = -row.target();
            double[] features = row.features();
            for (int c = 0; c < coefficients.length; c++) value += coefficients[c] * features[c];
            residualNorm = Math.hypot(residualNorm, value);
            targetNorm = Math.hypot(targetNorm, row.target());
        }
        double relative = residualNorm / Math.max(1e-12, targetNorm);
        return relative * relative + fixedStationarityError(selection, definition.fixed(), options.positionStandardDeviation);
    }

    private static double fixedStationarityError(List<ParticleDynamics.Trajectory> selection, boolean[] fixed, double sigma) {
        if (!any(fixed)) return 0;
        double error = 0;
        for (var trajectory : selection) error += fixedStationarityError(trajectory.positions(), fixed, sigma) / selection.size();
        return error;
    }

    private static double fixedStationarityError(double[][][] positions, boolean[] fixed, double sigma) {
        double scale = magnitude(positions), norm = 0;
        // Two independent position observations have difference variance 2*sigma^2. The three-sigma
        // allowance is a soft scoring heuristic, not a simultaneous stationarity confidence test.
        double allowance = 3 * Math.sqrt(2) * (sigma / scale);
        for (int k = 1; k < positions.length; k++) {
            checkCancelled();
            for (int p = 0; p < fixed.length; p++) if (fixed[p]) for (int a = 0; a < positions[k][p].length; a++) {
                double observed = positions[k][p][a] / scale, initial = positions[0][p][a] / scale;
                double rounding = 8 * Math.ulp(Math.max(Math.abs(observed), Math.abs(initial)));
                norm = Math.hypot(norm, Math.max(0, Math.abs(observed - initial) - allowance - rounding));
            }
        }
        // Keep the denominator independent of how many particles the candidate declares fixed.
        long count = (long) (positions.length - 1) * fixed.length * positions[0][0].length;
        double rms = norm / Math.sqrt(count);
        return rms * rms;
    }

    private static double rolloutError(ParticleDynamics.Law law, List<ParticleDynamics.Trajectory> trajectories, RolloutBudget budget) {
        double error = 0;
        try {
            for (var trajectory : trajectories) {
                double[] times = trajectory.times();
                double[][][] positions = trajectory.positions(), velocities = trajectory.velocities();
                double scale = magnitude(positions), velocityScale = magnitude(velocities), norm = 0;
                long count = 0;
                var predicted = new ParticleDynamics.State(positions[0], velocities[0], trajectory.masses());
                for (int k = 1; k < times.length; k++) {
                    checkCancelled();
                    double duration = times[k] - times[k - 1];
                    double steps = Math.max(1, Math.ceil(duration / budget.options.maximumStep));
                    if (steps > 100_000 || steps > budget.options.maximumSteps - budget.steps) throw new RolloutLimit();
                    budget.steps += (long) steps;
                    predicted = law.simulate(predicted, duration, budget.options.maximumStep);
                    double[][] x = predicted.positions(), v = predicted.velocities();
                    for (int p = 0; p < x.length; p++) for (int a = 0; a < x[p].length; a++) {
                        norm = Math.hypot(norm, x[p][a] / scale - positions[k][p][a] / scale);
                        count++;
                        if (budget.options.includeVelocity) {
                            norm = Math.hypot(norm, v[p][a] / velocityScale - velocities[k][p][a] / velocityScale);
                            count++;
                        }
                    }
                }
                error += (norm / Math.sqrt(count)) * (norm / Math.sqrt(count)) / trajectories.size();
            }
        } catch (ArithmeticException | IllegalArgumentException incompatible) {
            return Double.POSITIVE_INFINITY;
        }
        return Double.isFinite(error) ? error : Double.POSITIVE_INFINITY;
    }

    private static void validate(List<ParticleDynamics.Trajectory> fitting, List<ParticleDynamics.Trajectory> selection, Options options) {
        Objects.requireNonNull(options);
        if (fitting.isEmpty() || fitting.size() > 32 || selection.isEmpty() || selection.size() > 32)
            throw new IllegalArgumentException("one to 32 fitting and separate selection trajectories required");
        int n = fitting.get(0).masses().length, d = fitting.get(0).positions()[0][0].length;
        var combined = new ArrayList<>(fitting);
        combined.addAll(selection);
        for (var trajectory : combined) if (trajectory.masses().length != n || trajectory.positions()[0][0].length != d
                || trajectory.times().length <= options.structure.windowIntervals())
            throw new IllegalArgumentException("matching particles, dimensions and complete windows required");
    }

    private static final class SearchState {
        private final Options options;
        private final RolloutBudget rollout;
        private final List<Candidate> candidates = new ArrayList<>();
        private int examined;
        private int unidentifiable;
        private int failures;
        private boolean candidateLimit;
        private boolean supportLimit;
        private boolean rowLimit;
        private long refinementSteps;
        private int refinementFailures;

        SearchState(Options options) { this.options = options; rollout = new RolloutBudget(options.rollout); }

        Result result() {
            double best = candidates.stream().mapToDouble(Candidate::selectionError).filter(Double::isFinite).min().orElse(Double.NaN);
            Optional<Candidate> selected = rollout.exhausted ? Optional.empty() : candidates.stream()
                    .filter(c -> Double.isFinite(c.selectionError) && c.selectionError <= best * (1 + options.structure.relativeTolerance()) + 1e-24)
                    .min(Comparator.comparingInt(Candidate::fittedParameters).thenComparingDouble(Candidate::selectionError));
            boolean exhausted = candidateLimit || supportLimit || rowLimit || rollout.exhausted;
            Status status = exhausted ? Status.RESOURCE_LIMIT : selected.isPresent() ? Status.COMPLETE : Status.NO_IDENTIFIABLE_CANDIDATE;
            return new Result(selected, candidates, status, new Diagnostics(examined, unidentifiable, failures, candidateLimit, supportLimit,
                    rowLimit, rollout.exhausted, rollout.steps, refinementSteps, refinementFailures), options);
        }
    }

    private static final class RolloutBudget {
        private final RolloutOptions options;
        private long steps;
        private boolean exhausted;
        RolloutBudget(RolloutOptions options) { this.options = Objects.requireNonNull(options); }
    }
    private static final class RolloutLimit extends RuntimeException { private static final long serialVersionUID = 1L; }
    private static boolean any(boolean[] values) { for (boolean value : values) if (value) return true; return false; }
    private static boolean all(boolean[] values) { for (boolean value : values) if (!value) return false; return true; }
    private static double magnitude(double[][][] values) {
        double maximum = 1;
        for (var frame : values) for (var particle : frame) for (double value : particle) maximum = Math.max(maximum, Math.abs(value));
        return maximum;
    }
    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("noise-aware particle search interrupted");
    }
}
