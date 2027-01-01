package de.regelsuche.math.algorithms.scientific;

import java.util.Arrays;
import java.util.HashMap;
import java.util.function.BooleanSupplier;

/** Equivalence is scoped to the supplied rows. Never use as a predictive simplifier. */
final class ObservedRewrite {
    private record Column(double[] values) {
        @Override public int hashCode() { return Arrays.hashCode(values); }
        @Override public boolean equals(Object obj) {
            return obj instanceof Column c && Arrays.equals(values,c.values);
        }
    }

    static ScientificFormula reduce(ScientificFormula original, double[][] x, BooleanSupplier stop) {
        if (original.portableTree().isEmpty())
            return original;
        var slots = SharedFormula.compile(original).slots();
        long estimate = (8L*x.length+96)*(slots.size()+(long)x[0].length);
        if (!SearchResources.fits(estimate)) {
            SearchTrace.record("rewrite","MEMORY",original,estimate);
            return original;
        }
        var cheapest = new HashMap<Column,ScientificFormula>();
        for (int j = 0; j < x[0].length; j++) {
            int k = j;
            cheapest.putIfAbsent(new Column(Arrays.stream(x).mapToDouble(r -> r[k]).toArray()),ScientificFormula.input(j));
        }
        var values = new double[slots.size()][x.length];
        var forms = new ScientificFormula[slots.size()];
        for (int i = 0; i < slots.size(); i++) {
            if (stop.getAsBoolean()) return original;
            var s = slots.get(i);
            int a = s.left(), b = s.right();
            var v = values[i];
            if (s.op() == null) {
                forms[i] = a < 0 ? ScientificFormula.literal(s.literal()) : ScientificFormula.input(a);
                for (int j = 0; j < v.length; j++) v[j] = a < 0 ? s.literal() : x[j][a];
                continue;
            }
            for (int j = 0; j < v.length; j++) v[j] = s.op().evaluate(values[a][j],values[b][j]);
            if (!Arrays.stream(v).allMatch(Double::isFinite)) return original;
            var candidate = s.op().key.equals(s.op().symbol) ? forms[a].unary(s.op()) : forms[a].binary(s.op(),forms[b]);
            if (Arrays.stream(v).allMatch(d -> Double.compare(d,v[0]) == 0)) candidate = ScientificFormula.literal(v[0]);
            forms[i] = cheapest.merge(new Column(v),candidate,
                    (l,r) -> l.compareSize(r) <= 0 ? l : r);
        }
        var result = forms[forms.length-1].shared();
        return verified(original,result,x,stop) ? result : original;
    }

    private static boolean verified(ScientificFormula original, ScientificFormula result,
                                    double[][] x, BooleanSupplier stop) {
        if (result.compareSize(original) >= 0 ||
                result.directOperationCount() > original.directOperationCount()) return false;
        for (var row : x) {
            if (stop.getAsBoolean() || Double.compare(original.applyAsDouble(row),result.applyAsDouble(row)) != 0)
                return false;
        }
        return true;
    }
}
