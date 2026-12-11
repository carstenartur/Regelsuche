package de.regelsuche.sdk.discovery;

import de.regelsuche.discovery.darboux.DarbouxDiscoveryDomain;
import de.regelsuche.discovery.darboux.DarbouxJson;
import de.regelsuche.discovery.darboux.DarbouxRequest;
import de.regelsuche.math.algorithms.dynamics.DarbouxPolynomials;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.discovery.cli.DiscoveryCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DarbouxDomainCliTest {
    private static DarbouxRequest oscillator() {
        var ring = new PolynomialRing<>(ExactRationalField.INSTANCE,
            List.of(new PolynomialVariable("x"), new PolynomialVariable("y")), PolynomialRing.MonomialOrder.GRADED_LEXICOGRAPHIC);
        var field = new DarbouxPolynomials.Field(new SparsePolynomial<>(ring, Map.of(Monomial.of(0, 1), ExactRational.ONE)),
            new SparsePolynomial<>(ring, Map.of(Monomial.of(1, 0), ExactRational.NEGATIVE_ONE)));
        return DarbouxRequest.firstIntegrals(field, 2, new IterationLimits(1_000_000, 30_000, 30_000));
    }

    @Test void catalogAndOrdinaryCliReachExactDarbouxEvidence(@TempDir Path temp) throws Exception {
        var output = new ByteArrayOutputStream();
        String provider = DarbouxDomainProvider.class.getName();
        assertTrue(DiscoveryDomainCatalog.load(getClass().getClassLoader(), Set.of()).registrations().isEmpty());
        var catalog = DiscoveryDomainCatalog.load(getClass().getClassLoader(), Set.of(provider));
        var registration = catalog.find(DarbouxDiscoveryDomain.ID, DarbouxDiscoveryDomain.REVISION).orElseThrow();
        assertTrue(registration.artifact().isPresent());
        assertEquals(0, DiscoveryCli.execute(new String[]{"list", provider}, new PrintStream(output), getClass().getClassLoader()));
        assertTrue(output.toString().contains("darboux-planar@v1"));
        var root = Path.of(System.getProperty("regelsuche.repositoryRoot", "..")).toAbsolutePath().normalize();
        String example = Files.readString(root.resolve("docs/discovery/darboux-oscillator.json"));
        assertEquals(oscillator(), DarbouxJson.decodeRequest(example));
        Path request = Files.writeString(temp.resolve("oscillator.json"), example);
        Path evidence = temp.resolve("oscillator-evidence.json");
        assertEquals(0, DiscoveryCli.execute(new String[]{"run", provider, "darboux-planar@v1", "oscillator",
            request.toString(), evidence.toString(), "tiny"}, new PrintStream(output), getClass().getClassLoader()));
        String exported = Files.readString(evidence);
        assertTrue(exported.contains("sdk.provider.artifactSha256"));
        assertTrue(exported.contains("darbouxRun"));
        assertTrue(exported.contains("EXACT_IDENTITIES_IN_COMPLETE_DECLARED_DOMAIN"));
    }

    @Test void typedSdkKeepsCancelledAndPartialEvidenceAvailable() {
        var complete = RegelsucheDiscovery.forDomain(DarbouxDiscovery.domain()).campaign("typed-darboux")
            .seed("oscillator", oscillator(), "exact-test-field").budget(DiscoveryBudgets.tiny()).run();
        assertTrue(complete.isConfirmed());
        assertTrue(DarbouxDiscovery.evidence(complete).complete());
        assertTrue(DarbouxDiscovery.verifyIdentities(DarbouxDiscovery.evidence(complete), oscillator().limits(), () -> false).allValid());
        var cancelled = RegelsucheDiscovery.forDomain(DarbouxDiscovery.domain(() -> true)).campaign("cancelled-darboux")
            .seed("oscillator", oscillator(), "exact-test-field").budget(DiscoveryBudgets.tiny()).run();
        assertFalse(cancelled.isConfirmed());
        assertEquals("CANCELLED", DarbouxDiscovery.evidence(cancelled).result().reason());
        assertEquals(0, DarbouxDiscovery.evidence(cancelled).result().work());
    }
}
