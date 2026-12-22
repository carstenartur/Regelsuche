package de.regelsuche.math.algorithms.scientific;

import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExtrapolationGuardTest {
    private static RankedEquation entry(String name,DoubleUnaryOperator f,double loss) {
        var model=new EquationModel("test",name,1,0,row->f.applyAsDouble(row[0]));
        return new RankedEquation(model,loss,loss,loss);
    }

    private static ExtrapolationGuard guard(RankedEquation winner,RankedEquation... others) {
        return ExtrapolationGuard.choose(winner,List.of(others),
                new double[][]{{.25},{.5},{.75},{1.0}},new double[]{1,2,4,8});
    }

    @Test void domainRiskKeepsAccurateInteriorPredictions() {
        var root=entry("root",Math::sqrt,0);
        var linear=entry("line",t->2*t,1e-14);
        var g=guard(root,linear);
        assertEquals(ExtrapolationGuard.Risk.DOMAIN,g.originalRisk());
        assertSame(linear.model(),g.selected());
        assertEquals(.5,g.forecast(new double[]{.25}).value());
        var outside=g.forecast(new double[]{-1});
        assertEquals(-2,outside.value());
        assertEquals(ExtrapolationGuard.Source.ALTERNATIVE,outside.source());
        assertEquals(ExtrapolationGuard.Risk.DOMAIN,outside.reason());
    }

    @Test void refusesPoorAlternativeAndLabelsMedian() {
        var g=guard(entry("root",Math::sqrt,0),entry("bad",t->0,1));
        assertFalse(g.resolved());
        assertTrue(g.predict(new double[]{-1}).value().isEmpty());
        var fallback=g.forecast(new double[]{-1});
        assertEquals(3,fallback.value());
        assertEquals(ExtrapolationGuard.Source.TRAINING_MEDIAN,fallback.source());
    }

    @Test void growthWithoutOverflowIsFlagged() {
        var g=guard(entry("steep",t->Math.exp(14*(t-1)),0));
        assertEquals(ExtrapolationGuard.Risk.GROWTH,g.originalRisk());
        assertEquals(ExtrapolationGuard.Risk.GROWTH,g.forecast(new double[]{3}).reason());
        assertEquals(ExtrapolationGuard.Source.ORIGINAL,g.forecast(new double[]{1}).source());
        var retained=g.finiteForecast(new double[]{3});
        assertEquals(ExtrapolationGuard.Source.ORIGINAL,retained.source());
        assertEquals(ExtrapolationGuard.Risk.GROWTH,retained.reason());
        assertEquals(Math.exp(28),retained.value());
    }

    @Test void guardChecksUnprobedPointsToo() {
        var g=guard(entry("pole",t->1/(t-2.125),0),entry("constant",t->1,1e-15));
        assertEquals(ExtrapolationGuard.Risk.CLEAR,g.originalRisk());
        assertEquals(ExtrapolationGuard.Source.ALTERNATIVE,g.forecast(new double[]{2.125}).source());
    }

    @Test void integerPowersStayOnGrid() {
        var winner=entry("parity",t->Math.pow(-1,t),0);
        var g=ExtrapolationGuard.choose(winner,List.of(winner),new double[][]{{1},{2},{3}},new double[]{-1,1,-1});
        assertEquals(ExtrapolationGuard.Risk.CLEAR,g.originalRisk());
        assertThrows(IllegalArgumentException.class,()->g.forecast(new double[]{Double.NaN}));
        assertThrows(IllegalArgumentException.class,()->g.forecast(new double[]{1,2}));
    }

    @Test void constantAxisAndNoCompetitor() {
        var winner=entry("constant",t->1,0);
        var g=ExtrapolationGuard.choose(winner,List.of(winner),new double[][]{{1},{1}},new double[]{1,1});
        assertEquals(0,g.probes());
        assertSame(winner.model(),g.selected());
        assertEquals(1,g.forecast(new double[]{4}).value());
    }
}
