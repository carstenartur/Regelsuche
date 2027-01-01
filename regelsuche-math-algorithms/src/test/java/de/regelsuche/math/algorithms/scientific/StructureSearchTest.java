package de.regelsuche.math.algorithms.scientific;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StructureSearchTest {
    private final double[][] x=new double[20][2];
    private final double[] y=new double[20];
    StructureSearchTest() {
        for (int i=0;i<20;i++) { x[i][0]=1+i%4; x[i][1]=1+i/4; }
    }
    private StructureSearch.Proposal run(String text) {
        return StructureSearch.find(x,y,y,text,EquationSearchDeadline.unlimited());
    }
    @Test void rational() {
        for (int i=0;i<20;i++) y[i]=(x[i][0]+x[i][1])/3;
        assertEquals("constants",run("0.3333333333333333*(x0+x1)").stage());
    }
    @Test void composition() {
        for (int i=0;i<20;i++) y[i]=Math.exp(Math.sqrt(x[i][0]));
        assertEquals("composition",run("exp(sqrt(abs(x0)))").stage());
        x[0][0]=-1;
        assertNull(run("exp(sqrt(abs(x0)))"));
        x[0][0]=1;
    }
    @Test void jointSlope() {
        for (int i=0;i<20;i++) y[i]=3*Math.pow(2,x[i][0]*x[i][1]);
        var p=run("");
        assertEquals("derivative",p.stage());
        assertEquals(192,p.formula().applyAsDouble(new double[]{2,3}));
        y[19]++;
        assertNull(run(""));
    }
    @Test void nestedInverse() {
        for (int i=0;i<20;i++) y[i]=Math.log(3*Math.sqrt(x[i][0])+2);
        assertEquals("composition",run("log").stage());
    }
    @Test void preserveDecimal() {
        for (int i=0;i<20;i++) y[i]=.34*x[i][0];
        assertNull(run("0.34*x0"));
    }
    @Test void unsupportedAndCancelled() {
        for (int i=0;i<20;i++) y[i]=.15+i;
        assertNull(run("unknown(0.125)"));
        assertNull(StructureSearch.find(x,y,y,"",EquationSearchDeadline.afterMillis(0)));
    }

    private ScientificFormula parse(String text) {
        return StructureSearch.signedHint(x,y,text,EquationSearchDeadline.unlimited());
    }

    @Test void operatorPrecedenceAndAssociativity() {
        var row=new double[]{2,3};
        assertEquals(-512,parse("-x0 ** x1 ^ 2").applyAsDouble(row));
        assertEquals(0.25,parse("(-x0)^-2").applyAsDouble(row));
        assertEquals(1,parse("1.2e+1 / x1 / x0 - 2 + 1").applyAsDouble(row));
        assertEquals(2,parse("8 / x0 * x1 - 4 - 6").applyAsDouble(row));
    }

    @Test void invalidHintsFailClosed() {
        for (String text:new String[]{"", "x", "x2", "()", "cos(x0", "x0)", "x0+", "x1***2",
                "x0 x1", "sin x0", "tan(x0)", "1E-", "1.2.3", "Infinity", "NaN", "2e-11*x0"})
            assertNull(parse(text),text);
    }

    @Test void jointRoundingRequiresTwoAdjustmentsAndExactReplay() {
        for (int i=0;i<20;i++) y[i]=1.25*x[i][0]+2.5;
        var limit=EquationSearchDeadline.unlimited();
        String text="1.2500002*x0+2.5000002";
        assertNotNull(StructureSearch.jointHint(x,y,text,limit));
        assertNull(StructureSearch.jointHint(x,y,"1.25*x0+2.5000002",limit));
        y[19]++;
        assertNull(StructureSearch.jointHint(x,y,text,limit));
    }

    @Test void signedHintRemovesAbsOnlyForUniformSigns() {
        var axis=ScientificFormula.input(0);
        var minus=ScientificFormula.literal(-1);
        assertEquals(minus.multiply(minus.multiply(axis)).log().tree(),parse("log(Abs(-x0))").tree());
        x[0][0]=-1;
        assertEquals(axis.abs().sqrt().tree(),parse("sqrt(abs(x0))").tree());
    }
}
