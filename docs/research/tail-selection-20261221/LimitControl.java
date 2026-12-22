import de.regelsuche.math.algorithms.scientific.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

/** Isolated post-run check on the prior oeis_2436 model. Never used for ranking. */
public class LimitControl {
    public static void main(String[] args) throws Exception {
        var x=input(1);
        var f=x.exp().multiply(literal(23.773431384417677)
                .add(literal(-4.00464981100624).multiply(x.sqrt()))
                .add(literal(-25.544418945822738).multiply(literal(1).divide(x.sqrt()))).exp());
        var test=Matrix.read("independent/3bc1f087f5c86999df3b1027.external");
        int limits=0,misses=0;
        for (int i=0;i<test.y().length;i++) {
            double[] row=test.x()[i];
            var result=RealFormulaEvaluation.evaluate(f,row);
            double value;
            if (result.status()==RealFormulaEvaluation.Status.DOMAIN) {
                value=ConditionedFormula.extension(f,row).orElseThrow();
                if (row[1]!=0 || value!=0) throw new AssertionError();
                limits++;
            } else value=result.value().orElseThrow();
            if (!(Math.abs(value-test.y()[i])<=1e-8+1e-6*Math.abs(test.y()[i]))) misses++;
        }
        System.out.println(f.expression());
        System.out.println("limits="+limits+" misses="+misses+" rows="+test.y().length);
    }
}
