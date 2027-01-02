package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.literal;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class TailSelectionTest {
    private final ScientificFormula x=ScientificFormula.input(0);
    private final double[][] data={{0},{1},{2},{3},{4},{5}};
    private final double[] y={1,1,1,1,1,1};

    @Test void limitsAreNotValuesOfTheOriginalFunction() {
        for (var f:List.of(x.divide(x),x.sin().divide(x),x.exp().subtract(literal(1)).divide(x))) {
            assertEquals(RealFormulaEvaluation.Status.DOMAIN,RealFormulaEvaluation.evaluate(f,data[0]).status());
            assertEquals(1,ConditionedFormula.extension(f,data[0]).orElseThrow());
            assertTrue(ConditionedFormula.extension(f,data[1]).isEmpty());
        }
        assertTrue(ConditionedFormula.extension(literal(1).divide(x),data[0]).isEmpty());
        assertTrue(ConditionedFormula.extension(x.abs().divide(x),data[0]).isEmpty());
        assertTrue(ConditionedFormula.extension(ScientificFormula.input(1).divide(x),new double[]{0,0}).isEmpty());
    }

    @Test void negativeExponentGivesOneSidedZeroLimit() {
        var inv=literal(1).divide(x.sqrt());
        var f=x.exp().multiply(literal(5).add(x.sqrt()).add(literal(-2).multiply(inv)).exp());
        assertEquals(0,ConditionedFormula.extension(f,data[0]).orElseThrow());
        assertTrue(ConditionedFormula.extension(f,new double[]{-1}).isEmpty());
        assertTrue(ConditionedFormula.extension(literal(2).multiply(inv).exp(),data[0]).isEmpty());
    }

    @Test void realIdentitiesLeaveDenominatorHolesIntact() {
        assertTrue(ConditionedFormula.alternative(x.divide(x),1).isEmpty());
        var f=x.exp().divide(x.subtract(literal(1)).exp());
        assertEquals(Math.E,ConditionedFormula.alternative(f,1).orElseThrow().applyAsDouble(new double[]{1000}),1e-14);
        var g=ConditionedFormula.alternative(x.divide(x).exp().log(),1).orElseThrow();
        assertTrue(Double.isNaN(g.applyAsDouble(data[0])));
        assertEquals(1e200,ConditionedFormula.alternative(x.multiply(x).sqrt(),1).orElseThrow()
                .applyAsDouble(new double[]{-1e200}));
        assertEquals(0,ConditionedFormula.alternative(x.exp().pow(literal(-1)),1).orElseThrow()
                .applyAsDouble(new double[]{900}));
    }

    private EquationModel model(ScientificFormula f) {
        return new EquationModel("test",f.expression(),f.boundedOperationCount()+1,f);
    }

    @Test void diagnosesGrowthAndHonorsConstraints() {
        var p=TailSelection.characterize(model(x.multiply(literal(10)).exp()),data,y,r->true);
        assertTrue(p.doublingOrder()>10);
        assertTrue(p.peak()>1e6);
        assertTrue(TailSelection.characterize(model(x.sqrt()),data,y,r->true).invalid()>0);
        assertEquals(0,TailSelection.characterize(model(x.sqrt()),data,y,r->r[0]>=0).invalid());
    }

    @Test void favorsSimpleComparableModelsAndRespectsBudget() {
        var m=model(x.sqrt());
        var a=model(literal(1));
        var b=model(x.sin().cos().sin().cos());
        var rank=List.of(new RankedEquation(m,1,1,1),new RankedEquation(b,1,1,1),
                new RankedEquation(a,1,1,1));
        var old=new DomainSelection(m,m,DomainSelection.Warning.NONFINITE,3,1);
        assertSame(a,TailSelection.choose(old,rank,data,y,r->true).selected());
        var used=new DomainSelection(m,m,DomainSelection.Warning.NONFINITE,99999,1);
        assertSame(m,TailSelection.choose(used,rank,data,y,r->true).selected());
        var match=new DomainSelection(m,m,DomainSelection.Warning.TRAINING_MATCH,3,1);
        assertSame(m,TailSelection.choose(match,rank,data,y,r->true).selected());
    }

    @Test void acceptsShorterEquivalentFormulaOnlyOnObservedAgreement() {
        var m=model(x.multiply(x).sqrt());
        var old=new DomainSelection(m,m,DomainSelection.Warning.TRAINING_MATCH,10,1);
        var result=TailSelection.choose(old,List.of(),data,y,r->true);
        assertEquals(TailSelection.Reason.REWRITE,result.warning());
        assertEquals(1e200,result.selected().predict(new double[]{1e200}));
    }

    @Test void certifiesOrdersAtBothEndsAndAbstainsOnCancellation() {
        var f=x.pow(literal(3)).subtract(x).divide(x.multiply(x).add(literal(1)));
        assertEquals(new AsymptoticOrder(1,1),AsymptoticOrder.analyze(f,0,true).orElseThrow());
        assertEquals(new AsymptoticOrder(1,-1),AsymptoticOrder.analyze(f,0,false).orElseThrow());
        assertEquals(new AsymptoticOrder(-2,1),AsymptoticOrder.analyze(x.pow(literal(-2)),0,false).orElseThrow());
        assertTrue(AsymptoticOrder.analyze(x.subtract(x),0,true).isEmpty());
        assertTrue(AsymptoticOrder.analyze(x.sqrt(),0,false).isEmpty());
        assertTrue(AsymptoticOrder.analyze(x.sin(),0,true).isEmpty());
        assertTrue(AsymptoticOrder.analyze(x,1,true).isEmpty());
    }
}
