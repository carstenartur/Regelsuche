package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.ast.Expr;
import de.regelsuche.ast.FunctionExpr;
import de.regelsuche.ast.VariableExpr;
import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/** Exact, caller-specified acceptance requirements applied to final fitted models. */
public final class ScientificConstraintSelection {
    private ScientificConstraintSelection() {}

    /** The model allowance counts distinct portable trees; all opaque predictors share one unsupported group. */
    public record Policy(List<BernsteinPositivity.Interval> box, ScientificFormulaConstraints.Requirements requirements,
                         int maximumDepth, int maximumModels, IterationLimits limits) {
        public Policy {
            box = List.copyOf(box);
            Objects.requireNonNull(requirements, "requirements");
            Objects.requireNonNull(limits, "limits");
            int dimensions = box.size();
            if (box.isEmpty() || box.size() > 2 || maximumDepth < 0 || maximumDepth > 16
                    || maximumModels < 1 || maximumModels > 256
                    || requirements.nondecreasingAxes().stream().anyMatch(axis -> axis >= dimensions)) {
                throw new IllegalArgumentException("invalid scientific constraint policy");
            }
        }
    }

    public record Checked(EquationModel model, ScientificFormulaConstraints.Result constraints) {
        public Checked { Objects.requireNonNull(model); Objects.requireNonNull(constraints); }
    }

    /**
     * Only the ranked subset and prediction satisfy the policy. Checks cover each original ranked model;
     * models with identical portable trees share the same constraint result and its proof work.
     * Numerical search diagnostics remain available separately.
     */
    public record Result(EquationSearchResult numericalSearch, List<Checked> checks, List<RankedEquation> ranked,
                         int untestedModels, long work, String termination) {
        public Result {
            Objects.requireNonNull(numericalSearch);
            checks = List.copyOf(checks);
            ranked = List.copyOf(ranked);
            Objects.requireNonNull(termination);
            if (untestedModels < 0 || work < 0) throw new IllegalArgumentException("invalid constraint accounting");
        }
        public Optional<RankedEquation> prediction() { return ranked.stream().findFirst(); }
    }

    /**
     * Runs after all fitting and coefficient refinement, before selecting a constrained prediction.
     * The canonical portable-tree order and a shared budget keep proof effort independent of holdout scores.
     * Key preparation must finish before any proof, so exhaustion cannot admit a rank-dependent prefix.
     * Mathematical acceptance is never fed back into generation, fitting or learned memory.
     */
    public static Result select(EquationSearchResult search, Policy policy) {
        Objects.requireNonNull(search, "search");
        Objects.requireNonNull(policy, "policy");
        if (search.featureCount() != policy.box().size()) throw new IllegalArgumentException("constraint box differs from inputs");
        var work = new CertificateWork(policy.limits(), () -> false);
        var checks = new ArrayList<Checked>();
        var accepted = new IdentityHashMap<EquationModel, Boolean>();
        String termination = "COMPLETED";
        try {
            var prepared = prepare(search.ranked(), work);
            var ordered = prepared.groups().values().stream().limit(policy.maximumModels()).toList();
            if (ordered.size() < prepared.groups().size()) termination = "MODEL_LIMIT";
            long retained = prepared.cells();
            for (var group : ordered) {
                work.charge(1);
                var checked = check(group.formula(), policy, work.remainingLimits(retained));
                work.chargeCompleted(checked.work());
                retained += retainedCells(checked, work) + 2L * group.models().size();
                work.cells(retained);
                // Admit a whole equivalence group atomically, including its per-model accounting.
                work.charge(group.models().size());
                for (var model : group.models()) {
                    checks.add(new Checked(model, checked));
                    if (checked.status() == ScientificFormulaConstraints.Status.CERTIFIED) accepted.put(model, Boolean.TRUE);
                }
            }
        } catch (CertificateWork.Stop stop) {
            termination = stop.getMessage();
        }
        var ranked = search.ranked().stream().filter(entry -> accepted.containsKey(entry.model())).toList();
        return new Result(search, checks, ranked, search.ranked().size() - checks.size(), work.used(), termination);
    }

    private record Group(Optional<ScientificFormula> formula, List<EquationModel> models) {}
    private record Prepared(Map<String, Group> groups, long cells) {}

    private static Prepared prepare(List<RankedEquation> ranked, CertificateWork work) {
        var groups = new TreeMap<String, Group>();
        long retained = 0;
        int maximumKey = 0;
        for (var entry : ranked) {
            work.charge(1);
            var formula = entry.model().archiveFormula().filter(value -> value.portableTree().isPresent());
            // Opaque predictors are never evaluated or expanded, and sort after portable trees.
            String key = "~opaque";
            if (formula.isPresent()) {
                var builder = new StringBuilder();
                appendKey(formula.orElseThrow().portableTree().orElseThrow(), builder, retained, 0, work);
                key = builder.toString();
            }
            // Retain the peak scratch reservation so duplicate-key timing cannot change whether preparation fits.
            maximumKey = Math.max(maximumKey, key.length());
            var group = groups.get(key);
            if (group == null) {
                retained += key.length() + 1L;
                work.cells(retained + maximumKey);
                group = new Group(formula, new ArrayList<>());
                groups.put(key, group);
            }
            work.cells(++retained + maximumKey);
            group.models().add(entry.model());
        }
        return new Prepared(groups, retained);
    }

    private static void appendKey(Expr tree, StringBuilder key, long retained, int depth, CertificateWork work) {
        work.charge(1);
        if (depth > 64) throw new CertificateWork.Stop("EXPRESSION_DEPTH");
        if (tree instanceof VariableExpr variable) {
            work.cells(retained + key.length() + variable.name().length() + 2L);
            key.append('v').append(variable.name()).append(';');
            return;
        }
        var function = (FunctionExpr) tree;
        // ScientificFormula encodes every literal's raw binary64 bits in this canonical function name.
        work.cells(retained + key.length() + function.name().length() + 3L);
        key.append('f').append(function.name()).append('(');
        for (var child : function.arguments()) appendKey(child, key, retained, depth + 1, work);
        work.cells(retained + key.length() + 1L);
        key.append(')');
    }

    private static ScientificFormulaConstraints.Result check(Optional<ScientificFormula> formula,
            Policy policy, IterationLimits limits) {
        if (formula.isEmpty()) return new ScientificFormulaConstraints.Result(ScientificFormulaConstraints.Status.UNSUPPORTED,
                "OPAQUE_PREDICTOR", List.of(), Optional.empty(), 0);
        return ScientificFormulaConstraints.check(formula.orElseThrow(), policy.box(), policy.requirements(),
                policy.maximumDepth(), limits);
    }

    private static long retainedCells(ScientificFormulaConstraints.Result result, CertificateWork work) {
        long retained = 1;
        for (var obligation : result.obligations()) {
            work.charge(1);
            retained += obligation.polynomial().terms().size() + 1L;
            if (obligation.certificate().isPresent()) {
                retained += certificateCells(obligation.certificate().orElseThrow(), work);
            }
            work.cells(retained);
        }
        return retained;
    }

    private static long certificateCells(BernsteinPositivity.Certificate certificate, CertificateWork work) {
        long retained = certificate.steps().size() + 1L;
        work.cells(retained);
        for (var step : certificate.steps()) {
            work.charge(1);
            if (step instanceof BernsteinPositivity.Leaf leaf) retained += leaf.coefficients().size() + 2L * leaf.box().size();
            work.cells(retained);
        }
        return retained;
    }
}
