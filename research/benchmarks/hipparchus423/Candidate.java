package study;

import de.regelsuche.math.algorithms.series.TaylorPlan;
import org.hipparchus.analysis.differentiation.*;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
public class Candidate {
    private TaylorPlan plan;
    private TaylorPlan.Workspace workspace;
    private int[] columns;
    private double[] factorial;

    void initialize(DSFactory factory) {
        DSCompiler compiler = factory.getCompiler();
        plan = new TaylorPlan(compiler.getFreeParameters(), compiler.getOrder());
        workspace = plan.workspace();
        columns = new int[plan.size()];
        factorial = new double[plan.size()];
        for (int c = 0; c < columns.length; c++) {
            int[] p = plan.exponents(c);
            columns[c] = compiler.getPartialDerivativeIndex(p);
            factorial[c] = 1;
            for (int exponent : p) {
                for (int k = 2; k <= exponent; k++) {
                    factorial[c] *= k;
                }
            }
        }
    }

    @Benchmark
    public TaylorMap series(Reference data) {
        TaylorMap map = data.input;
        DSFactory factory = map.getFunction(0).getFactory();
        if (plan == null) {
            initialize(factory);
        }
        int n = map.getFreeParameters();
        double[][] coefficients = new double[n][columns.length];
        double[] point = new double[n];
        for (int i = 0; i < n; i++) {
            double[] raw = map.getFunction(i).getAllDerivatives();
            point[i] = raw[0];
            for (int c = 1; c < columns.length; c++) {
                coefficients[i][c] = raw[columns[c]] / factorial[c];
            }
        }
        double[][] inverse = workspace.invert(coefficients);
        DerivativeStructure[] functions = new DerivativeStructure[n];
        double[] origin = map.getPoint();
        for (int i = 0; i < n; i++) {
            double[] raw = new double[columns.length];
            raw[0] = origin[i];
            for (int c = 1; c < columns.length; c++) {
                raw[columns[c]] = inverse[i][c] * factorial[c];
            }
            functions[i] = factory.build(raw);
        }
        return new TaylorMap(point, functions);
    }
}
