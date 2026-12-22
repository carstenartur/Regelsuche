package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;
import static de.regelsuche.math.algorithms.scientific.ModulationLawSearch.*;
import org.junit.jupiter.api.Test;

class ModulationLawSearchTest {
    private static double[] fm(double rate) {
        var data=new double[512];
        for (int i=0;i<data.length;i++) {
            double t=i/128.;
            data[i]=Math.cos(2*Math.PI*24*t+3/rate*Math.sin(2*Math.PI*rate*t));
        }
        return data;
    }

    @Test void estimatesModulationOutsideObservedInterval() {
        var data=fm(1);
        var result=estimate(data,128,Method.BISECTION);
        assertEquals(512,result.trace().stream().mapToInt(Point::samples).sum());
        assertEquals(Family.PERIODIC,result.law().family());
        for (int i=0;i<32;i++) {
            double t=4+i/32.;
            assertEquals(Math.cos(2*Math.PI*t),result.law().modulation(t,24,3),.12);
        }
    }

    @Test void shortPhaseIntervalsResolveFastModulation() {
        var result=estimate(fm(2.5),128,Method.TWO_TONE_TREE);
        assertEquals(2,result.transforms());
        assertEquals(512,result.trace().stream().mapToInt(Point::samples).sum());
        assertTrue(result.trace().size()>16);
        assertEquals(27,result.law().frequency(4),.25);
    }

    @Test void emittedFormulasMatchThePhaseDerivative() {
        for (var method:Method.values()) {
            var law=estimate(fm(.75),128,method).law();
            double t=4.31,h=1e-6;
            assertEquals(law.frequency(t),law.formula().applyAsDouble(new double[]{t}),1e-10);
            assertEquals(law.frequency(t),(law.cycles(t+h)-law.cycles(t-h))/(2*h),1e-6);
            assertThrows(IllegalArgumentException.class,()->law.modulation(t,20,0));
        }
    }

    @Test void rejectsInvalidInputsAndFlatTraces() {
        assertThrows(IllegalArgumentException.class,()->estimate(new double[512],128,Method.COMBINED));
        assertThrows(IllegalArgumentException.class,()->estimate(new double[500],128,Method.BISECTION));
        assertThrows(IllegalArgumentException.class,()->estimate(fm(1),0,Method.ANALYTIC));
        var samples=fm(1);
        samples[50]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->estimate(samples,128,Method.PHASE_TREE));
    }
}
