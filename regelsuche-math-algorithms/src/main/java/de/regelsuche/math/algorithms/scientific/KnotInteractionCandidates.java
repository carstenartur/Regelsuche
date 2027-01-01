package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Fitting-only proposals for sparse products of one-dimensional knot features.
 * Each interaction joins two distinct input axes. This is a bounded separable
 * dictionary, not a full tensor-network fit or a general piecewise evaluator.
 * The ordinary portable fitter and independent validation still own acceptance.
 */
public final class KnotInteractionCandidates implements EquationCandidateProvider {
    /** Work reserves dimension-dependent screening/QR effort, not hardware FLOPs. */
    public record Limits(int knotsPerColumn, int maxTerms, int maxShortlist, int maxProposals,
                         long maxPreprocessingWork) {
        public Limits {
            if (knotsPerColumn < 1 || knotsPerColumn > 24 || maxTerms < 1 || maxTerms > 4
                    || maxShortlist < 1 || maxShortlist > 32 || maxProposals < 1 || maxProposals > 16
                    || maxPreprocessingWork < 0 || maxPreprocessingWork > 1_000_000_000L) {
                throw new IllegalArgumentException("invalid knot-interaction limits");
            }
        }
        public static Limits standard() { return new Limits(6, 4, 8, 8, 2_000_000); }
    }

    public enum Termination { COMPLETED, DISABLED, INSUFFICIENT_DATA, WORK_LIMIT, CANCELLED }

    /** Immutable diagnostics for this invocation; providers carry no mutable run state. */
    public record Result(List<ScientificFormula> proposals, long preprocessingWork, int screenedProducts,
                         int qrFits, Termination termination) {
        public Result { proposals = List.copyOf(proposals); Objects.requireNonNull(termination, "termination"); }
    }

    private final Limits limits;

    public KnotInteractionCandidates() { this(Limits.standard()); }
    public KnotInteractionCandidates(Limits limits) { this.limits = Objects.requireNonNull(limits, "limits"); }
    @Override public String id() { return "knot_interactions"; }
    @Override public List<ScientificFormula> propose(EquationCandidateContext context) { return analyze(context).proposals(); }

    public Result analyze(EquationCandidateContext context) {
        Objects.requireNonNull(context, "context");
        if (context.budget().maxCandidates() == 0 || context.budget().maxEvaluations() == 0) {
            return new Result(List.of(), 0, 0, 0, Termination.DISABLED);
        }
        if (context.featureCount() < 2 || context.observationCount() < Math.max(20, 2 * context.featureCount() + 6)) {
            return new Result(List.of(), 0, 0, 0, Termination.INSUFFICIENT_DATA);
        }
        return new Run(context, limits).search();
    }

    private enum Shape { LINEAR, ABSOLUTE, POSITIVE, NEGATIVE }
    private record Atom(int axis, ScientificFormula formula, double[] values) {}
    private record Product(Atom first, Atom second) {
        ScientificFormula formula() { return first.formula().multiply(second.formula()); }
        double value(int row) { return first.values()[row] * second.values()[row]; }
    }
    private record Screened(Product product, double score) {}
    private record Choice(Product product, double[] values, ResidualSpectrumSearch.Fit fit,
                          ScientificFormula formula) {}

    private static final class Run {
        private final EquationCandidateContext context;
        private final Limits limits;
        private final double[][] x;
        private final double[] response;
        private final double unit;
        private final List<Atom> atoms = new ArrayList<>();
        private final List<ScientificFormula> terms = new ArrayList<>();
        private final List<double[]> columns = new ArrayList<>();
        private final List<Product> selected = new ArrayList<>();
        private final List<ScientificFormula> proposals = new ArrayList<>();
        private long work;
        private int screened;
        private int fits;
        private Termination termination = Termination.COMPLETED;

        Run(EquationCandidateContext context, Limits limits) {
            this.context = context;
            this.limits = limits;
            x = context.measurements();
            response = context.targets();
            double maximum = Arrays.stream(response).map(Math::abs).max().orElse(1);
            unit = maximum == 0 ? 1 : maximum;
            for (int i = 0; i < response.length; i++) response[i] /= unit;
        }

        Result search() {
            if (!reserve((long) x.length * context.featureCount() * (16 + 24L * limits.knotsPerColumn()))) return result();
            dictionary();
            if (!hasEligibleProduct()) return result();
            var current = fit(columns);
            if (current == null || !Double.isFinite(current.sse())) return result();
            for (int step = 0; step < limits.maxTerms() && !stopped(); step++) {
                var shortlist = shortlist(current.residual());
                if (stopped()) break; // an incomplete scan must not privilege early input axes
                var choice = choose(shortlist, current.sse());
                if (choice == null) break;
                selected.add(choice.product());
                terms.add(choice.product().formula());
                columns.add(choice.values());
                current = choice.fit();
                proposals.add(choice.formula());
                if (proposals.size() >= Math.min(limits.maxProposals(), context.budget().maxCandidates())) break;
            }
            return result();
        }

        private void dictionary() {
            for (int axis = 0; axis < context.featureCount(); axis++) {
                var sorted = new double[x.length];
                for (int i = 0; i < sorted.length; i++) sorted[i] = x[i][axis];
                Arrays.sort(sorted);
                double low = sorted[0], high = sorted[sorted.length - 1];
                double halfSpan = .5 * high - .5 * low;
                if (!(halfSpan > 0) || !Double.isFinite(halfSpan)) continue;
                int exponent = Math.getExponent(halfSpan);
                double divisor = Math.scalb(1.0, exponent);
                var linear = atom(axis, exponent, (.5 * low + .5 * high) / divisor, Shape.LINEAR);
                atoms.add(linear);
                terms.add(linear.formula());
                columns.add(linear.values());
                double previous = Double.NaN;
                for (int k = 1; k <= limits.knotsPerColumn(); k++) {
                    double knot = sorted[k * (sorted.length - 1) / (limits.knotsPerColumn() + 1)];
                    if (knot == previous || knot <= low || knot >= high) continue;
                    for (var shape : List.of(Shape.ABSOLUTE, Shape.POSITIVE, Shape.NEGATIVE)) {
                        atoms.add(atom(axis, exponent, knot / divisor, shape));
                    }
                    previous = knot;
                }
            }
        }

        private Atom atom(int axis, int exponent, double origin, Shape shape) {
            var coordinate = ScientificFormula.input(axis);
            if (exponent != 0) coordinate = coordinate.divide(ScientificFormula.literal(2).pow(ScientificFormula.literal(exponent)));
            var centered = coordinate.subtract(ScientificFormula.literal(origin));
            var formula = switch (shape) {
                case LINEAR -> centered;
                case ABSOLUTE -> centered.abs();
                case POSITIVE -> centered.add(centered.abs());
                case NEGATIVE -> centered.abs().subtract(centered);
            };
            var values = new double[x.length];
            for (int i = 0; i < values.length; i++) values[i] = formula.applyAsDouble(x[i]);
            return new Atom(axis, formula, values);
        }

        private List<Screened> shortlist(double[] residual) {
            var best = new ArrayList<Screened>();
            for (int i = 0; i < atoms.size() && !stopped(); i++) {
                for (int j = i + 1; j < atoms.size() && !stopped(); j++) {
                    var product = new Product(atoms.get(i), atoms.get(j));
                    if (product.first().axis() == product.second().axis() || selected.contains(product)) continue;
                    if (!reserve(6L * x.length)) break;
                    screened++;
                    double sum = 0, square = 0, dot = 0;
                    for (int row = 0; row < x.length; row++) {
                        double value = product.value(row);
                        sum += value; square += value * value; dot += value * residual[row];
                    }
                    double variance = square - sum * (sum / x.length);
                    double score = variance > 0 ? dot * dot / variance : 0;
                    if (!(score > 0) || !Double.isFinite(score)) continue;
                    if (best.size() == limits.maxShortlist() && score <= best.getLast().score()) continue;
                    if (!eligible(product)) continue;
                    best.add(new Screened(product, score));
                    best.sort(Comparator.comparingDouble(Screened::score).reversed());
                    if (best.size() > limits.maxShortlist()) best.removeLast();
                }
            }
            return best;
        }

        private boolean hasEligibleProduct() {
            for (int i = 0; i < atoms.size(); i++) for (int j = i + 1; j < atoms.size(); j++) {
                if (stopped()) return false;
                var product = new Product(atoms.get(i), atoms.get(j));
                if (product.first().axis() != product.second().axis() && eligible(product)) return true;
            }
            return false;
        }

        private ScientificFormula structure(Product product) {
            var result = ScientificFormula.literal(0);
            for (var term : terms) result = result.add(term);
            return result.add(product.formula());
        }

        private boolean eligible(ScientificFormula formula) {
            if (!reserve(structuralWork(formula.boundedOperationCount()))) return false;
            return ScientificFormulaFit.assessStructure(formula, context.featureCount(), x.length, context.budget()).eligible();
        }

        /** Reserve before assembling a trial AST, including entirely ineligible pair scans. */
        private boolean eligible(Product product) {
            long operations = product.first().formula().boundedOperationCount() + product.second().formula().boundedOperationCount() + 2L;
            for (var term : terms) operations += term.boundedOperationCount() + 1L;
            if (!reserve(structuralWork(operations))) return false;
            return ScientificFormulaFit.assessStructure(structure(product), context.featureCount(), x.length, context.budget()).eligible();
        }

        /** A binary/unary tree has at most twice its operation count plus one nodes. */
        private long structuralWork(long operations) {
            return 8L * (2 * operations + 1) * (terms.size() + 2);
        }

        private Choice choose(List<Screened> shortlist, double previousError) {
            Choice best = null;
            double error = previousError;
            for (var candidate : shortlist) {
                if (stopped()) break;
                var values = new double[x.length];
                for (int row = 0; row < x.length; row++) values[row] = candidate.product().value(row);
                var trial = new ArrayList<>(columns);
                trial.add(values);
                var fitted = fit(trial);
                if (fitted == null || !(fitted.sse() < error * (1 - 1e-10))) continue;
                var formula = materialize(candidate.product(), fitted);
                if (formula != null && eligible(formula)) {
                    best = new Choice(candidate.product(), values, fitted, formula);
                    error = fitted.sse();
                }
            }
            return best;
        }

        private ResidualSpectrumSearch.Fit fit(List<double[]> trial) {
            int width = trial.size() + 1;
            if (!reserve((long) x.length * (8L * width * width + 16L * width + 8))) return null;
            fits++;
            return ResidualSpectrumSearch.profile(trial.toArray(double[][]::new), response, new double[0]);
        }

        private ScientificFormula materialize(Product product, ResidualSpectrumSearch.Fit fitted) {
            double intercept = fitted.intercept() * unit;
            if (!Double.isFinite(intercept)) return null;
            var allTerms = new ArrayList<>(terms);
            allTerms.add(product.formula());
            var formula = ScientificFormula.literal(intercept);
            for (int i = 0; i < allTerms.size(); i++) {
                double coefficient = fitted.slopes()[i] * unit;
                if (!Double.isFinite(coefficient)) return null;
                if (coefficient != 0) formula = formula.add(ScientificFormula.literal(coefficient).multiply(allTerms.get(i)));
            }
            if (!reserve((long) x.length * (formula.boundedOperationCount() + 1))) return null;
            for (var row : x) if (!Double.isFinite(formula.applyAsDouble(row))) return null;
            return formula;
        }

        private boolean reserve(long amount) {
            if (stopped()) return false;
            if (amount > limits.maxPreprocessingWork() - work) { termination = Termination.WORK_LIMIT; return false; }
            work += amount;
            return true;
        }
        private boolean stopped() {
            if (Thread.currentThread().isInterrupted()) termination = Termination.CANCELLED;
            return termination != Termination.COMPLETED;
        }
        private Result result() {
            stopped();
            return new Result(proposals, work, screened, fits, termination);
        }
    }
}
