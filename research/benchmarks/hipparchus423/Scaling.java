package study;

import java.util.Random;
import org.hipparchus.analysis.differentiation.*;
import org.openjdk.jmh.annotations.*;

/** Paired dense maps on the same TaylorMap input, one plan per fork. */
@State(Scope.Thread)
public class Scaling {
    @Param({"1x8", "2x4", "2x7", "3x2", "3x4", "3x6", "4x4", "5x3", "6x2", "6x4"})
    public String shape;
    private final Reference fixture = new Reference();
    private final Candidate candidate = new Candidate();

    @Setup
    public void prepare() {
        String[] parts = shape.split("x");
        int n = Integer.parseInt(parts[0]);
        int order = Integer.parseInt(parts[1]);
        DSFactory factory = new DSFactory(n, order);
        DerivativeStructure[] rows = new DerivativeStructure[n];
        Random rng = new Random(423);
        for (int i = 0; i < n; i++) {
            double[] raw = factory.variable(i, 0).getAllDerivatives();
            for (int j = 1; j < raw.length; j++) {
                raw[j] += (rng.nextDouble() - 0.5) * 0.25;
            }
            rows[i] = factory.build(raw);
        }
        fixture.input = new TaylorMap(new double[n], rows);
    }

    @Benchmark public TaylorMap reference() { return fixture.hipparchus(); }
    @Benchmark public TaylorMap series() { return candidate.series(fixture); }

    public static void main(String[] args) throws ReflectiveOperationException {
        for (String shape : Scaling.class.getField("shape").getAnnotation(Param.class).value()) {
            Scaling s = new Scaling();
            s.shape = shape;
            s.prepare();
            TaylorMap a = s.reference();
            TaylorMap b = s.series();
            double max = 0;
            for (int i = 0; i < a.getNbFunctions(); i++) {
                double[] x = a.getFunction(i).getAllDerivatives();
                double[] y = b.getFunction(i).getAllDerivatives();
                for (int j = 0; j < x.length; j++) {
                    max = Math.max(max, Math.abs(x[j]-y[j]) / Math.max(1, Math.abs(x[j])));
                }
            }
            System.out.println(shape + " " + max);
            if (!(max < 1e-10)) {
                throw new AssertionError(shape);
            }
        }
    }
}
