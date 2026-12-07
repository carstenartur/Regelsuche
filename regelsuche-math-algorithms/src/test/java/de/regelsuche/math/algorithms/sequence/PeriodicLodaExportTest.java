package de.regelsuche.math.algorithms.sequence;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PeriodicLodaExportTest {
    @Test void reducesRepeatingTablesAndRecognizesAnAffineProjectionWithNontrivialScale() {
        var cycle = List.of(-9, 3, -1, -5, -9, 3, -1, -5).stream().map(BigInteger::valueOf).toList();
        assertEquals("#offset -17\nsub $0,-17\nmul $0,3\nmod $0,4\nmul $0,4\nadd $0,-9\n",
                PeriodicLodaExport.encode(-17, cycle).orElseThrow());
        assertEquals("#offset 3\nmov $0,-9\n", PeriodicLodaExport.encode(3, List.of(cycle.getFirst())).orElseThrow());
    }

    @Test void rejectsAnAffinePatternThatDoesNotCloseAtTheCycleBoundary() {
        var cycle = List.of(2, 3, 0, 1, 2, 3).stream().map(BigInteger::valueOf).toList();
        // 2+i modulo 4 has this prefix, but produces 0 instead of 2 at the wraparound.
        var code = PeriodicLodaExport.encode(0, cycle).orElseThrow();
        assertTrue(code.contains("pow"), code);
        assertTrue(code.startsWith("#offset 0\nmod $0,6\n"), code);
    }

    @Test void keepsTheOriginalExporterForAperiodicPolynomialsAndOverBudgetTables() {
        var growing = IntStream.range(0, 40).mapToObj(i -> BigInteger.valueOf(i % 2 == 0 ? i / 2 : -i / 2)).toList();
        var wideCycle = List.of(BigInteger.ZERO, BigInteger.ONE.shiftLeft(220), BigInteger.TWO, BigInteger.TEN,
                BigInteger.valueOf(5), BigInteger.valueOf(7));
        assertTrue(PeriodicLodaExport.encode(0, wideCycle).isEmpty());
        var wide = IntStream.range(0, 40).mapToObj(i -> wideCycle.get(i % wideCycle.size())).toList();
        for (var terms : List.of(growing, wide)) {
            var models = models(terms);
            assertFalse(models.isEmpty());
            for (var model : models) assertTrue(model.lodaProgram().orElseThrow().contains("lpb"));
        }

        var altered = new ArrayList<>(wide);
        altered.set(37, altered.get(37).add(BigInteger.ONE));
        assertTrue(models(altered).isEmpty());
        assertTrue(PeriodicLodaExport.encode(0, List.of(BigInteger.ONE.shiftLeft(256))).isEmpty());
    }

    private static List<SequenceGenerators.Model> models(List<BigInteger> terms) {
        return SequenceGenerators.discover(0, terms, SequenceGenerators.Limits.standard())
                .attempts().stream().filter(a -> a.family() == SequenceGenerators.Family.INTERLEAVED)
                .flatMap(a -> a.models().stream()).toList();
    }
}
