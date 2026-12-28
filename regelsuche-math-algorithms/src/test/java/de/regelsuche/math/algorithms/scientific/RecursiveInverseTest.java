package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecursiveInverseTest {
    private static EquationCandidateContext data(DoubleUnaryOperator transform, boolean corrupt) {
        var random=new Random(271226);
        double[][] x=new double[48][2];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            x[i][0]=random.nextDouble(-.45,-.08);
            x[i][1]=random.nextDouble(-.35,.04);
            y[i]=transform.applyAsDouble(x[i][0]+x[i][1]);
        }
        if (corrupt) y[y.length-1]+=.1;
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static ScientificFormula search(EquationCandidateContext context,int depth) {
        var stage=new SparseEnvelope(context,20_000_000,EquationSearchDeadline.unlimited());
        var result=stage.inverse(depth);
        assertTrue(stage.spent()<=20_000_000);
        return result;
    }

    @Test void nestedSineNeedsTwoLevels() {
        var context=data(t->Math.sin(Math.exp(t)),false);
        assertNull(search(context,1));
        var found=search(context,2);
        assertNotNull(found);
        assertEquals(Math.sin(Math.exp(.3)),found.applyAsDouble(new double[]{.1,.2}),1e-12);
    }

    @Test void threeLevelsReconstructInReverseOrder() {
        var context=data(t->1/Math.sin(Math.exp(t)),false);
        assertNull(search(context,2));
        var found=search(context,3);
        assertNotNull(found);
        assertEquals(1/Math.sin(Math.exp(.3)),found.applyAsDouble(new double[]{.1,.2}),1e-12);
    }

    @Test void rejectsFalseMatchOnLastObservation() {
        assertNull(search(data(t->Math.sin(Math.exp(t)),true),3));
    }

    @Test void rejectsUncertainOffsetsAndSignAssumptions() {
        assertNull(search(data(t->Math.exp(t+.333333),false),3));
        var context=data(Math::exp,false);
        var x=context.measurements();
        var y=context.targets();
        for (int i=0;i<y.length;i++) y[i]=Math.log(Math.sqrt(-x[i][0]));
        var signed=new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
        var candidate=search(signed,3);
        if (candidate!=null) assertFalse(candidate.expression().contains("abs("));
    }

    @Test void boundsAndCancellation() {
        var context=data(Math::exp,false);
        var deadline=EquationSearchDeadline.unlimited();
        var stage=new SparseEnvelope(context,0,deadline);
        assertNull(stage.inverse(3));
        assertEquals(0,stage.spent());
        assertThrows(IllegalArgumentException.class,()->stage.inverse(4));
        assertThrows(IllegalArgumentException.class,()->stage.inverse(0));
        deadline.cancel();
        var stopped=new SparseEnvelope(context,20_000_000,deadline);
        assertNull(stopped.inverse(3));
        assertEquals(0,stopped.spent());
    }
}
