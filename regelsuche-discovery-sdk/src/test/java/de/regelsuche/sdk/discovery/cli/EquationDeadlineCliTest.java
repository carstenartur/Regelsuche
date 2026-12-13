package de.regelsuche.sdk.discovery.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.scientific.EquationSearchConfiguration;
import de.regelsuche.math.algorithms.scientific.EquationSearchDeadline;
import de.regelsuche.math.algorithms.scientific.EquationSearchDiagnostics;
import de.regelsuche.math.algorithms.scientific.RepeatedEquationValidation;
import de.regelsuche.sdk.discovery.RegelsucheDiscovery;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.Test;

class EquationDeadlineCliTest {
    @Test void unlimitedCancellationIsExportedWithoutPretendingATimeLimitWasConfigured() {
        var x = inputs();
        var y = java.util.Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            Thread.currentThread().interrupt();
            EquationFitCli.fit(EquationFitCli.Settings.parse("--export-native", "true"), x, y, true, out);
            assertTrue(Thread.currentThread().isInterrupted());
        } finally { Thread.interrupted(); }
        var output = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("SEARCH_TERMINATION\tCANCELLED\n"));
        assertTrue(output.contains("FAMILY\tmean\n"));
        assertTrue(output.contains("NATIVE_STATUS\tavailable\n"));
        assertTrue(!output.contains("SEARCH_MILLIS\t"));
    }

    @Test void cliExportsTheValidatedFallbackAndExplicitTruncation() {
        var x = inputs();
        var y = java.util.Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
        var bytes = new ByteArrayOutputStream();
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            EquationFitCli.fit(EquationFitCli.Settings.parse("--profile", "translated", "--search-millis", "0",
                    "--provider", "bidirectional", "--export-native", "true"), x, y, true, out);
        }
        var fields = new LinkedHashMap<String, String>();
        bytes.toString(StandardCharsets.UTF_8).lines().forEach(line -> {
            var pair = line.split("\t", 2);
            assertEquals(null, fields.putIfAbsent(pair[0], pair[1]));
        });
        assertEquals("0", fields.get("SEARCH_MILLIS"));
        assertEquals("TIME_LIMIT", fields.get("SEARCH_TERMINATION"));
        assertEquals("mean", fields.get("FAMILY"));
        assertEquals("1", fields.get("CANDIDATES"));
        assertTrue(fields.containsKey("FORMULA"));
        assertTrue(fields.containsKey("NATIVE_PROGRAM"));
        assertEquals("ARCHIVE_FORMULA,NATIVE_PROGRAM,ORDERED_EXPRESSION,STRUCTURED_FORMULA", fields.get("MODEL_CAPABILITIES"));
    }

    @Test void oneDeadlineSurvivesAllSevenConfiguredValidationSearches() {
        var x = inputs();
        var y = java.util.Arrays.stream(x).mapToDouble(row -> 2 * row[0] + 3).toArray();
        var run = RegelsucheDiscovery.validateConfiguredEquations(x, y, EquationSearchConfiguration.standard(),
                RepeatedEquationValidation.Mode.LINEAR, EquationSearchDeadline.afterMillis(0));
        assertEquals(7, run.searches().size());
        for (var search : run.searches()) assertEquals(EquationSearchDiagnostics.Termination.TIME_LIMIT, search.termination());
        assertEquals(2 * x.length, run.validation().result().predictions());
        assertEquals("linear", run.validation().result().winner());
    }

    @Test void cliRejectsInvalidAndRepeatedAllowances() {
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--search-millis", "-1"));
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--search-millis", "3600001"));
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--search-millis", "1",
                "--search-millis", "2"));
    }

    private static double[][] inputs() {
        var x = new double[24][1];
        for (int i = 0; i < x.length; i++) x[i][0] = i - 12;
        return x;
    }
}
