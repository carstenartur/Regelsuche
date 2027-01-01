package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class FormulaErrorTest {
    private final ScientificFormula x = ScientificFormula.input(0);
    private final DoubleUnaryOperator scale = t -> t * 10;

    @Test void allConsumersScoreDisjointRowsInTheSameUnits() {
        var fit = new double[][]{{1}, {2}, {3}};
        var validation = new double[][]{{4}};
        var measured = new double[]{0};
        var domain = new GroupedFormulaSearch.Domain(new double[]{0}, new double[]{5});
        var book = new FormulaLeaders.Book(fit, new double[]{1, 2, 3}, domain, scale);
        var held = FormulaError.measure(x, validation, measured, scale);
        var entry = book.offer("model", x, held);
        var comparison = FinalistSelection.choose(x, ScientificFormula.literal(0), domain, fit,
                new double[]{10,20,30}, validation, measured, scale, EquationSearchDeadline.unlimited());
        var replay = book.snapshot().bestOn(new double[][]{{1},{2},{3},{4}}, new double[]{10,20,30,0}, scale);
        assertSame(entry, replay.orElseThrow().candidate());
        assertEquals(40, entry.validationRmse());
        assertEquals(20, entry.knownRmse());
        assertEquals(entry.knownRmse(), comparison.incumbent().pooledRmse());
        assertEquals(entry.knownRmse(), replay.orElseThrow().rmse());
    }

    @Test void internalValidationIsNotCountedTwiceAndInvalidCandidatesNeverEnterTheBook() {
        var book = new FormulaLeaders.Book(new double[][]{{-2},{2}}, new double[]{-2,2}, null, scale);
        var first = book.offer("internal", x, 7);
        assertEquals(0, first.knownRmse());
        assertNull(book.offer("invalid", x.log(), 0));
        assertNull(book.offer("invalidHeld", x, new FormulaError(Double.NaN, 1)));
        assertSame(first, book.snapshot().entries().getFirst());
        assertEquals(1, book.snapshot().entries().size());
    }
}
