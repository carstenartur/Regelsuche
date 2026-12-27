package study;

import java.util.Arrays;
import org.hipparchus.analysis.differentiation.*;

public final class Verify {
    private Verify() { }

    public static void main(String[] args) {
        for (String family : new String[]{"kepler", "dense"}) {
            Reference data = new Reference();
            data.family = family;
            data.order = 8;
            data.setup();
            TaylorMap candidate = new Candidate().series(data);
            TaylorMap reference = data.hipparchus();
            DSCompiler compiler = data.input.getFunction(0).getFactory().getCompiler();
            for (int j = 0; j < compiler.getSize(); j++) {
                int[] powers = compiler.getPartialDerivativeOrders(j);
                System.out.print(family + " " + powers[0] + " " + powers[1] + " " + powers[2]);
                for (TaylorMap map : Arrays.asList(data.input, reference, candidate)) {
                    for (int row = 0; row < 3; row++) {
                        System.out.print(" " + map.getFunction(row).getPartialDerivative(powers));
                    }
                }
                System.out.println();
            }
        }
    }
}
