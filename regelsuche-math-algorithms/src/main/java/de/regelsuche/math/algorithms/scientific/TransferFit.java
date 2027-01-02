package de.regelsuche.math.algorithms.scientific;

import static de.regelsuche.math.algorithms.scientific.ScientificFormula.input;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/** Inner validation always groups identical input vectors and recomputes scaling on the fit side. */
final class TransferFit {
    record Score(double gain, int cost) {}
    record Recipe(int degree, ScientificFormula body) {}
    record Fold(double[][] x, double[] y, int[] validation) {}

    static void check(double[][] x, double[] y) {
        if (x.length == 0 || x.length != y.length || x[0].length == 0)
            throw new IllegalArgumentException("Expected paired nonempty samples");
        for (int i = 0; i < y.length; i++)
            if (!Double.isFinite(y[i]) || x[i].length != x[0].length || !Arrays.stream(x[i]).allMatch(Double::isFinite))
                throw new IllegalArgumentException("Invalid sample");
    }

    static List<Fold> folds(double[][] x, double[] y) {
        var groups = new LinkedHashMap<List<Double>,Integer>();
        int[] group = new int[y.length];
        for (int i = 0; i < y.length; i++)
            group[i] = groups.computeIfAbsent(Arrays.stream(x[i]).map(v -> v == 0 ? 0 : v).boxed().toList(),
                    k -> groups.size());
        var order = new ArrayList<>(groups.values());
        Collections.shuffle(order, new Random(42));
        var result = new ArrayList<Fold>();
        if (order.size() < 2) return result;
        for (int fold = 0; fold < 3; fold++) {
            int id = fold;
            int[] train = IntStream.range(0,y.length).filter(i -> order.get(group[i]) % 3 != id).toArray();
            int[] val = IntStream.range(0,y.length).filter(i -> order.get(group[i]) % 3 == id).toArray();
            if (val.length > 0) result.add(new Fold(Arrays.stream(train).mapToObj(i -> x[i]).toArray(double[][]::new),
                    Arrays.stream(train).mapToDouble(i -> y[i]).toArray(),val));
        }
        return result;
    }

    static ScientificFormula fit(double[][] x, double[] y, ScientificFormula body) {
        return fit(x,y,new Recipe(1,body));
    }

    static ScientificFormula fit(double[][] x, double[] y, Recipe recipe) {
        return fit(x,y,recipe,false);
    }

    static ScientificFormula fit(double[][] x, double[] y, Recipe recipe, boolean retainSlots) {
        if (recipe.degree == 0) return literal(Arrays.stream(y).average().orElseThrow());
        int p = Math.min(24,x[0].length);
        var terms = new ArrayList<ScientificFormula>();
        var z = new ScientificFormula[p];
        for (int j = 0; j < p; j++) {
            int col = j;
            double m = Arrays.stream(x).mapToDouble(row -> row[col]).average().orElseThrow();
            double s = Math.sqrt(Arrays.stream(x).mapToDouble(row -> (row[col]-m)*(row[col]-m)).average().orElseThrow());
            z[j] = input(j).subtract(literal(m)).divide(literal(s > 0 ? s : 1));
            terms.add(input(j));
        }
        if (recipe.degree == 2) {
            for (int j = 0; j < p; j++) for (int k = 0; k <= j && terms.size() < p + 24; k++)
                terms.add(z[j].multiply(z[k]));
        }
        if (recipe.body != null) {
            for (int v : new int[]{0,-1,1}) for (int j = 0; j < p && terms.size() < p + 24; j++) {
                var a = z[j];
                var b = z[(j+1)%p];
                var t = literal(v);
                terms.add(recipe.body.withInputs(new ScientificFormula[]{a,t,b,a,t,b,t,a}));
            }
        }
        return SymbolicFit.fit(x,y,terms,1.0).formula(retainSlots);
    }

    private static double error(List<Fold> folds, double[][] x, double[] y, Recipe recipe) {
        return error(folds,x,y,recipe,null);
    }

    private static double error(List<Fold> folds, double[][] x, double[] y, Recipe recipe,
                                List<ForecastTrace.Fold> audit) {
        double sum = 0;
        for (var fold : folds) {
            double local = 0;
            try {
                var model = fit(fold.x,fold.y,recipe);
                for (int i : fold.validation) {
                    double d = model.applyAsDouble(x[i]) - y[i];
                    sum += d*d;
                    local += d*d;
                }
            } catch (ArithmeticException ex) {
                local = Double.POSITIVE_INFINITY;
                sum = local;
            }
            if (audit != null) audit.add(new ForecastTrace.Fold(
                    Arrays.stream(fold.validation).boxed().toList(),local));
        }
        return Double.isFinite(sum) ? sum : Double.POSITIVE_INFINITY;
    }

    static Score utility(double[][] x, double[] y, ScientificFormula body) {
        var folds = folds(x,y);
        double baseline = error(folds,x,y,new Recipe(1,null));
        double loss = error(folds,x,y,new Recipe(1,body));
        double gain = baseline > 0 && Double.isFinite(baseline) ? Math.max(-1,1-loss/baseline) : 0;
        return new Score(gain, body.boundedOperationCount()*Math.min(24,3*x[0].length)*y.length);
    }

    static List<Recipe> menu(List<TransferLibrary.Family> families) {
        var recipes = new ArrayList<Recipe>();
        for (int degree = 0; degree <= 2; degree++) recipes.add(new Recipe(degree,null));
        for (var f : families) recipes.add(new Recipe(1,f.body()));
        return List.copyOf(recipes);
    }

    static ScientificFormula choose(double[][] x, double[] y, List<TransferLibrary.Family> families) {
        return select(x,y,families,null);
    }

    static ForecastTrace trace(double[][] x, double[] y, List<TransferLibrary.Family> families) {
        var entries = new ArrayList<ForecastTrace.Candidate>();
        var model = select(x,y,families,entries);
        int selected = IntStream.range(0,entries.size())
                .filter(i -> entries.get(i).decision() == ForecastTrace.Decision.SELECTED).findFirst().orElseThrow();
        return new ForecastTrace(model,selected,entries);
    }

    private static ScientificFormula select(double[][] x, double[] y, List<TransferLibrary.Family> families,
                                             List<ForecastTrace.Candidate> audit) {
        check(x,y);
        var folds = folds(x,y);
        var recipes = menu(families);
        int best = 0;
        var losses = new double[recipes.size()];
        var details = new ArrayList<List<ForecastTrace.Fold>>();
        for (int i = 0; i < recipes.size(); i++) {
            var log = audit == null ? null : new ArrayList<ForecastTrace.Fold>();
            losses[i] = error(folds,x,y,recipes.get(i),log);
            if (audit != null) details.add(log);
            if (losses[i] < losses[best]) best = i;
        }
        if (audit != null) for (int i = 0; i < recipes.size(); i++) {
            var r = recipes.get(i);
            String name = r.body == null ? List.of("mean","linear-ridge","quadratic-ridge").get(r.degree)
                    : TransferLibrary.declaration(r.body);
            var reason = i == best ? ForecastTrace.Decision.SELECTED :
                    folds.isEmpty() ? ForecastTrace.Decision.NO_VALIDATION_GROUPS :
                    !Double.isFinite(losses[i]) ? ForecastTrace.Decision.NUMERIC_FAILURE :
                    losses[i] == losses[best] ? ForecastTrace.Decision.TIE_ORDER : ForecastTrace.Decision.HIGHER_ERROR;
            audit.add(new ForecastTrace.Candidate(name,losses[i],details.get(i),reason));
        }
        return fit(x,y,recipes.get(best));
    }
}
