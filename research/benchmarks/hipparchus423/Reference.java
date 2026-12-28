package study;

import java.util.Random;
import org.hipparchus.analysis.differentiation.*;
import org.hipparchus.linear.QRDecomposer;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
public class Reference {
    @Param({"kepler", "dense"})
    public String family;
    @Param({"8"})
    public int order;
    TaylorMap input;

    @Setup
    public void setup() {
        DSFactory factory = new DSFactory(3, order);
        DerivativeStructure x = factory.variable(0, 0);
        DerivativeStructure y = factory.variable(1, 0);
        DerivativeStructure z = factory.variable(2, 0);
        DerivativeStructure[] functions = {x, y, z};
        if (family.equals("kepler")) {
            double m = Math.PI / 2;
            double e = m;
            for (int i = 0; i < 10; i++) {
                e -= (e - 0.5 * Math.sin(e) - m) / (1 - 0.5 * Math.cos(e));
            }
            var angle = z.add(e);
            var residual = angle.subtract(angle.sin().multiply(y.add(0.5)))
                    .subtract(x.add(1).pow(-1.5).multiply(m));
            functions[2] = residual.subtract(residual.getValue());
        } else {
            Random random = new Random(423);
            for (int i = 0; i < 3; i++) {
                double[] raw = functions[i].getAllDerivatives();
                for (int j = 1; j < raw.length; j++) {
                    raw[j] += (random.nextDouble() - 0.5) * 0.25;
                }
                functions[i] = factory.build(raw);
            }
        }
        input = new TaylorMap(new double[3], functions);
    }

    @Benchmark
    public TaylorMap hipparchus() {
        return input.invert(new QRDecomposer(1e-14));
    }
}
