package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ExtrapolationAuditTest {
    private static ExtrapolationAudit.Report compare(double nmse) {
        var a=new EquationModel("a","x",1,ScientificFormula.input(0));
        var b=new EquationModel("b","perturbed",5,v -> v[0]+.001*Math.pow(v[0],8));
        var first=new RankedEquation(a,nmse,nmse,nmse);
        var second=new RankedEquation(b,.001,.001,.001);
        var result=new EquationSearchResult(1,48,8,8,List.of(first,second),Optional.empty(),Optional.of(first),
                List.of(),List.of(),List.of(),Optional.empty(),List.of());
        double[][] x=new double[64][1];
        Arrays.setAll(x,i -> new double[]{1.*i/63});
        return ExtrapolationAudit.assess(result,x,Arrays.stream(x).mapToDouble(v -> v[0]).toArray());
    }

    @Test void detectsExtrapolationDisagreementAndReplaysThreeWindows() {
        var report=compare(.001);
        assertEquals(2,report.alternatives().size());
        assertEquals(3,report.alternatives().getFirst().refits());
        assertTrue(report.maxSeparation()>.5);
        assertTrue(report.discriminatingPoint().getFirst()>1);
        assertEquals("a",report.windows().family());
        assertEquals("a",report.combined().family());
        assertThrows(UnsupportedOperationException.class,() -> report.discriminatingPoint().clear());
    }

    @Test void protectsAccurateLaws() {
        var report=compare(0);
        assertEquals("a",report.combined().family());
        assertEquals(1,report.alternatives().size());
        assertTrue(report.discriminatingPoint().isEmpty());
    }

    @Test void countsDomainFailurePoleWarningAndPlateauSeparately() {
        var m=new EquationModel("a","x",1,ScientificFormula.input(0));
        var stats=ExtrapolationAudit.profile(m,0,0,0,new double[]{0,9,-11,Double.NaN,1,1,1,1},1,0);
        assertEquals(1,stats.invalid());
        assertEquals(1,stats.possiblePoles());
        assertEquals(1,stats.plateaus());
    }
}
