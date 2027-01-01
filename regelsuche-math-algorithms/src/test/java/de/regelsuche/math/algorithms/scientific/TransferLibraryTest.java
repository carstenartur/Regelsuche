package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TransferLibraryTest {
    private static final String DEF = "def basis (x0 x1 x2 : Real) : Real := ((x0-x1)*x2)";
    private final double[][] x = IntStream.range(-8,9).mapToObj(i -> new double[]{i}).toArray(double[][]::new);
    private final double[] y = IntStream.range(-8,9).mapToDouble(i -> i*i).toArray();

    @Test void learnsAcrossTasksAndRefits() {
        var a = new TransferLibrary.Example("a",DEF,x,y);
        var b = new TransferLibrary.Example("b",DEF.replace("x1)*","(x1+x2))*"),x,y);
        var library = TransferLibrary.learn(List.of(a,b));
        assertEquals(1,library.families().size());
        assertEquals(2,library.families().getFirst().support());
        assertEquals(library.serialize(),TransferLibrary.parse(library.serialize()).serialize());
        assertThrows(IllegalArgumentException.class, () -> TransferLibrary.learn(List.of(a,a)));
        assertTrue(library.select(FormulaLanguage.unrestricted(),1).isEmpty());
        assertEquals(1,library.select(FormulaLanguage.unrestricted(),2).size());
        assertTrue(library.select(new FormulaLanguage(java.util.Set.of(),java.util.Set.of(),java.util.Set.of()),18).isEmpty());
        var flow = SearchFlow.parse("search test : Search := by\nbudget 10000\nrun transfer 5000");
        assertTrue(flow.fit(x,y,library).bestKnown().orElseThrow().stage().startsWith("transfer/"));
        assertEquals("mean",flow.fit(x,y).bestKnown().orElseThrow().stage());
    }

    @Test void rejectsInvalidMetadataAndData() {
        for (String line : List.of("2\tNaN\t1","1\t1\t1","3\t0.2\t0"))
            assertThrows(IllegalArgumentException.class, () -> TransferLibrary.parse("transfer-v1\n"+line+"\t"+DEF));
        assertThrows(IllegalArgumentException.class, () -> TransferLibrary.empty().predictModel(x,new double[1]));
        assertEquals(3,TransferLibrary.empty().predictModel(new double[][]{{0},{-0.0}},new double[]{2,4})
                .applyAsDouble(new double[]{4}));
    }

    @Test void observedIdentityHasNoExtrapolationGuarantee() {
        var v = ScientificFormula.input(0);
        var square = v.multiply(v);
        var reduced = ObservedRewrite.reduce(square,new double[][]{{0},{1}},() -> false);
        assertEquals(0,reduced.boundedOperationCount());
        assertEquals(2,reduced.applyAsDouble(new double[]{2}));
        assertSame(square,ObservedRewrite.reduce(square,x,() -> false));
        assertSame(square,ObservedRewrite.reduce(square,x,() -> true));
        assertSame(square,ObservedRewrite.reduce(square,new double[][]{{-0.0},{1}},() -> false));
    }
}
