package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ParameterDiscoveryTest {
    private static final String HEADER = "search test : Search := by\nbudget 10000\n";
    private final double[][] x = {{-1},{0},{1},{2}};

    @Test void typedDefinitionsAreLexicallyScopedAndCompose() {
        var flow = SearchFlow.parse(HEADER + """
                let k : Real := 9
                def scale (k v : Real) : Real := k * v
                def shifted (v b : Real) : Real := scale(2, v) + b
                offer shifted(x0, k)
                """);
        var f = flow.bindings().getFirst().formula();
        for (var row : x) assertEquals(2 * row[0] + 9, f.applyAsDouble(row));
        var restricted = flow.withOperators(Set.of(FormulaOperator.ADD));
        assertEquals(1, restricted.fit(x, new double[]{7,9,11,13}).entries().size());
    }

    @Test void invalidProgramsCannotCaptureOrRecurse() {
        for (var body : List.of("def bad (a : Real) : Real := bad(a)",
                "def bad (a : Real) : Real := x0 + a",
                "let z : Real := 1\ndef bad (a : Real) : Real := z + a",
                "def bad (v v : Real) : Real := v",
                "def sin (v : Real) : Real := v",
                "def bad (a : Real) : Real := a\noffer bad(1, 2)",
                "def bad (a : Real) : Real := a\ndef bad (z : Real) : Real := z",
                "run abstract 500\nrun partition 500")) {
            assertThrows(IllegalArgumentException.class, () -> SearchFlow.parse(HEADER + body + "\noffer x0"), body);
        }
    }

    @Test void repeatedTemplatesAreChargedOnceAndRestoreTheExactTree() {
        String sum = IntStream.rangeClosed(1, 15).mapToObj(i -> "sin(x0 + " + i + ")").collect(Collectors.joining(" + "));
        String program = HEADER + "offer " + sum;
        var plain = SearchFlow.parse(program);
        var f = plain.bindings().getFirst().formula();
        double[] y = java.util.Arrays.stream(x).mapToDouble(f::applyAsDouble).toArray();
        var trace = new SearchTrace();
        var plan = SearchFlow.parse(program + "\nrun abstract 5000");
        var result = trace.run(() -> plan.fit(x,y));
        var factored = result.bestKnown().orElseThrow().formula();
        assertEquals(2, result.entries().size());
        assertEquals(2, trace.decisions().size());
        assertTrue(trace.events().stream().anyMatch(e -> e.reason().equals("SAVED_SYMBOLS") && e.score() > 0));
        assertTrue(factored.searchSource().contains("def f0 "));
        assertTrue(factored.searchSource().length() < f.searchSource().length());
        assertEquals(f.boundedOperationCount(), factored.boundedOperationCount());
        assertEquals(f.directOperationCount(), factored.directOperationCount());
        assertEquals(factored.searchSource(), plan.fit(x,y).bestKnown().orElseThrow().formula().searchSource());
        var replay = SearchFlow.parse(factored.searchSource()).bindings().getFirst().formula();
        assertEquals(f.tree(), replay.tree());
        for (double v : new double[]{-0.0,Double.MIN_VALUE,17,1e100})
            assertEquals(Double.doubleToRawLongBits(f.applyAsDouble(new double[]{v})),
                    Double.doubleToRawLongBits(replay.applyAsDouble(new double[]{v})));
    }

    @Test void rejectSavingsThatOnlyRemoveIntermediateNames() {
        // Seven sign/subtraction sites save seven symbols after inlining.
        // The name, two parameters and the four body symbols cost exactly seven.
        String sum = IntStream.rangeClosed(1, 7).mapToObj(i -> "sign(x0 - " + i + ")").collect(Collectors.joining(" + "));
        var formula = SearchFlow.parse(HEADER + "offer " + sum).bindings().getFirst().formula();
        assertNull(ParameterDiscovery.discover(formula, EquationSearchDeadline.unlimited()));
    }

    @Test void exactDuplicatesRemainSharedAndSmallWinnersStayUnchanged() {
        var flow = SearchFlow.parse(HEADER + """
                let z : Real := sin(x0 + 1)
                offer z + z
                run abstract 1000
                """);
        var f = flow.bindings().getFirst().formula();
        var y = java.util.Arrays.stream(x).mapToDouble(f::applyAsDouble).toArray();
        assertEquals(3, f.directOperationCount());
        assertEquals(f.searchSource(), flow.fit(x,y).bestKnown().orElseThrow().formula().searchSource());
        assertNull(ParameterDiscovery.discover(f, EquationSearchDeadline.afterMillis(0)));
    }
}
