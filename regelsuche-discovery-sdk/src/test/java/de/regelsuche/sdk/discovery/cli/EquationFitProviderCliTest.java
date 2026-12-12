package de.regelsuche.sdk.discovery.cli;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.discovery.scientific.EquationProviderConfiguration;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class EquationFitProviderCliTest {
    @Test void explicitlySelectsTheBidirectionalProvider() {
        assertDoesNotThrow(() -> EquationFitCli.Settings.parse("--provider", "bidirectional"));
    }

    @Test void explicitlySelectsEachBoundedCapabilityAndThePortfolio() {
        for (String provider : new String[]{"projected-response", "polynomial-modulation", "additive-knots",
                "log-integral", "portfolio", "projected-response,additive-knots"}) {
            assertDoesNotThrow(() -> EquationFitCli.Settings.parse("--provider", provider), provider);
        }
    }

    @Test void realBinaryCliInvokesProviderAndReportsItsCanonicalConfigurationAndSeparateWork() throws Exception {
        var input = new ByteArrayOutputStream();
        try (var matrix = new DataOutputStream(input)) {
            matrix.writeInt(24); matrix.writeInt(1);
            for (int i = 0; i < 24; i++) {
                double x = .5 + i / 24.;
                matrix.writeDouble(x); matrix.writeDouble(2 + 3 * x);
            }
        }
        var bytes = new ByteArrayOutputStream();
        var previousIn = System.in;
        var previousOut = System.out;
        try (var out = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(input.toByteArray()));
            System.setOut(out);
            EquationFitCli.main(new String[]{"--provider", "bidirectional"});
        } finally { System.setIn(previousIn); System.setOut(previousOut); }
        String report = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(report.contains("PROVIDER_CONFIGURATION\t" + EquationProviderConfiguration.bidirectional().canonical()));
        assertTrue(report.contains("PROVIDER_GENERATION\tbidirectional_equation\tbidirectional-equation/v1"));
        assertTrue(report.contains("fittingNodeEvaluations="));
        assertTrue(report.contains("generationOperations="));
        assertTrue(report.contains("RANKING_VALIDATION_PREDICTIONS\t"));
        assertTrue(report.contains("FORMULA\t"));
    }

    @Test void canonicalSettingsReplayAndUnsupportedCombinationsFailExplicitly() {
        var configuration = EquationProviderConfiguration.bidirectional();
        assertEquals(configuration, EquationFitCli.Settings.parse("--provider-config", configuration.canonical()).providers());
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--provider", "hybridsr"));
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--provider", "bidirectional", "--selection", "cv"));
        assertThrows(IllegalArgumentException.class, () -> EquationFitCli.Settings.parse("--provider", "none", "--provider", "bidirectional"));
        assertEquals(EquationProviderConfiguration.none(), EquationFitCli.Settings.parse().providers());
    }
}
