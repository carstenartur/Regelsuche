package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScriptIterationTest {
    private static final String PREFIX = """
            search check : Search := by
            budget 30000
            let a := polynomial data 5000
            let f := best a
            """;
    private static final String LOOP = PREFIX + """
            let b := sort a error
            let c := top b 3
            for g in c
                let fitted := apply data g
                let back := inverse fitted g 0 0 7
                breakpoint
                plot back
                let residual := residuals fitted g
                watch residual
            end
            return f
            """;
    private final double[][] x = {{0}, {1}, {2}, {3}, {4}, {5}, {6}, {7}};
    private final double[] y = {1, 4, 9, 15, 25, 36, 49, 64};

    @Test void iterationResumesAtEveryInstructionAndNeverExportsLocalNames() throws IOException {
        var script = SearchScript.parse(LOOP);
        assertTrue(script.asFlow().isEmpty());
        var s = script.debug(x, y);
        int iterations = 0;
        while (s.next().isPresent()) {
            var code = s.next().orElseThrow();
            var restored = SearchSession.restore(script, s.save());
            assertEquals(s.names(), restored.names());
            assertEquals(s.remainingNanos(), restored.remainingNanos());
            assertEquals(s.iteration(), restored.iteration());
            s = restored;
            s.step();
            if (code.command().equals("breakpoint")) {
                var entries = ((FormulaLeaders)s.inspect("c")).entries();
                assertEquals(iterations, s.iteration());
                assertSame(entries.get(iterations++).formula(), s.inspect("g"));
                assertArrayEquals(new double[]{0,1,2,3,4,5,6,7}, (double[]) s.inspect("back"), 1e-8);
                assertTrue(s.plot("back").contains("Gemessene Eingabe"));
                assertTrue(s.plot("fitted").contains("Lücken 0 / 8"));
            }
            if (code.command().equals("end")) assertFalse(s.names().contains("g"));
        }
        assertEquals(3, iterations);
        assertEquals(List.of("data","a","f","b","c"), s.names());
        assertSame(s.result().orElseThrow(), s.inspect("f"));
    }

    @Test void previouslyExecutedRemainderIsPartOfTheCheckpoint() throws IOException {
        var plan = SearchScript.parse(LOOP);
        var s = plan.debug(x,y);
        s.runUntil(Set.of());
        s.runUntil(Set.of());
        assertEquals(1, s.iteration());
        var edit = SearchScript.parse(LOOP.replace("plot back", "plot fitted"));
        assertThrows(IllegalArgumentException.class, () -> s.checkpoint().resume(edit));
        var saved = s.save();
        assertThrows(IOException.class, () -> SearchSession.restore(edit, saved));
        var fork = s.checkpoint().resume(plan);
        assertSame(s.inspect("g"), fork.inspect("g"));
        assertSame(s.finish(), fork.finish());
    }

    @Test void emptyFilterIsIterableButHasNoWinnerAndViewsCannotReviveExcludedCandidates() throws IOException {
        var plan = SearchScript.parse(PREFIX + """
                let ordered := sort a complexity
                let none := filter ordered 0
                for item in none
                    breakpoint
                end
                let again := union none a
                let some := filter ordered 1
                let more := polynomial some 1000
                let candidate := best none
                return candidate
                """);
        var s = plan.debug(x, y);
        s.runUntil(Set.of(13));
        assertEquals("candidate", s.next().orElseThrow().target());
        assertTrue(((FormulaLeaders)s.inspect("none")).entries().isEmpty());
        assertSame(s.inspect("again"), s.inspect("a"));
        var sorted = ((FormulaLeaders)s.inspect("ordered")).entries();
        assertEquals(sorted.stream().sorted(FormulaLeaders.BY_SIZE).toList(), sorted);
        double min = Double.POSITIVE_INFINITY;
        for (var entry : sorted) {
            min = Math.min(min, entry.knownRmse());
            assertEquals(min, entry.runningMinimum());
        }
        assertThrows(IllegalArgumentException.class, SearchSession.restore(plan, s.save())::step);
        assertThrows(IllegalArgumentException.class, s::step);
    }

    @Test void inversionChecksBranchAndHoldsOtherFeaturesFixed() {
        var a = ScientificFormula.input(0);
        var b = ScientificFormula.input(1);
        var f = a.multiply(a).add(b);
        assertEquals(-2, ScriptInverse.root(f, new double[]{0,1}, 0, 5, -3, 0), 1e-10);
        assertEquals(2, ScriptInverse.root(f, new double[]{0,1}, 0, 5, 0, 3), 1e-10);
        assertEquals(0, ScriptInverse.root(f, new double[]{0,1}, 0, 1, 0, 3));
        assertEquals(3, ScriptInverse.root(f, new double[]{0,1}, 0, 10, 0, 3));
        assertTrue(Double.isNaN(ScriptInverse.root(f, new double[]{0,1}, 0, 5, -3, 3)));
        assertTrue(Double.isNaN(ScriptInverse.root(a.log(), new double[1], 0, 1, -3, 3)));
        assertTrue(Double.isNaN(ScriptInverse.root(ScientificFormula.literal(1).divide(a), new double[1], 0, 0, -1, 1)));
    }

    @Test void inverseGapsAreVisibleAndNeverUsedForFitting() {
        var s = SearchScript.parse(PREFIX + """
                let v := inverse data f 0 -0.01 0.01
                breakpoint
                let m := polynomial v 100
                return f
                """).debug(x, y);
        s.runUntil(Set.of());
        assertTrue(s.plot("v").contains("stroke-width='3'"));
        assertTrue(s.plot("data").contains("<svg"));
        assertThrows(IllegalArgumentException.class, () -> s.plot("a"));
        assertThrows(IllegalArgumentException.class, s::step);
        assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(PREFIX +
                "let v := inverse data f 2 0 1\nreturn f").fit(x,y));
    }

    @Test void rejectIllTypedStatementsAndInvalidScopes() {
        for (var statement : List.of("plot f", "for g in a", "for g in a\nreturn g\nend", "for g in a\nend\nwatch g",
                "for f in a\nend", "for b in f\nend", "for g in a\nfor h in a\nend\nend", "end",
                "let b := sort a random", "let b := top a 0", "let b := filter a -1", "let b := filter a NaN",
                "let b := inverse data f -1 0 1", "let b := inverse data f 0 1 -1", "let b := inverse data f 0 1 z",
                "let b := apply data f\nlet c := offer b f\nlet d := union c a",
                "let b := adaptive data 100\nlet c := top b 5\nlet d := refit c 5"))
            assertThrows(SearchScript.SyntaxException.class, () -> SearchScript.parse(PREFIX + statement + "\nreturn f"));
    }
}
