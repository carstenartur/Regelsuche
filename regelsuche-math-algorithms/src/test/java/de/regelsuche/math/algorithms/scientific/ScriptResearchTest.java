package de.regelsuche.math.algorithms.scientific;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScriptResearchTest {
    private static final String HEADER = "search check : Search := by\nbudget 30000\n";
    private static final String CHECK = HEADER + """
            let a := polynomial data 5000
            let b := sort a error
            let pool := top b 1
            breakpoint
            let report := validate pool
            breakpoint
            """;
    private final double[][] x = {{0},{1},{2},{3},{4},{5},{6},{7}};
    private final double[] y = {1,3,5,7,9,11,13,15};
    private final double[] errors = {0.01,0.02,0.01,0.02,0.01,0.01,0.02,0.01};
    private final double[][] probes = {{8},{9}};
    private final double[] uncertainty = {.1,.2};

    private SearchSession debug(SearchScript program) {
        return program.debug(x,y,TransferLibrary.empty(), new SearchScript.Evidence(errors, probes, uncertainty));
    }

    @Test void confirmedOnlyAfterLockAndPreservesEvidenceAndReportInCheckpoints() throws IOException {
        var plan = SearchScript.parse(CHECK + "return report");
        assertThrows(IllegalArgumentException.class, () -> plan.debug(x,y));
        var s = debug(plan);
        errors[0] = -1;
        probes[0][0] = 0;
        uncertainty[1] = -1;
        s.runUntil(Set.of());
        s = SearchSession.restore(plan, s.save());
        s.runUntil(Set.of());
        var report = (FormulaValidation.Report) s.inspect("report");
        assertEquals(FormulaValidation.Status.ACCEPTED, report.status());
        assertEquals(1, report.audit().size());
        assertEquals(-1, report.audit().getFirst().firstViolation());
        var confirmed = report.confirm(new double[][]{{10}}, new double[]{21}, new double[]{.01}, EquationSearchDeadline.unlimited());
        assertSame(report, confirmed);
        var fork = SearchScript.parse(CHECK + "let f := accepted report\nreturn f");
        assertSame(report.formula().orElseThrow(), s.checkpoint().resume(fork).finish());
        var saved = s.save();
        assertEquals(21, SearchSession.restore(fork, saved).finish().applyAsDouble(new double[]{10}), .0001);
        assertThrows(IllegalStateException.class, s::finish);
        assertSame(report, s.run());
        assertTrue(s.result().isEmpty());
        assertEquals(s.output().orElseThrow(), report);
    }

    @Test void emptyAndInadmissiblePoolsNeverDefaultToTheirBestFormula() throws IOException {
        var prefix = CHECK.replace("top b 1", "filter b 0");
        y[7] = 14.125;
        var plan = SearchScript.parse(prefix + "return report");
        var s = debug(plan);
        s.runUntil(Set.of());
        s.runUntil(Set.of());
        var report = (FormulaValidation.Report) SearchSession.restore(plan, s.save()).run();
        assertEquals(FormulaValidation.Status.NO_FIT, report.status());
        assertTrue(report.formula().isEmpty());
        var require = SearchScript.parse(prefix + "let f := accepted report\nreturn f");
        assertThrows(IllegalArgumentException.class, () -> debug(require).run());
        assertThrows(IllegalArgumentException.class, () -> plan.debug(x, y, TransferLibrary.empty(),
                new SearchScript.Evidence(new double[1], probes, uncertainty)));
        String residuals = HEADER + "let a := polynomial data 50\nlet f := best a\nlet r := residuals data f\nlet b := offer r f\n";
        assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(residuals + "let d := validate b\nreturn d"));
        assertEquals(List.of("a"), ScriptEditor.complete(residuals + "let d := validate ").stream()
                .map(ScriptEditor.Proposal::name).toList());
    }

    @Test void exactSeriesNeedNoMeasurementTable() throws IOException {
        var plan = SearchScript.parse(HEADER + """
                let t := trees 12
                let g := graphs 12
                plot t
                breakpoint
                return g
                """);
        var s = plan.debug();
        s.runUntil(Set.of());
        assertEquals(List.of("t","g"), s.names());
        assertTrue(s.plot("t").contains("Index n"));
        var result = (SearchScript.Series) SearchSession.restore(plan, s.save()).run();
        assertEquals(new BigInteger("1745"), result.coefficients().getLast());
        assertEquals(s.run(), result);
        assertThrows(UnsupportedOperationException.class, result.coefficients()::clear);
        assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(HEADER + "let t := trees 257\nreturn t"));
        assertThrows(IllegalArgumentException.class, () -> SearchScript.parse(HEADER + "let t := graphs -1\nreturn t"));
        var edit = SearchScript.parse(HEADER + "let t := trees 12\nlet g := graphs 12\nplot t\nbreakpoint\nwatch data\nreturn g");
        assertThrows(IllegalArgumentException.class, () -> edit.debug());
    }

    @Test void measuredStockProfilesUseTheSharedModels() {
        for (String command : List.of("thermal","reservoir")) {
            double[][] rows = new double[8][3];
            double[] targets = new double[8];
            double a = 2, b = 1;
            for (int j = 0; j < targets.length; j++) {
                double flow = .25 * (a - (command.equals("thermal") ? b : 0));
                rows[j] = new double[]{a, b, j%3};
                a += .5*(j%3) - flow;
                b += flow - .125*b;
                targets[j] = b;
            }
            var plan = SearchScript.parse(HEADER + "let f := " + command + " data\nreturn f");
            assertArrayEquals(targets, Arrays.stream(rows).mapToDouble(plan.fit(rows, targets)).toArray(), 1e-10);
        }
    }
}
