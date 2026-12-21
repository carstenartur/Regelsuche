package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class JointBlockCandidatesTest {
    private static EquationCandidateContext data(int seed,int mode) {
        var random=new Random(seed);
        var x=new double[92][4];
        for (var r:x) Arrays.setAll(r,j->.28+random.nextDouble());
        var y=Arrays.stream(x).mapToDouble(r->{
            double a=.23+.38*Math.sin(r[2])-.27*Math.log(r[0]);
            double b=1+.44*Math.cos(r[1])+.18*Math.sqrt(r[3]);
            return switch(mode) {
                case 0 -> a/b;
                case 1 -> a*b;
                case 2 -> Math.tanh(a/b);
                default -> a*b+.04*Math.sin(r[2])*Math.sqrt(r[3]);
            };
        }).toArray();
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static JointBlockCandidates trained() {
        var rule=new JointBlockCandidates().learn(data(10,0),data(11,0)).orElseThrow();
        return new JointBlockCandidates(Map.of("a",rule,"b",rule));
    }

    @Test void refitsBothBlocksWithAndWithoutOuterLink() {
        var provider=trained();
        for (int mode=0;mode<3;mode++) {
            var c=data(19,mode);
            var f=provider.propose(c).getFirst();
            assertTrue(ScientificFormulaFit.fit(f,c.measurements(),c.targets(),c.budget()).model().isPresent());
            var check=data(23,mode);
            var rows=check.measurements();
            var y=check.targets();
            for (int i=0;i<rows.length;i++) assertEquals(y[i],f.applyAsDouble(rows[i]),1e-8);
        }
    }

    @Test void rejectsNonseparableProductAndMismatchedSource() {
        assertTrue(trained().propose(data(100,3)).isEmpty());
        assertTrue(new JointBlockCandidates().learn(data(10,0),data(11,1)).isEmpty());
    }

    @Test void preservesValidationWinnerAndSeparateFamiliesDespiteCrowding() {
        var ranked=new java.util.ArrayList<RankedEquation>();
        for (int i=0;i<40;i++) {
            var m=new EquationModel("a","x"+i,1,ScientificFormula.input(0));
            ranked.add(new RankedEquation(m,.02,.02,.02));
        }
        var best=new RankedEquation(new EquationModel("b","z",1,ScientificFormula.input(0)),.001,.001,.1);
        ranked.add(best);
        var view=FamilyShortlist.select(ranked.getFirst(),ranked);
        assertEquals(12,view.entries().size());
        assertEquals(2,view.eligibleFamilies());
        assertSame(best,view.selected());
        assertSame(ranked.getFirst(),view.entries().getFirst());
        assertEquals(41,ranked.size());
        assertThrows(UnsupportedOperationException.class,()->view.entries().clear());
    }

    @Test void scalesQuotasAndProtectsAccurateIncumbent() {
        var ranked=new java.util.ArrayList<RankedEquation>();
        for (int i=0;i<60;i++) {
            var m=new EquationModel("a"+i,"x"+i,1,ScientificFormula.input(0));
            ranked.add(new RankedEquation(m,1e-26/(i+1),0,.1));
        }
        var view=FamilyShortlist.select(ranked.getFirst(),ranked);
        assertEquals(32,view.entries().size());
        assertSame(ranked.getFirst(),view.selected());
    }

    @Test void givesOnlyTheRequestedPrefixToLearnedRules() {
        var provider=trained().withGenerationLimit(120_000);
        var g=provider.generate(data(52,0),2_000_000);
        assertEquals(1,g.proposals().size());
        assertTrue(g.evidence().orElseThrow().consumedUnits()<=120_000);
        assertEquals(2_000_000L,g.evidence().orElseThrow().assignedUnits());
        assertThrows(IllegalArgumentException.class,()->provider.withGenerationLimit(-1));
        assertTrue(provider.withGenerationLimit(0).propose(data(52,0)).isEmpty());
    }

    @Test void refusesShortSamplesAndObeysGrants() {
        var p=new JointBlockCandidates();
        assertTrue(p.propose(new EquationCandidateContext(new double[8][1],new double[8],List.of(),
                EquationCandidateBudget.standard())).isEmpty());
        for (long limit:new long[]{0,5,1111}) {
            var g=p.generate(data(1,0),limit);
            assertTrue(g.proposals().isEmpty());
            assertTrue(g.evidence().orElseThrow().consumedUnits()<=limit);
        }
        var e=p.generate(data(1,0),10000,EquationSearchDeadline.afterMillis(0)).evidence().orElseThrow();
        assertEquals("CANCELLED",e.status());
        assertEquals(0,e.consumedUnits());
    }
}
