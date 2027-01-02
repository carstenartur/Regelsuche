package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Joint fit of flow rates in discrete storage balances, one time unit per transition. */
public final class BalancedFlows {
    public static final int OUTSIDE = -1;

    private BalancedFlows() {}

    /** One nonnegative coefficient per basis. A signed internal basis permits reversible exchange. */
    public record Flow(int from, int to, ScientificFormula basis) {
        public Flow {
            if (from < OUTSIDE || to < OUTSIDE || from == to || basis == null)
                throw new IllegalArgumentException("Expected two distinct endpoints and a basis");
        }
    }

    /** Evaluate all next states on the same row. Internal flows enter twice with opposite signs. */
    public record Model(List<ScientificFormula> next, List<ScientificFormula> flux, List<Double> rates) {
        public Model {
            next = List.copyOf(next);
            flux = List.copyOf(flux);
            rates = List.copyOf(rates);
        }

        public double[] step(double... row) {
            double[] prediction = new double[next.size()];
            for (int i = 0; i < prediction.length; i++) prediction[i] = stock(next.get(i).applyAsDouble(row));
            return prediction;
        }
    }

    /** Rows contain measured stores followed by external predictors, in chronological order. */
    public static Model fit(double[][] rows, int stores, List<Flow> flows, Runnable guard) {
        guard.run();
        if (stores < 1 || stores > ScientificFormula.MAX_INPUTS || rows.length < 2 || flows.isEmpty()
                || flows.size() > 64 || (long) stores * (rows.length-1) * flows.size() > 2_000_000)
            throw new IllegalArgumentException("Invalid or oversized balance design");
        for (var edge : flows)
            if (edge.from >= stores || edge.to >= stores) throw new IllegalArgumentException("Unknown store");
        var change = new double[(rows.length-1)*stores];
        var design = new double[flows.size()][change.length];
        for (int t = 0; t < rows.length; t++) {
            if (t % 64 == 0) guard.run();
            var row = rows[t];
            if (row == null || row.length != rows[0].length || row.length < stores
                    || row.length > ScientificFormula.MAX_INPUTS)
                throw new IllegalArgumentException("Invalid balance row");
            for (int s = 0; s < row.length; s++) {
                if (!Double.isFinite(row[s])) throw new IllegalArgumentException("Nonfinite observation");
                if (s < stores && t > 0) change[(t-1)*stores+s] = stock(row[s]) - stock(rows[t-1][s]);
            }
            if (t+1 < rows.length) fill(row, flows, design, t*stores);
        }
        guard.run();
        var rates = CenteredLeastSquares.solveUncenteredFullRank(design, change);
        guard.run();
        if (rates == null) throw new IllegalArgumentException("Unidentifiable flows");
        var model = assemble(stores, flows, rates);
        for (int t = 0; t < rows.length-1; t++) {
            if (t % 64 == 0) guard.run();
            model.step(rows[t]);
        }
        return model;
    }

    private static void fill(double[] row, List<Flow> flows, double[][] design, int offset) {
        for (int j = 0; j < flows.size(); j++) {
            var edge = flows.get(j);
            double f;
            try {
                f = edge.basis.applyAsDouble(row);
            } catch (ArrayIndexOutOfBoundsException e) {
                throw new IllegalArgumentException("Missing basis input", e);
            }
            if (!Double.isFinite(f) || (edge.from == OUTSIDE || edge.to == OUTSIDE) && f < 0)
                throw new IllegalArgumentException("Invalid flux basis");
            if (edge.from != OUTSIDE) design[j][offset+edge.from] = -f;
            if (edge.to != OUTSIDE) design[j][offset+edge.to] = f;
        }
    }

    private static Model assemble(int stores, List<Flow> flows, double[] rates) {
        var next = new ScientificFormula[stores];
        Arrays.setAll(next, ScientificFormula::input);
        var flux = new ArrayList<ScientificFormula>();
        for (int j = 0; j < flows.size(); j++) {
            var edge = flows.get(j);
            var f = literal(stock(rates[j])).multiply(edge.basis);
            flux.add(f);
            if (edge.from != OUTSIDE) next[edge.from] = next[edge.from].subtract(f);
            if (edge.to != OUTSIDE) next[edge.to] = next[edge.to].add(f);
        }
        return new Model(Arrays.asList(next), flux, Arrays.stream(rates).boxed().toList());
    }

    private static double stock(double value) {
        if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid stock or rate");
        return value;
    }

    /** Observations (upstream stock, downstream stock, input), target = next downstream stock. */
    public static ScientificFormula reservoir(double[][] x, double[] y, Runnable guard) {
        return pair(x, y, false, guard).next.get(1);
    }

    /** Equal heat capacities, stocks measured relative to ambient, input = supplied heat. */
    public static ScientificFormula thermal(double[][] x, double[] y, Runnable guard) {
        return pair(x, y, true, guard).next.get(1);
    }

    public static Model pair(double[][] x, double[] y, boolean reversible, Runnable guard) {
        if (x.length != y.length) throw new IllegalArgumentException("Expected one target per observation");
        for (int t = 0; t < x.length; t++) {
            if (t % 64 == 0) guard.run();
            if (x[t] == null || x[t].length != 3 || (t > 0 && y[t-1] != x[t][1]))
                throw new IllegalArgumentException("Expected consecutive rows (stock1, stock2, input) -> next stock2");
            stock(x[t][2]);
            stock(y[t]);
        }
        var model = fit(x, 2, List.of(new Flow(OUTSIDE, 0, input(2)),
                new Flow(0, 1, reversible ? input(0).subtract(input(1)) : input(0)),
                new Flow(1, OUTSIDE, input(1))), guard);
        double transfer = model.rates.get(1);
        if (transfer > 1 || model.rates.get(2) + (reversible ? transfer : 0) > 1)
            throw new IllegalArgumentException("Losses can exceed the available stock");
        return model;
    }
}
