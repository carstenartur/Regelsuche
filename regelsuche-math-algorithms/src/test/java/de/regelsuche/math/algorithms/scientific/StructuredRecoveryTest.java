package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Random;
import java.util.function.DoubleBinaryOperator;
import org.junit.jupiter.api.Test;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;
import static org.junit.jupiter.api.Assertions.*;

class StructuredRecoveryTest {
    private static EquationCandidateContext data(DoubleBinaryOperator law,List<ScientificFormula> seeds) {
        var random=new Random(442);
        double[][] x=new double[48][2];
        double[] y=new double[x.length];
        for (int i=0;i<x.length;i++) {
            x[i][0]=random.nextDouble(.2,.8);
            x[i][1]=random.nextDouble(.2,.8);
            y[i]=law.applyAsDouble(x[i][0],x[i][1]);
        }
        return new EquationCandidateContext(x,y,seeds,EquationCandidateBudget.standard());
    }

    private static ScientificFormula recover(DoubleBinaryOperator law,String source,ScientificFormula... seeds) {
        var stage=new StructuredRecovery(data(law,List.of(seeds)),6_000_000,EquationSearchDeadline.unlimited());
        var f=stage.search();
        assertNotNull(f);
        assertEquals(source,stage.source(),f.expression());
        assertTrue(stage.spent()<=6_000_000);
        for (double[] point:new double[][]{{.91,.1},{.12,.91},{.37,.54}})
            assertEquals(law.applyAsDouble(point[0],point[1]),f.applyAsDouble(point),1e-10);
        return f;
    }

    @Test void recursiveSumOfThreeGeneratedTerms() {
        recover((x,y)->Math.sin(x)+Math.cos(y)+Math.log(x),"recursive");
    }

    @Test void fourBranches() {
        recover((x,y)->x+y+Math.sin(x)+Math.cos(y),"recursive");
    }

    @Test void jointNestedRational() {
        recover((x,y)->Math.exp((1.5+2*x)/(1+3*y)),"joint");
    }

    @Test void jointOnNonlinearCoordinates() {
        recover((x,y)->(.125+2*Math.log(x))/(1+Math.sqrt(y)),"joint");
    }

    @Test void positiveAndNegativeSignCertificates() {
        var x=input(0);
        var y=input(1);
        var seed=x.abs().log().add(y.log().abs());
        var f=recover((a,b)->Math.log(a)-Math.log(b),"domain",seed);
        assertFalse(f.expression().contains("abs("));
    }

    @Test void unknownSignIsNotGuessed() {
        var seed=input(0).subtract(input(1)).abs().add(input(0).abs());
        var f=recover((a,b)->Math.abs(a-b)+a,"domain",seed);
        assertTrue(f.expression().contains("abs("));
    }

    @Test void rejectsPoleInsideFittingBox() {
        var stage=new StructuredRecovery(data((x,y)->(1+x)/(1-2*y),List.of()),
                6_000_000,EquationSearchDeadline.unlimited());
        assertNull(stage.search());
    }

    @Test void doesNotTrustFingerprintsOrFitSubset() {
        var initial=data((x,y)->(1.5+2*x)/(1+3*y),List.of());
        double[] y=initial.targets();
        y[y.length-1]+=1;
        var corrupted=new EquationCandidateContext(initial.measurements(),y,List.of(),initial.budget());
        assertNull(new StructuredRecovery(corrupted,6_000_000,EquationSearchDeadline.unlimited()).search());
    }

    @Test void smallBudgetAndCancellation() {
        var context=data((x,y)->x+y,List.of());
        for (int limit:new int[]{0,99,1500,20000}) {
            var stage=new StructuredRecovery(context,limit,EquationSearchDeadline.unlimited());
            assertNull(stage.search());
            assertTrue(stage.spent()<=limit);
        }
        var stop=EquationSearchDeadline.unlimited();
        stop.cancel();
        var stage=new StructuredRecovery(context,6_000_000,stop);
        assertNull(stage.search());
        assertEquals(0,stage.spent());
    }

    @Test void rejectsHiddenExponentialSummand() {
        var x=input(0);
        var y=input(1);
        var hidden=x.exp().subtract(y.sqrt()).multiply(x.multiply(y));
        assertFalse(ResolvedTerms.visible(hidden.tree(),new double[][]{{-720,1},{-650,.5}},cost->true));
        assertTrue(ResolvedTerms.visible(hidden.tree(),new double[][]{{-720,1},{-.5,.2}},cost->true));
        assertFalse(ResolvedTerms.visible(hidden.tree(),new double[][]{{-.5,.2}},cost->false));
    }

    @Test void rejectsPersistentOneSidedError() {
        var f=input(0);
        double[][] x={{2},{3},{4}};
        double d=1e-14;
        assertFalse(ResolvedTerms.balanced(f,x,new double[]{2+d,3+d,4+d},cost->true));
        assertTrue(ResolvedTerms.balanced(f,x,new double[]{2+d,3-d,4+d},cost->true));
        assertTrue(ResolvedTerms.balanced(f,x,new double[]{2+d,3,4+d},cost->true));
    }
}
