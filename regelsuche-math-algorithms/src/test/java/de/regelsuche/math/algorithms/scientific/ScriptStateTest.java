package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ScriptStateTest {
    private static final String HEADER = "search state : Search := by\nbudget 30000\n";
    private final double[][] x = IntStream.range(0, 40).mapToObj(i -> new double[]{i - 20}).toArray(double[][]::new);
    private final double[] y = Arrays.stream(x).mapToDouble(a -> a[0] * a[0] + Math.sin(a[0])).toArray();

    @Test void resumeWithEditedSuffixAndRetainAllPreviousValues() throws IOException {
        var prefix = HEADER + """
                let a := polynomial data 5000
                let f := best a
                let p := predict data f
                let r := residuals data f
                let error := rmse data f
                watch f
                breakpoint
                """;
        var first = SearchScript.parse(prefix + "return f");
        var session = first.debug(x, y);
        session.runUntil(Set.of());
        byte[] bytes = session.save();
        var second = SearchScript.parse(prefix + """
                let b := partition r 5000
                let g := best b
                let sum := add f g
                return sum
                """);
        var restored = SearchSession.restore(second, bytes);
        assertEquals(session.remainingNanos(), restored.remainingNanos());
        assertEquals(session.names(), restored.names());
        assertSame(((FormulaLeaders) restored.inspect("a")).bestKnown().orElseThrow().formula(), restored.inspect("f"));
        for (String name : new String[]{"p","r","data"})
            assertArrayEquals((double[]) session.inspect(name), (double[]) restored.inspect(name));
        assertEquals(session.inspect("error"), restored.inspect("error"));
        assertArrayEquals(bytes, restored.save());
        var trace = new SearchTrace();
        var model = trace.run(restored::finish);
        assertFalse(trace.events().stream().anyMatch(e -> e.stage().equals("flow/POLYNOMIAL")));
        var reference = session.checkpoint().resume(second).finish();
        assertArrayEquals(Arrays.stream(x).mapToDouble(reference).toArray(), Arrays.stream(x).mapToDouble(model).toArray());
    }

    @Test void partitionAndSharedBranchSurviveCompressionAcrossSessions() throws IOException {
        var script = SearchScript.parse(HEADER + """
                let a := partition data 5000
                let b := share a 5000
                breakpoint
                let c := merge b 5000
                let d := local c 5000
                let e := union b d
                let winner := best e
                return winner
                """);
        var before = script.debug(x, y);
        before.runUntil(Set.of());
        var after = SearchSession.restore(script, before.save());
        var expected = before.finish();
        var actual = after.finish();
        assertEquals(expected.searchSource(), actual.searchSource());
        assertEquals(expected.directOperationCount(), actual.directOperationCount());
        assertEquals(((FormulaLeaders) before.inspect("e")).entries().size(), ((FormulaLeaders) after.inspect("e")).entries().size());
    }

    @Test void rejectCorruptionAndChangesToBudgetOrPrefix() throws IOException {
        String source = HEADER + "let a := structure data 4000\nlet f := best a\nreturn f";
        var script = SearchScript.parse(source);
        var session = script.debug(x, y);
        session.step();
        byte[] saved = session.save();
        for (String changed : new String[]{source.replace("30000", "40000"),source.replace("4000", "8000")})
            assertThrows(IOException.class, () -> SearchSession.restore(SearchScript.parse(changed), saved));
        assertThrows(IOException.class, () -> SearchSession.restore(script, Arrays.copyOf(saved, saved.length - 1)));
        saved[21] ^= 1;
        assertThrows(IOException.class, () -> SearchSession.restore(script, saved));
    }

    @Test void adaptiveContinuationRetainsBases() throws IOException {
        var script = SearchScript.parse(HEADER + """
                let a := adaptive data 5000
                breakpoint
                let b := refit a 5000
                let f := best b
                return f
                """);
        var session = script.debug(x, y);
        session.runUntil(Set.of());
        var restored = SearchSession.restore(script, session.save());
        assertEquals(session.finish().expression(), restored.finish().expression());
    }
    @Test void lowerOnlyStrictChainsWithoutObservableIntermediateSteps() {
        String body = HEADER + "let a := structure data 4000\nlet b := partition a 5000\nlet f := best b\nreturn f";
        var script = SearchScript.parse(body);
        var flow = script.asFlow().orElseThrow();
        assertEquals(SearchFlow.parse("fit all 30000\nstructure 4000\npartition 5000"), flow);
        assertArrayEquals(Arrays.stream(x).mapToDouble(flow.fit(x,y).bestKnown().orElseThrow().formula()).toArray(),
                Arrays.stream(x).mapToDouble(script.fit(x,y)).toArray());
        for (String text : new String[]{body.replace("partition", "structure"), body.replace("partition a", "partition data"),
                body.replace("best b", "best a"), body.replace("best", "simplest"), body.replace("return", "watch b\nreturn"),
                body.replace("structure", "abstract"), body.replace("let f", "breakpoint\nlet f")})
            assertTrue(SearchScript.parse(text).asFlow().isEmpty());
    }

    @Test void savingAfterCompositionPreservesPartialSharingAndArchiveIdentity() throws IOException {
        var script = SearchScript.parse(HEADER + """
                let base := polynomial data 5000
                let f := best base
                let r := residuals data f
                let extra := partition r 5000
                let g := best extra
                let candidate := add f g
                let scored := offer data candidate
                breakpoint
                let pool := union base scored
                let winner := best pool
                return winner
                """);
        var a = script.debug(x, y);
        a.runUntil(Set.of());
        var b = SearchSession.restore(script, a.save());
        assertEquals(a.names(), a.checkpoint().resume(script).names());
        assertSame(b.inspect("candidate"), ((FormulaLeaders)b.inspect("scored")).entries().getFirst().formula());
        assertEquals(((ScientificFormula)a.inspect("candidate")).directOperationCount(),
                ((ScientificFormula)b.inspect("candidate")).directOperationCount());
        assertEquals(a.finish().searchSource(), b.finish().searchSource());
    }
}
