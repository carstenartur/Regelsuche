package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.ToDoubleFunction;
import org.junit.jupiter.api.Test;

class SparseEnvelopeTest {
    private static EquationCandidateContext data(ToDoubleFunction<double[]> f) {
        var random=new Random(986531);
        double[][] x=new double[48][2];
        double[] y=new double[x.length];
        for (int i=0;i<y.length;i++) {
            x[i][0]=random.nextDouble(2,7);
            x[i][1]=random.nextDouble(35,51);
            y[i]=f.applyAsDouble(x[i]);
        }
        return new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
    }

    private static ScientificFormula find(EquationCandidateContext c,long grant) {
        var gen=new SparseEnvelope(c,grant,EquationSearchDeadline.unlimited());
        var result=gen.search();
        assertTrue(gen.spent()<=grant && gen.spent()>=0);
        return result;
    }

    @Test void learnsShiftedTermsAndChecksUnseenRows() {
        var f=find(data(r->2.75+Math.sin(r[0])-r[1]),1_666_666);
        assertNotNull(f);
        assertEquals(2.75+Math.sin(9)-64,f.applyAsDouble(new double[]{9,64}),1e-10);
    }

    @Test void resolvesDampedValuesWithoutTreatingThemAsZero() {
        var f=find(data(r->Math.exp(-r[1])*(3.125+r[0]+r[1])),1_666_666);
        assertNotNull(f);
        assertEquals(Math.exp(-2)*(3.125+9+2),f.applyAsDouble(new double[]{9,2}),1e-10);
    }

    @Test void discoversNestedPowersAtAnotherBase() {
        double[][] x=new double[24][1];
        double[] y=new double[24];
        for (int i=0;i<24;i++) {
            double t=x[i][0]=i%4;
            y[i]=Math.pow(3,Math.pow(3,t)-t);
        }
        var c=new EquationCandidateContext(x,y,List.of(),EquationCandidateBudget.standard());
        var f=find(c,50000);
        assertNotNull(f);
        assertEquals(Math.pow(3,77),f.applyAsDouble(new double[]{4}));
    }

    @Test void doesNotInferStructureFromConstantsOrFourPointAgreement() {
        assertNull(find(data(r->-1),500000));
        var c=data(r->r[0]+r[1]);
        var y=c.targets();
        y[47]+=1;
        assertNull(find(new EquationCandidateContext(c.measurements(),y,List.of(),c.budget()),500000));
    }

    @Test void debitsTheSharedGrantAndHonorsCancellation() {
        var c=data(r->r[0]+r[1]);
        assertNull(find(c,1));
        var stopped=new SparseEnvelope(c,1_000_000,EquationSearchDeadline.afterMillis(0));
        assertNull(stopped.search());
        assertEquals(0,stopped.spent());
        for (long units:new long[]{0,99,500_000,20_000_000}) {
            var p=AdaptivePortfolio.sparse(new JointBlockCandidates(),Map.of());
            var evidence=p.generate(c,units).evidence().orElseThrow();
            assertTrue(evidence.consumedUnits()<=units);
            assertTrue(evidence.counters().get("joint")<=units/4);
            assertTrue(evidence.counters().get("joint")>=p.sparseWork());
            assertEquals(evidence.consumedUnits(),List.of("grammar","joint","recursive","deep","sharedWork",
                    "profileWork","linkedWork","fmWork","inverseWork","signalWork","joinWork").stream()
                    .mapToLong(k->evidence.counters().getOrDefault(k,0L)).sum());
            assertTrue(evidence.consumedUnits()>=p.sparseWork());
        }
    }

    @Test void learnsWeightedPowersInDampedCoordinates() {
        var f=find(data(r->Math.exp(-r[1])*Math.sqrt(r[1])*(1.75-.25*r[1]*r[1])/r[0]),2_500_000);
        assertNotNull(f);
        assertEquals(Math.exp(-4)*2*(1.75-4)/8,f.applyAsDouble(new double[]{8,4}),1e-10);
    }
}
