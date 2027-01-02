package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.scientific.GroupedFormulaSearch.Sample;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BiConsumer;

/** Invocation-local bases for descriptive fits. Do not feed fitted labels into forecasting. */
final class TermSearch {
    record Basis(String stage, ScientificFormula original, List<ScientificFormula> terms) {
        Basis { terms = List.copyOf(terms); }
    }

    private final Sample data;
    private final BiConsumer<String, ScientificFormula> retain;
    private final List<Basis> bases = new ArrayList<>();
    private final LinkedHashMap<Object, ScientificFormula> terms = new LinkedHashMap<>();

    TermSearch(Sample data, BiConsumer<String, ScientificFormula> retain) {
        this.data = data;
        this.retain = retain;
    }

    void remember(String stage, ScientificFormula original, SymbolicFit fit) {
        var active = new ArrayList<ScientificFormula>();
        for (int i = 0; i < fit.weights.length; i++) {
            if (fit.weights[i] == 0) continue;
            var term = fit.terms.get(i);
            active.add(term);
        }
        append(new Basis(stage, original, active));
    }

    List<Basis> snapshot() { return List.copyOf(bases); }

    void append(Basis basis) {
        bases.add(basis);
        for (var term : basis.terms) terms.putIfAbsent(term.tree(), term);
    }

    void refit(EquationSearchDeadline limit) {
        for (var basis : bases) {
            if (limit.stopRequested()) break;
            fit("refit/" + basis.stage, basis.terms, basis.original);
        }
    }

    void combine(EquationSearchDeadline limit) {
        var pool = List.copyOf(terms.values());
        if (!limit.stopRequested()) fit("combine/all", pool, null);
        select("combine", pool, limit);
    }

    void expand(EquationSearchDeadline limit) {
        int p = data.x()[0].length;
        long available = Math.min(SearchResources.remaining(),Runtime.getRuntime().maxMemory());
        int cap = (int)Math.min(Integer.MAX_VALUE-1,available / (128L + 8L*data.y().length));
        var powers = new ArrayList<ScientificFormula>();
        for (int degree = 1; degree <= (p <= 2 ? 10 : 5) && !limit.stopRequested(); degree++) {
            enumerate(powers, p, 0, degree, null, cap + 1);
            if (powers.size() > cap) {
                SearchTrace.record("power", "DICTIONARY_LIMIT", powers.removeLast(), cap);
                break;
            }
            if (!limit.stopRequested()) fit("power/all" + degree, powers, null);
        }
        select("power", powers, limit);
        if (!terms.isEmpty() && !limit.stopRequested()) {
            var mixed = new LinkedHashMap<>(terms);
            for (var term : powers) mixed.putIfAbsent(term.tree(), term);
            select("mixed", List.copyOf(mixed.values()), limit);
        }
    }

    private static void enumerate(List<ScientificFormula> pool, int p, int start, int degree,
                                  ScientificFormula prefix, int cap) {
        for (int j = start; j < p && pool.size() < cap; j++) {
            var x = ScientificFormula.input(j);
            var term = prefix == null ? x : prefix.multiply(x);
            if (degree == 1) pool.add(term);
            else enumerate(pool, p, j, degree - 1, term, cap);
        }
    }

    private void fit(String stage, List<ScientificFormula> basis, ScientificFormula parent) {
        long estimate = 32L*basis.size()*(data.y().length+(long)basis.size());
        if (!SearchResources.fits(estimate)) {
            SearchTrace.record(stage,"MEMORY",null,estimate,parent);
            return;
        }
        ScientificFormula f;
        try {
            f = SymbolicFit.fit(data.x(), data.y(), basis, 0).formula();
        } catch (ArithmeticException ex) {
            SearchTrace.record(stage, "FIT_FAILED", null, basis.size(), parent);
            return;
        }
        String rejection = data.domain().rejection(f);
        SearchTrace.record(stage, rejection == null ? "REFITTED" : rejection, f, FormulaTreeOps.nodes(f.tree()), parent);
        if (rejection == null) retain.accept(stage, f);
    }

    private static double dot(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) sum += a[i] * b[i];
        return sum;
    }

    private static void center(double[] v) {
        double mean = Arrays.stream(v).average().orElseThrow();
        for (int i = 0; i < v.length; i++) v[i] -= mean;
    }

    private static void remove(double[] v, double[] direction, double squared) {
        double slope = dot(direction, v) / squared;
        for (int i = 0; i < v.length; i++) v[i] -= slope * direction[i];
    }

    private static int best(double[][] columns, double[] residual) {
        int index = -1;
        double high = 0;
        for (int j = 0; j < columns.length; j++) {
            var v = columns[j];
            if (v == null) continue;
            double norm = dot(v, v);
            double gain = norm > 1e-18 ? Math.abs(dot(v, residual)) / Math.sqrt(norm) : 0;
            if (gain > high) {
                high = gain;
                index = j;
            }
        }
        return index;
    }

    /** Orthogonal forward selection. QR refits use the original terms at each checkpoint. */
    private void select(String stage, List<ScientificFormula> pool, EquationSearchDeadline limit) {
        var residual = data.y().clone();
        center(residual);
        var columns = new double[pool.size()][];
        for (int j = 0; j < pool.size(); j++) {
            if (limit.stopRequested()) return;
            var f = pool.get(j);
            double[] v = Arrays.stream(data.x()).mapToDouble(f::applyAsDouble).toArray();
            center(v);
            double scale = Math.sqrt(dot(v, v));
            if (!(scale > 0 && Double.isFinite(scale))) {
                SearchTrace.record(stage, "DEGENERATE_COLUMN", f, scale);
                continue;
            }
            for (int i = 0; i < v.length; i++) v[i] /= scale;
            columns[j] = v;
        }
        var chosen = new ArrayList<ScientificFormula>();
        int max = Math.min(pool.size(), residual.length - 1);
        for (int k = 1; k <= max && !limit.stopRequested(); k++) {
            int index = best(columns, residual);
            if (index < 0) {
                SearchTrace.record(stage, "NO_GAIN", null, chosen.size());
                break;
            }
            chosen.add(pool.get(index));
            var u = columns[index];
            columns[index] = null;
            double squared = dot(u, u);
            double gain = dot(u, residual);
            SearchTrace.record(stage, "TERM_GAIN_SSE", pool.get(index), gain * gain / squared);
            remove(residual, u, squared);
            for (var v : columns) if (v != null) remove(v, u, squared);
            if (k <= 12 || k % 8 == 0 || k == max || k == pool.size()) fit(stage + "/" + k, chosen, null);
        }
        if (chosen.size() == max) SearchTrace.record(stage, "TERM_LIMIT", null, max);
    }
}
