package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Shared fitting of arbitrary bounded portable formulas. Top-level sums become an affine
 * linear basis. Scalar factors on those terms are profiled by pivoted QR; the remaining
 * literal occurrences are jointly refined by damped Gauss--Newton. Literal integer power
 * exponents are structural choices and remain fixed. Each literal occurrence is independent;
 * repeated equal numeric values are not an assertion that parameters are tied.
 */
public final class ScientificFormulaFit {
    public enum Status { FITTED, ITERATION_LIMIT, CANDIDATE_LIMIT, EVALUATION_LIMIT, TIME_LIMIT, CANCELLED, NONFINITE_DOMAIN,
        INVALID_FORMULA, PARAMETER_LIMIT, NUMERICAL_FAILURE }

    /** A bounded numerical iterate is not an identity proof or a validation result. */
    public record Result(Optional<EquationModel> model, Status status, int parameterCount,
                         int iterations, long evaluations, double fittingNmse) {
        public Result {
            Objects.requireNonNull(model, "model");
            Objects.requireNonNull(status, "status");
            if (parameterCount < 0 || iterations < 0 || evaluations < 0 || Double.isNaN(fittingNmse) || fittingNmse < 0) {
                throw new IllegalArgumentException("invalid fit diagnostics");
            }
        }
    }

    /** Result of structural eligibility alone; no observations are evaluated or fitted. */
    public enum StructuralStatus { ELIGIBLE, INVALID_FORMULA, PARAMETER_LIMIT }

    public record StructuralAssessment(StructuralStatus status, int parameterCount) {
        public StructuralAssessment {
            Objects.requireNonNull(status, "status");
            if (parameterCount < 0) throw new IllegalArgumentException("negative parameter count");
        }
        public boolean eligible() { return status == StructuralStatus.ELIGIBLE; }
    }

    /**
     * Uses exactly the common fitter's term collection and literal-compilation semantics.
     * Includes profiled outer coefficients and the intercept; also requires fewer
     * parameters than observations. Integer power exponents remain structural and
     * stripped outer scalar factors are not counted as independent inner parameters.
     * Does not evaluate domains, spend an observation-evaluation budget or assert fit quality.
     */
    public static StructuralAssessment assessStructure(ScientificFormula proposal, int featureCount,
                                                       int observationCount, EquationCandidateBudget budget) {
        Objects.requireNonNull(budget, "budget");
        if (featureCount < 1 || featureCount > ScientificFormula.MAX_INPUTS || observationCount < 2
                || observationCount > ScientificEquationSearch.MAX_SAMPLED_ROWS) {
            throw new IllegalArgumentException("expected one to sixteen features and 2 to 1024 observations");
        }
        return prepare(proposal, featureCount, observationCount, budget).assessment();
    }

    private record Prepared(List<Node> terms, double[] initial, StructuralAssessment assessment) {}

    private static Prepared prepare(ScientificFormula proposal, int features, int observations, EquationCandidateBudget budget) {
        if (!FormulaTreeOps.withinBounds(proposal, features, budget)) {
            return new Prepared(List.of(), new double[0], new StructuralAssessment(StructuralStatus.INVALID_FORMULA, 0));
        }
        var terms = new ArrayList<Expr>();
        collectTerms(proposal.tree(), terms);
        var initial = new ArrayList<Double>();
        var compiled = new ArrayList<Node>();
        for (var term : terms) compiled.add(compile(term, initial, false));
        int parameters = initial.size() + compiled.size() + 1;
        var status = parameters > budget.maxParameters() || parameters >= observations
                ? StructuralStatus.PARAMETER_LIMIT : StructuralStatus.ELIGIBLE;
        return new Prepared(List.copyOf(compiled), initial.stream().mapToDouble(Double::doubleValue).toArray(),
                new StructuralAssessment(status, parameters));
    }

    private ScientificFormulaFit() {}

    public static Result fit(ScientificFormula proposal, double[][] measurements, double[] targets,
                             EquationCandidateBudget budget) {
        return fit("formula_candidate", proposal, measurements, targets, budget);
    }

    public static Result fit(String family, ScientificFormula proposal, double[][] measurements, double[] targets,
                             EquationCandidateBudget budget) {
        Objects.requireNonNull(budget, "budget");
        EquationCandidateContext.checkObservations(measurements, targets);
        var work = new FormulaSearchWork(budget);
        if (!work.candidate()) return failure(stopStatus(work, Status.CANDIDATE_LIMIT), 0, 0, 0);
        return fit(family, proposal, measurements, targets, budget, work);
    }

    static Result fit(String family, ScientificFormula proposal, double[][] x, double[] y,
                      EquationCandidateBudget budget, FormulaSearchWork work) {
        Objects.requireNonNull(family, "family");
        if (family.isBlank()) throw new IllegalArgumentException("family must not be blank");
        long start = work.evaluations();
        var prepared = prepare(proposal, x[0].length, x.length, budget);
        int parameters = prepared.assessment().parameterCount();
        if (!prepared.assessment().eligible()) {
            Status reason = prepared.assessment().status() == StructuralStatus.INVALID_FORMULA
                    ? Status.INVALID_FORMULA : Status.PARAMETER_LIMIT;
            return failure(reason, parameters, 0, work.evaluations() - start);
        }
        var fitter = new Fitter(prepared.terms(), x, y, work);
        double[] values = prepared.initial();
        Trial current = fitter.profile(values);
        if (current == null) return failure(stopStatus(work, fitter.lastFailure), parameters, 0, work.evaluations() - start);
        var refined = refine(fitter, current, budget.maxIterations(), work);
        if (refined.status == Status.NUMERICAL_FAILURE) {
            return failure(refined.status, parameters, refined.iterations, work.evaluations() - start);
        }
        return replay(family, fitter, refined, parameters, budget, start);
    }

    private record Refinement(Trial trial, int iterations, Status status) {}

    private static Refinement refine(Fitter fitter, Trial current, int maxIterations, FormulaSearchWork work) {
        int iterations = 0;
        boolean stoppedImproving = current.parameters.length == 0;
        for (; iterations < maxIterations && current.parameters.length > 0 && !work.exhausted() && !work.cancelled(); iterations++) {
            if (current.fit.sse() <= 1e-28 * fitter.x.length) { stoppedImproving = true; break; }
            double[] delta = fitter.step(current);
            if (delta == null) { stoppedImproving = true; break; }
            double damping = initialDamping(delta, current.parameters);
            if (!Double.isFinite(damping)) return new Refinement(current, iterations, Status.NUMERICAL_FAILURE);
            if (damping == 0) { stoppedImproving = true; break; }
            Trial better = fitter.descend(current, delta, damping);
            if (better == null) { stoppedImproving = true; break; }
            current = better;
        }
        return new Refinement(current, iterations, stopStatus(work, stoppedImproving ? Status.FITTED : Status.ITERATION_LIMIT));
    }

    private static double initialDamping(double[] delta, double[] parameters) {
        double largest = 0;
        for (int j = 0; j < parameters.length; j++) {
            if (!Double.isFinite(delta[j])) return Double.NaN;
            largest = Math.max(largest, Math.abs(delta[j]) / Math.max(1, Math.abs(parameters[j])));
        }
        return largest == 0 ? 0 : Math.min(1, 2 / largest);
    }

    /** Replay the actual emitted tree, including fitted coefficients in the original target units. */
    private static Result replay(String family, Fitter fitter, Refinement refined, int parameters,
                                 EquationCandidateBudget budget, long start) {
        var formula = fitter.materialize(refined.trial);
        var work = fitter.work;
        if (formula == null || !FormulaTreeOps.withinBounds(formula, fitter.x[0].length, budget)) {
            return failure(Status.INVALID_FORMULA, parameters, refined.iterations, work.evaluations() - start);
        }
        double error = 0;
        int nodes = FormulaTreeOps.nodes(formula.tree());
        for (int i = 0; i < fitter.x.length; i++) {
            if (!work.evaluate(nodes)) return failure(stopStatus(work, Status.EVALUATION_LIMIT), parameters, refined.iterations, work.evaluations() - start);
            double prediction = formula.applyAsDouble(fitter.x[i]);
            if (!Double.isFinite(prediction)) return failure(Status.NUMERICAL_FAILURE, parameters, refined.iterations, work.evaluations() - start);
            double residual = fitter.response[i] - prediction / fitter.scale;
            error += residual * residual;
        }
        double nmse = fitter.variance == 0 ? error == 0 ? 0 : Double.POSITIVE_INFINITY : error / fitter.variance;
        var model = new EquationModel(family, formula.expression(), Math.max(1, formula.boundedOperationCount() + parameters), parameters, formula);
        return new Result(Optional.of(model), refined.status, parameters, refined.iterations, work.evaluations() - start, nmse);
    }

    private static Result failure(Status status, int parameters, int iterations, long evaluations) {
        return new Result(Optional.empty(), status, parameters, iterations, evaluations, Double.POSITIVE_INFINITY);
    }

    private static Status stopStatus(FormulaSearchWork work, Status otherwise) {
        if (work.deadline().stopRequested()) {
            return work.deadline().termination() == EquationSearchDiagnostics.Termination.CANCELLED
                    ? Status.CANCELLED : Status.TIME_LIMIT;
        }
        if (work.cancelled()) return Status.CANCELLED;
        return work.exhausted() ? Status.EVALUATION_LIMIT : otherwise;
    }

    /** The signs and scalar factors of outer terms belong to their free linear coefficient. */
    private static void collectTerms(Expr tree, List<Expr> terms) {
        if (tree instanceof FunctionExpr function && !ScientificFormula.isLiteral(function)) {
            var op = ScientificFormula.operation(function);
            if (op == ScientificFormula.Op.ADD || op == ScientificFormula.Op.SUBTRACT) {
                for (var child : function.arguments()) collectTerms(child, terms);
                return;
            }
        }
        var term = stripScalarFactors(tree);
        if (!FormulaTreeOps.literal(term) && (hasFreeLiteral(term) || !terms.contains(term))) terms.add(term);
    }

    /** Equal shapes with free constants still carry distinct parameter occurrences. */
    private static boolean hasFreeLiteral(Expr tree) {
        if (!(tree instanceof FunctionExpr function)) return false;
        if (ScientificFormula.isLiteral(function)) return true;
        var op = ScientificFormula.operation(function);
        for (int i = 0; i < function.arguments().size(); i++) {
            var child = function.arguments().get(i);
            if (i == 1 && discreteExponent(op, child)) continue;
            if (hasFreeLiteral(child)) return true;
        }
        return false;
    }

    private static boolean discreteExponent(ScientificFormula.Op op, Expr tree) {
        if (op != ScientificFormula.Op.POWER || !FormulaTreeOps.literal(tree)) return false;
        double exponent = ScientificFormula.literalValue((FunctionExpr) tree);
        return Math.rint(exponent) == exponent;
    }

    private static Expr stripScalarFactors(Expr tree) {
        if (tree instanceof FunctionExpr function && !ScientificFormula.isLiteral(function)
                && ScientificFormula.operation(function) == ScientificFormula.Op.MULTIPLY) {
            var left = stripScalarFactors(function.argument());
            var right = stripScalarFactors(function.arguments().get(1));
            if (FormulaTreeOps.literal(left)) return right;
            if (FormulaTreeOps.literal(right)) return left;
            return new FunctionExpr(function.name(), List.of(left, right));
        }
        return tree;
    }

    private record Node(ScientificFormula.Op op, int input, double literal, int parameter, Node left, Node right, int nodes) {
        double evaluate(double[] row, double[] parameters) {
            if (input >= 0) return row[input];
            if (parameter >= 0) return parameters[parameter];
            if (op == null) return literal;
            return op.evaluate(left.evaluate(row, parameters), right == null ? 0 : right.evaluate(row, parameters));
        }

        ScientificFormula materialize(double[] parameters) {
            if (input >= 0) return ScientificFormula.input(input);
            if (parameter >= 0) return ScientificFormula.literal(parameters[parameter]);
            if (op == null) return ScientificFormula.literal(literal);
            var first = left.materialize(parameters);
            return right == null ? first.unary(op) : first.binary(op, right.materialize(parameters));
        }
    }

    private static Node compile(Expr tree, List<Double> parameters, boolean fixed) {
        if (tree instanceof VariableExpr variable) return new Node(null, Integer.parseInt(variable.name().substring(1)), 0, -1, null, null, 1);
        var function = (FunctionExpr) tree;
        if (ScientificFormula.isLiteral(function)) {
            double value = ScientificFormula.literalValue(function);
            int parameter = fixed ? -1 : parameters.size();
            if (!fixed) parameters.add(value);
            return new Node(null, -1, value, parameter, null, null, 1);
        }
        var op = ScientificFormula.operation(function);
        Node left = compile(function.argument(), parameters, fixed);
        Node right = null;
        if (function.arguments().size() == 2) {
            Expr second = function.arguments().get(1);
            right = compile(second, parameters, fixed || discreteExponent(op, second));
        }
        return new Node(op, -1, 0, -1, left, right, 1 + left.nodes + (right == null ? 0 : right.nodes));
    }

    private record Trial(double[] parameters, double[][] columns, ResidualSpectrumSearch.Fit fit) {}

    private static final class Fitter {
        private final List<Node> terms;
        private final double[][] x;
        private final double[] response;
        private final FormulaSearchWork work;
        private final double scale;
        private final double variance;
        private Status lastFailure = Status.NONFINITE_DOMAIN;

        private Fitter(List<Node> terms, double[][] x, double[] y, FormulaSearchWork work) {
            this.terms = terms;
            this.x = x;
            this.work = work;
            double magnitude = Arrays.stream(y).map(Math::abs).max().orElse(0);
            scale = magnitude == 0 ? 1 : magnitude;
            response = Arrays.stream(y).map(value -> value / scale).toArray();
            double mean = Arrays.stream(response).average().orElseThrow();
            variance = Arrays.stream(response).map(value -> (value - mean) * (value - mean)).sum();
        }

        private double[][] columns(double[] parameters) {
            if (!Arrays.stream(parameters).allMatch(Double::isFinite)) return null;
            var result = new double[terms.size()][x.length];
            for (int j = 0; j < terms.size(); j++) {
                var term = terms.get(j);
                for (int i = 0; i < x.length; i++) {
                    if (!work.evaluate(term.nodes)) return null;
                    result[j][i] = term.evaluate(x[i], parameters);
                    if (!Double.isFinite(result[j][i])) return null;
                }
            }
            return result;
        }

        private Trial profile(double[] parameters) {
            var columns = columns(parameters);
            if (columns == null || work.exhausted() || work.cancelled()) return null;
            var fit = ResidualSpectrumSearch.profile(columns, response, new double[0]);
            if (!Double.isFinite(fit.sse()) || !Double.isFinite(fit.intercept())
                    || !Arrays.stream(fit.slopes()).allMatch(Double::isFinite)) {
                lastFailure = Status.NUMERICAL_FAILURE;
                return null;
            }
            return new Trial(parameters, columns, fit);
        }

        private Trial descend(Trial current, double[] delta, double damping) {
            for (int backtrack = 0; backtrack < 10 && !work.exhausted() && !work.cancelled(); backtrack++, damping *= 0.5) {
                double[] next = current.parameters.clone();
                for (int j = 0; j < next.length; j++) next[j] += damping * delta[j];
                var trial = profile(next);
                if (trial != null && trial.fit.sse() < current.fit.sse()) return trial;
            }
            return null;
        }

        private double[] step(Trial current) {
            int nonlinear = current.parameters.length;
            var jacobian = new double[nonlinear + terms.size() + 1][x.length];
            for (int j = 0; j < nonlinear; j++) {
                double h = Math.cbrt(Math.ulp(1.0)) * Math.max(1, Math.abs(current.parameters[j]));
                var upper = current.parameters.clone();
                var lower = current.parameters.clone();
                upper[j] += h;
                lower[j] -= h;
                var plus = columns(upper);
                var minus = columns(lower);
                if (work.exhausted() || work.cancelled() || plus == null && minus == null) return null;
                double distance = plus != null && minus != null ? 2 * h : h;
                if (plus == null) plus = current.columns;
                if (minus == null) minus = current.columns;
                for (int term = 0; term < terms.size(); term++) for (int i = 0; i < x.length; i++) {
                    jacobian[j][i] += current.fit.slopes()[term] * (plus[term][i] - minus[term][i]) / distance;
                }
                if (!Arrays.stream(jacobian[j]).allMatch(Double::isFinite)) return null;
            }
            Arrays.fill(jacobian[nonlinear], 1);
            for (int term = 0; term < terms.size(); term++) jacobian[nonlinear + 1 + term] = current.columns[term].clone();
            return CenteredLeastSquares.solve(jacobian, current.fit.residual().clone(), false);
        }

        private ScientificFormula materialize(Trial fit) {
            double intercept = fit.fit.intercept() * scale;
            if (!Double.isFinite(intercept)) return null;
            ScientificFormula result = ScientificFormula.literal(intercept);
            for (int j = 0; j < terms.size(); j++) {
                double slope = fit.fit.slopes()[j] * scale;
                if (!Double.isFinite(slope)) return null;
                // Retain zero coefficients: dropping a term could erase its real-domain restriction.
                var term = ScientificFormula.literal(slope).multiply(terms.get(j).materialize(fit.parameters));
                result = result.add(term);
            }
            return result;
        }
    }
}
