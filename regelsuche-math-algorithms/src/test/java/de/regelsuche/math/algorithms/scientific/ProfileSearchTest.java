package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ScientificFormula.*;

class ProfileSearchTest {
    private final double[][] x=new double[96][1];
    private final double[] y=new double[96],prior=new double[96];
    private final ProfileSearch search=new ProfileSearch();

    private ProfileSearch.Proposal fit(ScientificFormula target,ScientificFormula seed) {
        var random=new Random(7475);
        for(int i=0;i<x.length;i++){
            x[i][0]=random.nextDouble(-2,3);
            y[i]=target.applyAsDouble(x[i])+.008*random.nextGaussian();
            prior[i]=seed.applyAsDouble(x[i]);
        }
        return search.search(x,y,prior,12,List.of(seed),EquationSearchDeadline.unlimited());
    }
    @Test void shared(){
        var v=literal(1.83782);
        var q=fit(v.multiply(input(0)).add(v),literal(1.81).multiply(input(0)).add(literal(1.86)));
        assertNotNull(q);
        assertTrue(q.diagnostics().profiles()>0);
        assertEquals(1.83782,q.formula().applyAsDouble(new double[]{0}),.02);
    }
    @Test void circle(){
        var u=input(0);
        var q=fit(literal(.6).multiply(u.cos()).add(literal(.8).multiply(u.sin())),
                literal(.62).multiply(u.cos()).add(literal(.78).multiply(u.sin())));
        assertNotNull(q);
        assertEquals(1,Math.hypot(q.formula().applyAsDouble(new double[]{0}),
                q.formula().applyAsDouble(new double[]{Math.PI/2})),1e-8);
    }
    @Test void cancelledOrExact(){
        for(int i=0;i<y.length;i++)y[i]=x[i][0]=i*.13;
        assertNull(search.search(x,y,prior,10,List.of(),EquationSearchDeadline.afterMillis(0)));
        assertNull(search.search(x,y,y,10,List.of(),EquationSearchDeadline.unlimited()));
    }
}
