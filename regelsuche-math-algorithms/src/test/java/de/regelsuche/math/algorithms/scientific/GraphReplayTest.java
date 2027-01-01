package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class GraphReplayTest {
    @Test void deepRepeatedInputsShareSlotsAndRoundTrip() {
        var s = new StringBuilder("search deep : Search := by\nbudget 10000\nlet a0 : Real := x0\n");
        for (int i=1;i<=2000;i++)
            s.append("let a").append(i).append(" : Real := a").append(i-1).append(" - a").append(i-1).append('\n');
        var plan = SearchFlow.parse(s.append("offer a2000").toString());
        var f = plan.bindings().getFirst().formula();
        assertEquals(2000,f.directOperationCount());
        assertEquals(java.math.BigInteger.ONE.shiftLeft(2000).subtract(java.math.BigInteger.ONE),f.exactOperationCount());
        assertThrows(ArithmeticException.class,f::operationCountLong);
        assertEquals(0,f.applyAsDouble(new double[]{1}));
        assertEquals(0,SearchFlow.parse(f.searchSource()).bindings().getFirst().formula().applyAsDouble(new double[]{2}));
        assertTrue(FormulaDomain.finiteOn(f,new double[]{-5},new double[]{5}));
        assertEquals(2000,ScientificFormula.fromPortableTree(f.tree(),1).directOperationCount());
    }
}
