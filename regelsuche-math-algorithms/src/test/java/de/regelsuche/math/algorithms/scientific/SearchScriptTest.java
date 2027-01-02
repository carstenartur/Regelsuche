package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SearchScriptTest {
    private static final String HEADER = "search check : Search := by\nbudget 30000\n";
    private static final String PREFIX = HEADER + """
            let a := polynomial data 5000 # initial fit
            let f := best a
            let p := predict data f
            let r := residuals data f
            watch r
            breakpoint
            """;
    private final double[][] x = {{0}, {1}, {2}, {3}, {4}, {5}, {6}, {7}};
    private final double[] y = {1, 4, 9, 15, 25, 36, 49, 64};

    @Test void residualsAreIndependentAndRepeatedCallsUseTheirExplicitInputs() {
        var script = SearchScript.parse(PREFIX + """
                let b := polynomial r 5000
                let h := best b
                let sum := add f h
                let scored := offer data sum
                let both := union a scored
                let model := best both
                let e := rmse data model
                return model
                """);
        var session = script.debug(x, y);
        double[] expected = y.clone();
        y[0] = 999;
        x[0][0] = 999;
        var trace = new SearchTrace();
        trace.run(() -> { session.runUntil(Set.of()); return true; });
        assertTrue(trace.events().stream().anyMatch(e -> e.stage().equals("watch/r")));
        var predictions = (double[]) session.inspect("p");
        var residuals = (double[]) session.inspect("r");
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i] - predictions[i], residuals[i]);
        residuals[0] = Double.NaN;
        assertTrue(Double.isFinite(((double[]) session.inspect("r"))[0]));
        var model = session.finish();
        var pool = (FormulaLeaders) session.inspect("both");
        assertSame(model, pool.bestKnown().orElseThrow().formula());
        assertEquals(pool.bestKnown().orElseThrow().knownRmse(), session.inspect("e"));
        assertTrue(session.next().isEmpty());
        assertThrows(IllegalStateException.class, session::step);
    }

    @Test void resumeSharesPrefixButKeepsIndependentStateAndCannotResetBudget() {
        var plan = SearchScript.parse(PREFIX + "return f");
        var session = plan.debug(x, y);
        session.runUntil(Set.of(4));
        assertEquals(List.of("data", "a"), session.names());
        assertThrows(IllegalArgumentException.class, () -> session.inspect("f"));
        assertEquals(4, session.step().line());
        session.runUntil(Set.of());
        assertEquals(9, session.next().orElseThrow().line());
        var saved = session.checkpoint();
        var fork = saved.resume(SearchScript.parse(PREFIX + "let g := simplest a\nreturn g"));
        assertSame(session.inspect("a"), fork.inspect("a"));
        assertEquals(session.remainingNanos(), fork.remainingNanos());
        var trace = new SearchTrace();
        trace.run(fork::finish);
        assertTrue(trace.events().isEmpty());
        assertFalse(session.names().contains("g"));
        assertSame(session.inspect("f"), session.finish());
        for (String change : List.of(PREFIX.replace("30000", "40000"), PREFIX.replace("polynomial", "partition")))
            assertThrows(IllegalArgumentException.class, () -> saved.resume(SearchScript.parse(change + "return f")));
    }

    @Test void rejectInvalidProgramsBeforeSearch() {
        for (String text : List.of("watch missing", "let data := best data", "let b := refit a 5",
                "let b := bogus data 30", "let b := residuals p f", "let b := best f", "let b := polynomial f 4",
                "let b := add f", "let b := partition data 0", "let b := partition data 3600001",
                "let b := partition r 100\nlet c := union a b", "return a", "return f\nwatch f")) {
            var ex = assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(PREFIX + text + "\nreturn f"), text);
            assertTrue(ex.getMessage().contains("Line "), text);
        }
        assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(PREFIX));
        assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(PREFIX + "return f").debug(x, new double[0]));
    }

    @Test void inheritedAdaptiveBasisSurvivesAUnion() {
        var plan = SearchScript.parse(PREFIX + """
                let b := adaptive data 5000
                let c := union a b
                let d := refit c 5000
                let e := combine d 5000
                let g := best e
                return g
                """);
        assertTrue(Arrays.stream(x).mapToDouble(plan.fit(x, y)).allMatch(Double::isFinite));
    }

    @Test void editorSignaturesMatchExecutionAndExampleRuns() throws IOException {
        var root = Path.of("").toAbsolutePath();
        while (root != null && !Files.isDirectory(root.resolve("regelsuche-math-algorithms"))) root = root.getParent();
        assertNotNull(root);
        var directory = root.resolve("tools/search-language");
        var signatures = new HashMap<String, String>();
        for (String line : Files.readAllLines(directory.resolve("commands.tsv"))) {
            var cells = line.split("\t");
            assertNull(signatures.put(cells[0], cells[1] + " -> " + cells[2]));
        }
        assertEquals(SearchScript.commands(), signatures);
        var plan = SearchScript.parse(Files.readString(directory.resolve("residual.rsearch")));
        assertTrue(Double.isFinite(plan.fit(x, y).applyAsDouble(x[2])));
    }
}
