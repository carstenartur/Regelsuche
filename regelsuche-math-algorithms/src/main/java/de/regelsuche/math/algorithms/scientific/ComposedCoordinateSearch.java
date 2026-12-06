package de.regelsuche.math.algorithms.scientific;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import de.regelsuche.math.algorithms.scientific.CoordinateDictionary.Column;

/** Fits m(x) L(a + b u(x) + c v(x)) using transformations of anonymous fitting observations. */
final class ComposedCoordinateSearch {
    private static final int SCREEN_ROWS = 48;
    private static final int MAX_REFITS = 16;
    private static final double MIN_GAIN = .985;
    private static final double ROUND_OFF = 1e-12;
    private static final int JOINT_ANCHORS = 48;
    private final boolean joint;
    private final List<Column> columns;
    private final Map<Integer, double[]> correlations = new HashMap<>();
    private final ArrayList<Hypothesis> shortlist;

    private record Hypothesis(ScientificFormula factor, CoordinateResponse link, int first, int second, double merit) {}

    private ComposedCoordinateSearch(List<Column> columns, ArrayList<Hypothesis> shortlist, boolean joint) {
        this.joint = joint;
        this.columns = columns;
        this.shortlist = shortlist;
    }

    static List<EquationModel> fit(double[][] x, double[] y) {
        return fit(x, y, false, (free, fixed) -> {});
    }

    static List<EquationModel> fit(double[][] x, double[] y, boolean joint,
                                   BiConsumer<EquationModel, EquationModel> rationalAlternative) {
        if (y.length < 36 || x[0].length > 8) return List.of();
        int count = Math.min(SCREEN_ROWS, x.length);
        double[][] rows = new double[count][];
        double[] response = new double[count];
        for (int i = 0; i < count; i++) {
            int index = i * (x.length - 1) / (count - 1);
            rows[i] = x[index];
            response[i] = y[index];
        }
        var dictionary = new CoordinateDictionary(rows, joint);
        var search = new ComposedCoordinateSearch(dictionary.columns(), new ArrayList<>(), joint);
        for (var factor : dictionary.factors()) {
            double[] values = CoordinateDictionary.values(factor, rows);
            search.screenFactor(factor, values, response);
        }
        var models = new ArrayList<EquationModel>();
        for (var hypothesis : search.shortlist) {
            var model = search.refit(hypothesis, x, y, rationalAlternative);
            if (model != null) models.add(model);
        }
        return models;
    }

    private void screenFactor(ScientificFormula factor, double[] values, double[] response) {
        var rows = CoordinateFactorRows.from(response, values);
        if (rows == null) return;
        var local = rows.complete() ? this : restrictDirections(rows);
        double[] observed = rows.select(response);
        double[] multipliers = rows.select(values);
        for (var link : CoordinateResponse.values()) {
            var target = link.transform(observed, multipliers);
            if (target != null && CoordinateDictionary.unitDirection(target.values())) {
                local.screen(factor, link, target.values());
            }
        }
    }

    private ComposedCoordinateSearch restrictDirections(CoordinateFactorRows rows) {
        var restricted = new ArrayList<Column>(columns.size());
        for (Column column : columns) {
            double[] direction = rows.select(column.direction());
            if (!CoordinateDictionary.unitDirection(direction)) java.util.Arrays.fill(direction, 0);
            restricted.add(new Column(column.formula(), direction));
        }
        return new ComposedCoordinateSearch(restricted, shortlist, joint);
    }

    private void screen(ScientificFormula factor, CoordinateResponse link, double[] response) {
        double[] strength = new double[columns.size()];
        int first = -1;
        double best = 0;
        for (int i = 0; i < strength.length; i++) {
            strength[i] = CoordinateDictionary.dot(columns.get(i).direction(), response);
            double gain = strength[i] * strength[i];
            if (gain > best) {
                best = gain;
                first = i;
            }
        }
        if (first < 0) return;
        offer(factor, link, first, -1, best);
        if (best >= 1 - ROUND_OFF) return;
        if (joint) {
            // Dictionary order bounds the work independently of marginal correlations. The greedy
            // path is fitted separately and cannot lose a shortlist slot to these alternatives.
            for (int anchor = 0; anchor < Math.min(columns.size(), JOINT_ANCHORS); anchor++) {
                bestPartner(factor, link, strength, anchor, anchor + 1);
            }
        } else {
            bestPartner(factor, link, strength, first, 0);
        }
    }

    private void bestPartner(ScientificFormula factor, CoordinateResponse link, double[] strength,
                             int first, int from) {
        double[] correlation = correlations.computeIfAbsent(first, this::columnCorrelations);
        double best = strength[first] * strength[first];
        int second = -1;
        double pairGain = best;
        for (int i = from; i < strength.length; i++) {
            double remainder = 1 - correlation[i] * correlation[i];
            if (remainder < 1e-9) continue;
            double partial = strength[i] - correlation[i] * strength[first];
            double gain = best + partial * partial / remainder;
            if (gain > pairGain) {
                pairGain = gain;
                second = i;
            }
        }
        if (second >= 0) offer(factor, link, first, second, pairGain);
    }

    private double[] columnCorrelations(int index) {
        double[] values = new double[columns.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = CoordinateDictionary.dot(columns.get(index).direction(), columns.get(i).direction());
        }
        return values;
    }

    private void offer(ScientificFormula factor, CoordinateResponse link, int first, int second, double gain) {
        if (gain < MIN_GAIN) return;
        int operations = factor.operationCount() + columns.get(first).formula().operationCount();
        if (second >= 0) operations += 2 + columns.get(second).formula().operationCount();
        double merit = Math.min(1, gain) - ROUND_OFF * operations;
        if (shortlist.size() == MAX_REFITS && merit <= shortlist.getLast().merit()) return;
        shortlist.add(new Hypothesis(factor, link, first, second, merit));
        shortlist.sort(Comparator.comparingDouble(Hypothesis::merit).reversed());
        if (shortlist.size() > MAX_REFITS) shortlist.removeLast();
    }

    private EquationModel refit(Hypothesis hypothesis, double[][] x, double[] y,
                                BiConsumer<EquationModel, EquationModel> alternative) {
        double[] factor = CoordinateDictionary.values(hypothesis.factor(), x);
        var rows = CoordinateFactorRows.from(y, factor);
        if (rows == null) return null;
        var target = hypothesis.link().transform(rows.select(y), rows.select(factor));
        if (target == null) return null;
        var first = columns.get(hypothesis.first()).formula();
        var terms = hypothesis.second() < 0 ? List.of(first) : List.of(first, columns.get(hypothesis.second()).formula());
        double[][] values = new double[terms.size()][];
        for (int i = 0; i < terms.size(); i++) {
            values[i] = CoordinateDictionary.values(terms.get(i), x);
            if (values[i] == null) return null;
            values[i] = rows.select(values[i]);
        }
        var fit = ResidualSpectrumSearch.profile(values, target.values(), new double[0]);
        if (!Double.isFinite(fit.intercept())) return null;
        ScientificFormula inner = ScientificFormula.literal(fit.intercept());
        for (int i = 0; i < terms.size(); i++) {
            double weight = fit.slopes()[i];
            if (!Double.isFinite(weight) || weight == 0) return null;
            inner = inner.add(ScientificFormula.literal(weight).multiply(terms.get(i)));
        }
        var formula = hypothesis.factor().multiply(hypothesis.link().restore(inner, target.sign()));
        if (CoordinateDictionary.values(formula, x) == null) return null;
        var free = new EquationModel(joint ? "joint_coordinate" : "composed_coordinate", formula.expression(),
                formula.operationCount() + 1, terms.size() + 1, formula);
        if (joint) {
            RationalCoordinateFit.variants(terms, values, target.values(), fit, innerModel ->
                hypothesis.factor().multiply(hypothesis.link().restore(innerModel, target.sign())),
                fixed -> alternative.accept(free, fixed));
        }
        return free;
    }
}
