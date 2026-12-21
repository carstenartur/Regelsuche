package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class AdaptivePortfolioTest {
    private static EquationCandidateContext data(int seed) {
        var random=new Random(seed);
        double[][] x=new double[80][2];
        double[] y=new double[x.length];
        for (int i=0;i<y.length;i++) {
            double u=x[i][0]=random.nextDouble(-2,2);
            double v=x[i][1]=random.nextDouble(-2,2);
            y[i]=.7+1.3*Math.sin(u)-.8*Math.cos(v);
        }
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static AdaptivePortfolio portfolio() {
        return new AdaptivePortfolio(new JointBlockCandidates(),Map.of());
    }

    @Test void learnsOnlyVerifiedProductions() {
        var fit=data(1);
        var check=data(2);
        var rule=ResidualBlocks.learn(fit,check).orElseThrow();
        assertEquals(new ResidualBlocks.Rule(ResidualBlocks.Op.SIN,ResidualBlocks.Op.COS),rule);
        var wrong=check.targets();
        wrong[0]+=1;
        assertTrue(ResidualBlocks.learn(fit,new EquationCandidateContext(check.measurements(),wrong,
                List.of(),check.budget())).isEmpty());
    }

    @Test void conservesGrantsAndRejectsReuse() {
        var c=data(3);
        for (long units:new long[]{0,1,1999,400000,20000000}) {
            var p=portfolio();
            var g=p.generate(c,units);
            var e=g.evidence().orElseThrow();
            var counts=e.counters();
            assertTrue(counts.get("grammar")<=units/20);
            assertTrue(counts.get("joint")<=units/4);
            assertTrue(counts.get("recursive")<=units*35/100);
            assertTrue(counts.get("deep")<=units/4);
            assertEquals(e.consumedUnits(),counts.get("grammar")+counts.get("joint")
                    +counts.get("recursive")+counts.get("deep"));
            assertThrows(IllegalArgumentException.class,()->p.generate(c,units));
        }
    }

    @Test void transfersOnlyUnusedPrefixWork() {
        var c=data(6);
        long units=20_000_000;
        var evidence=new AdaptivePortfolio(new JointBlockCandidates(),Map.of(),true)
                .generate(c,units).evidence().orElseThrow();
        var counts=evidence.counters();
        assertEquals(6_000_000-counts.get("grammar")-counts.get("joint"),counts.get("slack"));
        assertTrue(counts.get("recursive")<=7_000_000+counts.get("slack"));
        assertTrue(evidence.consumedUnits()<=18_000_000);
    }

    @Test void preservesOnlyConsistentAndMeteredOriginals() {
        var c=data(11);
        var p=new AdaptivePortfolio(new JointBlockCandidates(),Map.of(),true,true);
        var budget=c.budget();
        var work=new FormulaSearchWork(budget);
        var x=c.measurements();
        var y=c.targets();
        var formula=ScientificFormula.literal(.7)
                .add(ScientificFormula.literal(1.3).multiply(ScientificFormula.input(0).sin()))
                .add(ScientificFormula.literal(-.8).multiply(ScientificFormula.input(1).cos()));
        assertTrue(p.original(formula,x,y,budget,work).isPresent());
        assertEquals((long)x.length*FormulaTreeOps.nodes(formula.tree()),work.evaluations());
        assertEquals(budget.maxCandidates()-1,work.remaining().maxCandidates());
        y[0]+=1;
        assertTrue(p.original(formula,x,y,budget,work).isEmpty());
        assertEquals(budget.maxCandidates()-1,work.remaining().maxCandidates());
        assertTrue(portfolio().original(formula,x,c.targets(),budget,work).isEmpty());
    }

    @Test void expiredDeadlineDoesNoGenerationWork() {
        var g=portfolio().generate(data(7),20000000,EquationSearchDeadline.afterMillis(0));
        assertTrue(g.proposals().isEmpty());
        assertEquals(0,g.evidence().orElseThrow().consumedUnits());
    }

    @Test void validatesBeforePopulationTrimmingAndReconstructsJointSlopes() {
        var c=data(8);
        var x=c.measurements();
        var y=c.targets();
        for (int i=0;i<y.length;i++) y[i]=.8+.7*Math.sin(1.37*x[i][0])+.9*Math.cos(.82*x[i][1]);
        var p=portfolio();
        var budget=new EquationCandidateBudget(768,63,12,12,20,20_000_000,1,6,4721);
        var result=ScientificEquationSearch.discoverWithOptions(x,y,EquationSearchOptions.standard(),
                List.of(p),budget);
        var view=FamilyShortlist.from(result);
        var paths=p.paths(result,view);
        assertTrue(paths.stream().filter(t->t.rank()>0).count()>1);
        assertTrue(paths.stream().anyMatch(t->t.source().equals("residual") && t.selected() && t.retained()));
        for (var row:data(9).measurements()) {
            double expected=.8+.7*Math.sin(1.37*row[0])+.9*Math.cos(.82*row[1]);
            assertEquals(expected,view.selected().model().predict(row),1e-6);
        }
    }
}
