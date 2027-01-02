package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ScriptEditorTest {
    private static final String HEADER = "search test : Search := by\nbudget 5000\n";
    private static final String BODY = HEADER + """
            let a := adaptive data 1000
            let f := best a
            let r := residuals data f
            let p := polynomial r 400
            let b := offer data f
            let m := union b a
            let h := refit m 500
            let ranked := sort h error
            """;

    private static List<String> names(String source) {
        return ScriptEditor.complete(source).stream().map(ScriptEditor.Proposal::name).toList();
    }

    @Test void diagnosticsAreTheActualCompilerFailures() {
        for (String line : List.of("let c := union p b", "let f := best b", "watch missing", "return a",
                "let c := refit ranked 500", "let c := partition r 3600001", "breakpoint f",
                "let c := inverse data f 0 -3 -3", "let c := sort a data", "plot f", "")) {
            var source = BODY + line;
            var failure = assertThrows(SearchScript.SyntaxException.class, () -> SearchScript.parse(source));
            var state = ScriptEditor.analyze(source);
            assertEquals(failure.getMessage(), state.diagnostic());
            assertEquals(failure.line - 1, state.errorLine());
            assertFalse(state.occurrences().isEmpty());
        }
        assertEquals(-1, ScriptEditor.analyze("  ").errorLine());
        assertEquals(0, ScriptEditor.analyze("garbage").errorLine());
        for (String old : List.of("fit all 1000\nexpand 500", HEADER + "run adaptive 1000", HEADER + "let x : Real := 7")) {
            assertTrue(ScriptEditor.analyze(old).legacy());
            assertTrue(ScriptEditor.format(old, " ").isEmpty());
            assertEquals(0, ScriptEditor.breakpoint(old, 0));
        }
    }

    @Test void commandsAndSuggestionsRespectTheScopeAtTheCursor() {
        var calls = ScriptEditor.complete(BODY + "let x := inv");
        assertEquals(SearchScript.commands(), calls.stream().collect(
                Collectors.toMap(ScriptEditor.Proposal::name, ScriptEditor.Proposal::detail)));
        assertTrue(calls.stream().allMatch(item -> item.snippet().startsWith(item.name() + " ")));
        assertTrue(calls.stream().anyMatch(item -> item.snippet().equals("inverse ${1:data} ${2:f} ${3:0} ${4:-1} ${5:1}")));
        assertEquals(List.of("a", "h", "m"), names(BODY + "let x := refit "));
        assertEquals(List.of("p"), names(BODY + "let x := union p "));
        assertEquals(List.of("data", "r"), names(BODY + "let x := predict "));
        assertEquals(List.of("error", "complexity"), names(BODY + "let x := sort p "));
        assertEquals(List.of("f"), names(BODY + "return "));
        assertEquals(List.of("a", "b", "h", "m", "p", "ranked"), names(BODY + "for f in "));
        for (String prefix : List.of("watch f # ", "let x := bogus ", "let x := best p ", "breakpoint ",
                "let x ", "watch missing\n", "return f\n", "let x := polynomial a ", "budget 5\n"))
            assertTrue(names(BODY + prefix).isEmpty(), prefix);
        assertEquals(List.of("search"), names(""));
        assertEquals(List.of("budget"), names(HEADER.split("budget")[0]));
        assertTrue(names("search x ").isEmpty());
        assertTrue(names(HEADER + "  ").containsAll(Set.of("for", "return", "let", "plot")));
    }

    @Test void localNamesCloseAtEndAndReferencesDoNotIncludeSortLiteralsOrComments() {
        String loop = BODY + "for error in ranked\nlet x := apply data error\n";
        assertEquals(List.of("data", "r", "x"), names(loop + "plot "));
        assertTrue(names(loop).contains("end"));
        assertFalse(names(loop).contains("return"));
        assertFalse(names(loop + "end\nwatch ").contains("x"));
        String source = loop + """
                let s := sort ranked error
                plot x # error
                end
                for error in p
                watch error
                end
                return f
                """;
        var state = ScriptEditor.analyze(source.replace("\n", "\r\n"));
        assertEquals(-1, state.errorLine());
        var tokens = state.occurrences();
        assertEquals(List.of(10, 10, 15, 15), tokens.stream().filter(t -> t.name().equals("error"))
                .map(ScriptEditor.Occurrence::definition).toList());
        assertEquals(List.of(3, 4, 6, 18), tokens.stream().filter(t -> t.definition() == 3)
                .map(ScriptEditor.Occurrence::line).toList());
        assertTrue(tokens.contains(new ScriptEditor.Occurrence(3, 9, "best", "Archive -> Formula", -2)));
        assertTrue(tokens.contains(new ScriptEditor.Occurrence(10, 13, "ranked", "Archive", 9)));
    }

    @Test void formattingAndBreakpointsRespectLoopsAndComments() {
        String source = "    search t : Search := by\nfor  f  in pool\n# test  \n plot    data # a   b\nend\nbreakpoint\nreturn f";
        var lines = List.of("search t : Search := by", "  for f in pool", "# test", "    plot data  # a   b",
                "  end", "  breakpoint", "  return f");
        assertEquals(lines, ScriptEditor.format(source, "  "));
        assertEquals(lines, ScriptEditor.format(String.join("\n", lines), "  "));
        assertEquals(4, ScriptEditor.breakpoint(source, 3));
        assertEquals(-6, ScriptEditor.breakpoint(source, 5));
        assertEquals(-6, ScriptEditor.breakpoint(source, 6));
        assertEquals(0, ScriptEditor.breakpoint(source, 7));
        assertEquals(0, ScriptEditor.breakpoint(source, 0));
    }
}
