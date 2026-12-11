package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CancellationException;

/** Bounded discovery of mass-aware radial particle forces from integral velocity balances. */
public final class ParticleDynamics {
    private ParticleDynamics() {}

    /** Complete observations of the same ordered particles; time need not be uniformly sampled. */
    public record Trajectory(double[] times, double[][][] positions, double[][][] velocities, double[] masses) {
        public Trajectory {
            times = times.clone();
            positions = copy(positions);
            velocities = copy(velocities);
            masses = masses.clone();
            if (times.length < 3 || times.length > 1024 || positions.length != times.length
                    || velocities.length != times.length) throw new IllegalArgumentException("invalid trajectory length");
            for (int k = 0; k < times.length; k++) {
                if (!Double.isFinite(times[k]) || k > 0 && !(times[k] > times[k - 1]))
                    throw new IllegalArgumentException("finite increasing times required");
                validate(positions[k], velocities[k], masses);
                if (positions[k][0].length != positions[0][0].length)
                    throw new IllegalArgumentException("changing spatial dimension");
            }
        }
        @Override public double[] times() { return times.clone(); }
        @Override public double[][][] positions() { return copy(positions); }
        @Override public double[][][] velocities() { return copy(velocities); }
        @Override public double[] masses() { return masses.clone(); }
    }

    /** Initial or predicted particle state with positive inertial masses. */
    public record State(double[][] positions, double[][] velocities, double[] masses) {
        public State {
            positions = copy(positions);
            velocities = copy(velocities);
            masses = masses.clone();
            validate(positions, velocities, masses);
        }
        @Override public double[][] positions() { return copy(positions); }
        @Override public double[][] velocities() { return copy(velocities); }
        @Override public double[] masses() { return masses.clone(); }
    }

    /** Explicit structural and work limits; validation error tolerance selects a simpler competing law. */
    public record Options(double[] radialPowers, double[] softenings, int windowIntervals,
                          int maximumCandidates, double relativeTolerance,
                          boolean heterogeneousSources, boolean affineField, boolean weakPosition) {
        public Options {
            radialPowers = radialPowers.clone();
            softenings = softenings.clone();
            if (radialPowers.length == 0 || radialPowers.length > 16 || softenings.length == 0
                    || softenings.length > 8 || windowIntervals < 1 || windowIntervals > 64
                    || weakPosition && windowIntervals < 2
                    || maximumCandidates < 1 || maximumCandidates > 4096
                    || !Double.isFinite(relativeTolerance) || relativeTolerance < 0 || relativeTolerance > 1
                    || Arrays.stream(radialPowers).anyMatch(p -> !Double.isFinite(p) || Math.abs(p) > 8)
                    || Arrays.stream(softenings).anyMatch(s -> !Double.isFinite(s) || s < 0))
                throw new IllegalArgumentException("invalid particle search options");
        }
        public Options(double[] radialPowers, double[] softenings, int windowIntervals,
                       int maximumCandidates, double relativeTolerance,
                       boolean heterogeneousSources, boolean affineField) {
            this(radialPowers, softenings, windowIntervals, maximumCandidates, relativeTolerance,
                    heterogeneousSources, affineField, false);
        }
        public Options(double[] radialPowers, double[] softenings, int windowIntervals,
                       int maximumCandidates, double relativeTolerance) {
            this(radialPowers, softenings, windowIntervals, maximumCandidates, relativeTolerance, true, true);
        }
        @Override public double[] radialPowers() { return radialPowers.clone(); }
        @Override public double[] softenings() { return softenings.clone(); }
        public static Options defaults() {
            return new Options(new double[] {-2, -1.5, -1, -.5, 0, .5, 1}, new double[] {0, .1}, 2, 512, .05);
        }
    }

    /** a_i = mass_i^-q sum_j c_j K(x_j-x_i) + linear*x_i + drift. Fixed hypotheses are explicit. */
    public record Law(double radialPower, double softening, int massPower, double[] sourceWeights,
                      double linear, double[] drift, boolean[] fixed) {
        public Law {
            sourceWeights = sourceWeights.clone();
            drift = drift.clone();
            fixed = fixed.clone();
            if (!Double.isFinite(radialPower) || !Double.isFinite(softening) || softening < 0
                    || massPower < 0 || massPower > 1 || !Double.isFinite(linear)
                    || sourceWeights.length < 1 || sourceWeights.length > 64 || fixed.length != sourceWeights.length
                    || drift.length < 1 || drift.length > 3 || !finite(sourceWeights) || !finite(drift))
                throw new IllegalArgumentException("invalid particle law");
        }
        @Override public double[] sourceWeights() { return sourceWeights.clone(); }
        @Override public double[] drift() { return drift.clone(); }
        @Override public boolean[] fixed() { return fixed.clone(); }

        public double[][] acceleration(double[][] positions, double[] masses) {
            validate(positions, new double[positions.length][drift.length], masses);
            if (positions.length != sourceWeights.length || positions[0].length != drift.length)
                throw new IllegalArgumentException("law and state dimensions differ");
            return accelerationUnchecked(positions, masses);
        }

        private double[][] accelerationUnchecked(double[][] positions, double[] masses) {
            int n = positions.length, d = drift.length;
            double[][] result = new double[n][d];
            for (int i = 0; i < n; i++) {
                if (fixed[i]) continue;
                for (int a = 0; a < d; a++) result[i][a] = linear * positions[i][a] + drift[a];
                for (int j = 0; j < n; j++) {
                    if (i == j || sourceWeights[j] == 0) continue;
                    double factor = sourceWeights[j] * kernel(positions[i], positions[j], radialPower, softening)
                            / (massPower == 0 ? 1 : masses[i]);
                    for (int a = 0; a < d; a++) result[i][a] += factor * (positions[j][a] - positions[i][a]);
                }
                if (!finite(result[i])) throw new ArithmeticException("nonfinite particle acceleration");
            }
            return result;
        }

        /** Fixed-step velocity Verlet; at most 100000 steps. No accuracy certification is implied. */
        public State simulate(State initial, double duration, double maximumStep) {
            checkCancelled();
            if (!Double.isFinite(duration) || duration < 0 || !Double.isFinite(maximumStep) || maximumStep <= 0)
                throw new IllegalArgumentException("finite nonnegative duration and positive step required");
            double requested = Math.max(1, Math.ceil(duration / maximumStep));
            if (requested > 100_000) throw new IllegalArgumentException("particle integration step limit exceeded");
            double[][] x = initial.positions(), v = initial.velocities();
            double[] masses = initial.masses();
            double[][] acceleration = acceleration(x, masses);
            for (int i = 0; i < fixed.length; i++) if (fixed[i] && Arrays.stream(v[i]).anyMatch(t -> t != 0))
                throw new IllegalArgumentException("a fitted fixed particle has nonzero initial velocity");
            int steps = (int) requested;
            double dt = duration / steps;
            for (int k = 0; k < steps; k++) {
                checkCancelled();
                for (int i = 0; i < x.length; i++) for (int a = 0; a < drift.length; a++) {
                    v[i][a] += .5 * dt * acceleration[i][a];
                    x[i][a] += dt * v[i][a];
                }
                acceleration = accelerationUnchecked(x, masses);
                for (int i = 0; i < x.length; i++) {
                    for (int a = 0; a < drift.length; a++) v[i][a] += .5 * dt * acceleration[i][a];
                    if (!finite(x[i]) || !finite(v[i])) throw new ArithmeticException("nonfinite particle state");
                }
            }
            return new State(x, v, masses);
        }
    }

    /** Whole-trajectory validation error is dimensionless; lower complexity regularizes source weights. */
    public record Fit(Law law, double validationError, int fittedParameters, int examinedCandidates) {}

    /** Choose the first maximal finite acceleration disagreement; this is a heuristic, not certified information gain. */
    public static OptionalInt selectDisagreeing(List<Law> hypotheses, List<State> offers) {
        var laws = List.copyOf(hypotheses);
        var states = List.copyOf(offers);
        if (laws.size() < 2 || laws.size() > 16 || states.isEmpty() || states.size() > 64)
            throw new IllegalArgumentException("two to 16 laws and one to 64 offers required");
        int selected = -1;
        double best = 0;
        for (int k = 0; k < states.size(); k++) {
            checkCancelled();
            var state = states.get(k);
            var predictions = new ArrayList<double[][]>();
            try {
                for (var law : laws) predictions.add(law.acceleration(state.positions, state.masses));
            } catch (ArithmeticException nonfinite) {
                continue;
            }
            double norm = 0;
            for (int i = 0; i < predictions.size(); i++) for (int j = 0; j < i; j++)
                for (int p = 0; p < state.positions.length; p++) for (int a = 0; a < state.positions[p].length; a++)
                    norm = Math.hypot(norm, predictions.get(i)[p][a] - predictions.get(j)[p][a]);
            if (Double.isFinite(norm) && norm > best) { best = norm; selected = k; }
        }
        return selected < 0 ? OptionalInt.empty() : OptionalInt.of(selected);
    }

    record Spec(double power, double softening, int massPower, boolean individual,
                        boolean linear, boolean drift, boolean fixed) {
        int terms(int n, int d) { return (individual ? n : 1) + (linear ? 1 : 0) + (drift ? d : 0); }
    }
    private record Block(double[][] design, double[] target, int[] particles, double scale) {}
    record Fitted(Law law, double[] coefficients, int complexity) {}
    private record Candidate(Fitted fitted, double score) {}

    /** Fits at least two independent trajectories; empty means no identifiable finite candidate. */
    public static Optional<Fit> fit(List<Trajectory> observations, Options options) {
        checkCancelled();
        var trajectories = List.copyOf(observations);
        validateTrajectories(trajectories, options);
        var candidates = new ArrayList<Candidate>();
        var specifications = specifications(options);
        for (var spec : specifications) {
            checkCancelled();
            var candidate = assessCandidate(trajectories, spec, options);
            if (candidate != null) candidates.add(candidate);
        }
        if (candidates.isEmpty()) return Optional.empty();
        double best = candidates.stream().mapToDouble(Candidate::score).min().orElseThrow();
        var selected = candidates.stream().filter(c -> c.score <= best * (1 + options.relativeTolerance) + 1e-24)
                .min(java.util.Comparator.comparingInt((Candidate c) -> c.fitted.complexity)
                        .thenComparingDouble(Candidate::score)).orElseThrow();
        return Optional.of(new Fit(selected.fitted.law, selected.score, selected.fitted.complexity,
                specifications.size()));
    }

    /** Explicit covariance-aware search; selection trajectories never enter parameter fitting or source proposals. */
    public static NoiseAwareParticleDynamics.Result fit(List<Trajectory> fitting, List<Trajectory> selection,
                                                        NoiseAwareParticleDynamics.Options options) {
        return NoiseAwareParticleDynamics.fit(fitting, selection, options);
    }

    private static void validateTrajectories(List<Trajectory> trajectories, Options options) {
        if (trajectories.size() < 2 || trajectories.size() > 32)
            throw new IllegalArgumentException("two to 32 independent trajectories required");
        int n = trajectories.get(0).masses.length, d = trajectories.get(0).positions[0][0].length;
        long rows = 0;
        for (var t : trajectories) {
            if (t.masses.length != n || t.positions[0][0].length != d || t.times.length <= options.windowIntervals)
                throw new IllegalArgumentException("matching particles, dimension and nonempty integration windows required");
            rows += (long) ((t.times.length - 1) / options.windowIntervals) * n * d;
        }
        if (rows > 100_000) throw new IllegalArgumentException("particle balance row limit exceeded");
    }

    private static List<Spec> specifications(Options options) {
        var result = new ArrayList<Spec>();
        for (double p : options.radialPowers) for (double s : options.softenings) {
            // High to low bits retain the original q, individual, linear, drift, fixed loop order.
            for (int flags = 0; flags < 32; flags++) {
                checkCancelled();
                var spec = new Spec(p, s, flags / 16, (flags & 8) != 0, (flags & 4) != 0,
                        (flags & 2) != 0, (flags & 1) != 0);
                if (spec.individual && !options.heterogeneousSources
                        || (spec.linear || spec.drift) && !options.affineField) continue;
                if (result.size() == options.maximumCandidates) return result;
                result.add(spec);
            }
        }
        return result;
    }

    private static Candidate assessCandidate(List<Trajectory> trajectories, Spec spec, Options options) {
        var blocks = new ArrayList<Block>();
        for (var trajectory : trajectories) {
            var block = options.weakPosition ? positionBlock(trajectory, spec, options.windowIntervals)
                    : block(trajectory, spec, options.windowIntervals);
            if (block == null) return null;
            blocks.add(block);
        }
        double score = validationScore(trajectories, blocks, spec);
        if (!Double.isFinite(score)) return null;
        var fitted = fitRows(trajectories, blocks, spec, -1);
        return fitted == null ? null : new Candidate(fitted, score);
    }

    private static double validationScore(List<Trajectory> trajectories, List<Block> blocks, Spec spec) {
        double score = 0;
        for (int heldOut = 0; heldOut < trajectories.size(); heldOut++) {
            checkCancelled();
            var law = fitRows(trajectories, blocks, spec, heldOut);
            if (law == null) return Double.NaN;
            score += error(blocks.get(heldOut), law) / trajectories.size();
        }
        return score;
    }

    private static Block block(Trajectory t, Spec spec, int window) {
        int n = t.masses.length, d = t.positions[0][0].length, terms = spec.terms(n, d);
        int count = ((t.times.length - 1) / window) * n * d;
        double[][] design = new double[count][terms];
        double[] target = new double[count];
        int[] particles = new int[count];
        int row = 0;
        double scale = 0;
        for (int start = 0; start + window < t.times.length; start += window) {
            checkCancelled();
            for (int i = 0; i < n; i++) for (int a = 0; a < d; a++) {
                target[row] = t.velocities[start + window][i][a] - t.velocities[start][i][a];
                if (!Double.isFinite(target[row])) return null;
                scale = Math.max(scale, Math.abs(target[row]));
                particles[row] = i;
                for (int k = start; k < start + window; k++) {
                    double dt = (t.times[k + 1] - t.times[k]) * .5;
                    double[] left = features(t.positions[k], t.masses, i, a, spec);
                    double[] right = features(t.positions[k + 1], t.masses, i, a, spec);
                    for (int c = 0; c < terms; c++) design[row][c] += dt * (left[c] + right[c]);
                }
                if (!finite(design[row])) return null;
                row++;
            }
        }
        return new Block(design, target, particles, Math.max(scale, 1e-100));
    }

    private static Block positionBlock(Trajectory t, Spec spec, int window) {
        int n = t.masses.length, d = t.positions[0][0].length;
        int count = ((t.times.length - 1) / window) * n * d;
        double[][] design = new double[count][];
        double[] target = new double[count];
        int[] particles = new int[count];
        int row = 0;
        double scale = 0;
        for (int start = 0; start + window < t.times.length; start += window) {
            checkCancelled();
            double[] times = Arrays.copyOfRange(t.times, start, start + window + 1);
            for (int i = 0; i < n; i++) for (int a = 0; a < d; a++) {
                double[] observed = new double[window + 1];
                double[][] features = new double[window + 1][];
                for (int k = 0; k <= window; k++) {
                    observed[k] = t.positions[start + k][i][a];
                    features[k] = features(t.positions[start + k], t.masses, i, a, spec);
                    if (!finite(features[k])) return null;
                }
                final WeakPositionBalance.Row balance;
                try {
                    balance = WeakPositionBalance.fitRow(times, observed, features);
                } catch (ArithmeticException unrepresentable) {
                    return null;
                }
                design[row] = balance.averagedFeatures();
                target[row] = balance.accelerationMoment();
                particles[row] = i;
                scale = Math.max(scale, Math.abs(target[row]));
                row++;
            }
        }
        return new Block(design, target, particles, Math.max(scale, 1e-100));
    }

    static double[] features(double[][] x, double[] masses, int i, int axis, Spec spec) {
        int n = x.length, d = x[0].length;
        double[] result = new double[spec.terms(n, d)];
        for (int j = 0; j < n; j++) {
            if (i == j) continue;
            double value = kernel(x[i], x[j], spec.power, spec.softening) * (x[j][axis] - x[i][axis])
                    / (spec.massPower == 0 ? 1 : masses[i]);
            result[spec.individual ? j : 0] += value;
        }
        int c = spec.individual ? n : 1;
        if (spec.linear) result[c++] = x[i][axis];
        if (spec.drift) result[c + axis] = 1;
        return result;
    }

    /** Analytic force-feature sensitivities to every position coordinate; columns match features(). */
    static double[][] featureJacobian(double[][] x, double[] masses, int i, int axis, Spec spec) {
        int n = x.length, d = x[0].length;
        double[][] derivative = new double[n * d][spec.terms(n, d)];
        for (int j = 0; j < n; j++) if (i != j) {
            double squared = spec.softening * spec.softening;
            for (int b = 0; b < d; b++) squared += (x[j][b] - x[i][b]) * (x[j][b] - x[i][b]);
            double radial = kernel(x[i], x[j], spec.power, spec.softening);
            int column = spec.individual ? j : 0;
            for (int b = 0; b < d; b++) {
                double value = b == axis ? radial : 0;
                if (spec.power != 1 && squared != 0)
                    value += (spec.power - 1) * (x[j][axis] - x[i][axis]) * (x[j][b] - x[i][b])
                            * Math.pow(squared, .5 * (spec.power - 3));
                value /= spec.massPower == 0 ? 1 : masses[i];
                derivative[j * d + b][column] += value;
                derivative[i * d + b][column] -= value;
            }
        }
        if (spec.linear) derivative[i * d + axis][spec.individual ? n : 1] = 1;
        return derivative;
    }

    private static Fitted fitRows(List<Trajectory> trajectories, List<Block> blocks, Spec spec, int excluded) {
        checkCancelled();
        int n = trajectories.get(0).masses.length, d = trajectories.get(0).positions[0][0].length;
        boolean[] fixed = fixedParticles(trajectories, spec, excluded);
        int terms = spec.terms(n, d), count = fittingRowCount(blocks, fixed, excluded);
        if (count < terms) return null;
        double[][] columns = new double[terms][count];
        double[] target = new double[count];
        int row = 0;
        for (int k = 0; k < blocks.size(); k++) if (k != excluded)
            row = appendRows(blocks.get(k), fixed, columns, target, row);
        double[] coefficients = CenteredLeastSquares.solveUncenteredFullRank(columns, target);
        if (coefficients == null || !finite(coefficients)) return null;
        return fittedLaw(spec, fixed, coefficients, d);
    }

    static boolean[] fixedParticles(List<Trajectory> trajectories, Spec spec, int excluded) {
        int n = trajectories.get(0).masses.length;
        boolean[] fixed = new boolean[n];
        if (!spec.fixed) return fixed;
        Arrays.fill(fixed, true);
        for (int k = 0; k < trajectories.size(); k++) if (k != excluded) {
            var trajectory = trajectories.get(k);
            for (int i = 0; i < n; i++) fixed[i] &= stationary(trajectory, i);
        }
        return fixed;
    }

    private static boolean stationary(Trajectory t, int particle) {
        boolean stationary = true;
        for (int a = 0; a < t.positions[0][particle].length; a++) for (int j = 0; j < t.times.length; j++) {
            double tolerance = 1e-12 * Math.max(1, Math.abs(t.positions[0][particle][a]));
            stationary &= Math.abs(t.positions[j][particle][a] - t.positions[0][particle][a]) <= tolerance
                    && Math.abs(t.velocities[j][particle][a]) <= tolerance;
        }
        return stationary;
    }

    private static int fittingRowCount(List<Block> blocks, boolean[] fixed, int excluded) {
        int count = 0;
        for (int k = 0; k < blocks.size(); k++) if (k != excluded)
            for (int particle : blocks.get(k).particles) if (!fixed[particle]) count++;
        return count;
    }

    private static int appendRows(Block block, boolean[] fixed, double[][] columns, double[] target, int row) {
        double weight = 1 / Math.sqrt(block.target.length);
        for (int j = 0; j < block.target.length; j++) if (!fixed[block.particles[j]]) {
            for (int c = 0; c < columns.length; c++) columns[c][row] = weight * block.design[j][c];
            target[row++] = weight * block.target[j];
        }
        return row;
    }

    static Fitted fittedLaw(Spec spec, boolean[] fixed, double[] coefficients, int d) {
        int n = fixed.length;
        double[] sources = new double[n], drift = new double[d];
        for (int i = 0; i < n; i++) sources[i] = coefficients[spec.individual ? i : 0];
        int c = spec.individual ? n : 1;
        double linear = spec.linear ? coefficients[c++] : 0;
        if (spec.drift) System.arraycopy(coefficients, c, drift, 0, d);
        int complexity = spec.terms(n, d);
        for (boolean value : fixed) if (value) complexity++;
        return new Fitted(new Law(spec.power, spec.softening, spec.massPower, sources, linear, drift, fixed),
                coefficients, complexity);
    }

    private static double error(Block block, Fitted fitted) {
        double sum = 0;
        for (int row = 0; row < block.target.length; row++) {
            double prediction = 0;
            if (!fitted.law.fixed[block.particles[row]]) for (int c = 0; c < fitted.coefficients.length; c++)
                prediction += fitted.coefficients[c] * block.design[row][c];
            double residual = prediction / block.scale - block.target[row] / block.scale;
            sum += residual * residual;
        }
        return sum / block.target.length;
    }

    private static double kernel(double[] a, double[] b, double power, double softening) {
        double squared = softening * softening;
        for (int i = 0; i < a.length; i++) squared += (b[i] - a[i]) * (b[i] - a[i]);
        return Math.pow(squared, .5 * (power - 1));
    }

    private static void validate(double[][] x, double[][] v, double[] masses) {
        int n = masses.length;
        if (n < 1 || n > 64 || x.length != n || v.length != n || x[0].length < 1 || x[0].length > 3)
            throw new IllegalArgumentException("one to 64 particles in one to 3 dimensions required");
        for (int i = 0; i < n; i++) if (x[i].length != x[0].length || v[i].length != x[0].length
                || !finite(x[i]) || !finite(v[i]) || !(masses[i] > 0) || !Double.isFinite(masses[i]))
            throw new IllegalArgumentException("finite matching vectors and positive masses required");
    }

    private static boolean finite(double[] values) { return Arrays.stream(values).allMatch(Double::isFinite); }
    private static void checkCancelled() {
        if (Thread.currentThread().isInterrupted()) throw new CancellationException("particle dynamics interrupted");
    }
    private static double[][] copy(double[][] values) { return Arrays.stream(values).map(double[]::clone).toArray(double[][]::new); }
    private static double[][][] copy(double[][][] values) { return Arrays.stream(values).map(ParticleDynamics::copy).toArray(double[][][]::new); }
}
