package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubtreeJoinTest {
    private static EquationCandidateContext data(DoubleBinaryOperator law,boolean corrupt) {
        var random=new Random(4291);
        double[][] x=new double[48][2];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            x[i][0]=random.nextDouble(.1,.8);
            x[i][1]=random.nextDouble(.2,.7);
            y[i]=law.applyAsDouble(x[i][0],x[i][1]);
        }
        if (corrupt) y[y.length-1]+=1;
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static ScientificFormula search(EquationCandidateContext context) {
        var stage=new SubtreeJoin(context,3_000_000,EquationSearchDeadline.unlimited());
        var result=stage.search();
        assertTrue(stage.spent()<=3_000_000);
        return result;
    }

    private static void recovers(DoubleBinaryOperator law) {
        var found=search(data(law,false));
        assertNotNull(found);
        for (var point:new double[][]{{.94,.18},{.22,1.04},{.81,.91}})
            assertEquals(law.applyAsDouble(point[0],point[1]),found.applyAsDouble(point),1e-10);
    }

    @Test void bothSidesOfARatio() {
        recovers((a,b)->(Math.sin(a)+b)/(a+Math.exp(b)));
    }

    @Test void inverseAndRatio() {
        recovers((a,b)->Math.sqrt((a+Math.cos(b))/(b+Math.sqrt(a))));
    }

    @Test void nestedSubtrees() {
        recovers((a,b)->Math.exp(a-b)+Math.sin(a*b));
    }

    @Test void signatureAloneDoesNotSuffice() {
        assertNull(search(data((a,b)->(a+b)/(a-b),true)));
    }

    @Test void leavesFractionalMonomialsToPowerSearch() {
        assertNull(search(data((a,b)->Math.pow(a,.75)/Math.sqrt(b),false)));
    }

    @Test void leavesIntegerTargetsToExactSearch() {
        assertNull(search(data((a,b)->Math.rint(100*a)+Math.rint(50*b),false)));
    }

    @Test void rejectsOverflowProneExponentialProductInsideLog() {
        var law=search(data((a,b)->Math.log(Math.exp(Math.sin(a))*(a+b)),false));
        if (law!=null) assertFalse(law.expression().contains("exp("));
    }

    @Test void respectsCancellationAndSmallBudgets() {
        var context=data((a,b)->a+b,false);
        for (int cap:new int[]{0,1,100,1000,10000}) {
            var stage=new SubtreeJoin(context,cap,EquationSearchDeadline.unlimited());
            assertNull(stage.search());
            assertTrue(stage.spent()<=cap);
        }
        var stop=EquationSearchDeadline.unlimited();
        stop.cancel();
        var stage=new SubtreeJoin(context,3_000_000,stop);
        assertNull(stage.search());
        assertEquals(0,stage.spent());
    }
}
