package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Limits;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Sample;
import de.regelsuche.sdk.discovery.reference.RecurrenceReferences;
import de.regelsuche.sdk.discovery.reference.RecurrenceReferences.Sources;
import de.regelsuche.sdk.discovery.reference.RecurrenceReferences.Status;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static de.regelsuche.sdk.discovery.reference.DlmfRecurrenceReference.*;
import static org.junit.jupiter.api.Assertions.*;

class RecurrenceReferenceModeTest {
    private static final Limits LIMITS = new Limits(2, 1, 1, 1_000_000, 1024);

    private static Sample sample(int x, int start, long... values) {
        return new Sample(BigInteger.valueOf(x), start, Arrays.stream(values).mapToObj(BigInteger::valueOf).toList());
    }

    @Test void shortPrefixesAndCompetingPredictions() throws IOException {
        var unique = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(List.of(sample(2, 0, 1, 2)),
                LIMITS, Sources.dlmfOnly());
        var consistent = unique.priorDlmfChecks().stream().filter(row -> row.status() == Status.CONSISTENT).toList();
        assertEquals(1, consistent.size());
        assertEquals(CHEBYSHEV_T, consistent.getFirst().reference());
        assertEquals(2, consistent.getFirst().compared());
        assertEquals(List.of(new RecurrenceReferences.Forecast(0, 2, BigInteger.valueOf(7))),
                consistent.getFirst().forecasts());
        assertEquals(PolynomialRecurrences.Status.NO_MATCH, unique.blind().status());
        assertTrue(unique.matchingOperators().isEmpty());

        var ambiguous = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(List.of(sample(2, 0, 1, 4)),
                LIMITS, Sources.dlmfOnly()).priorDlmfChecks().stream().filter(row -> row.status() == Status.CONSISTENT).toList();
        assertEquals(List.of(LEGENDRE_SCALED, HERMITE_H), ambiguous.stream().map(row -> row.reference()).toList());
        assertEquals(List.of(22, 14), ambiguous.stream().map(row -> row.forecasts().getFirst().value().intValueExact()).toList());
        var rejected = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(List.of(sample(2, 0, 1, 2, 7, 27)),
                LIMITS, Sources.dlmfOnly());
        assertTrue(rejected.priorDlmfChecks().stream().allMatch(row -> row.status() == Status.CONTRADICTED));
    }

    @Test void checksTheKnownIndexAndRetainsTheBlindSelection() throws IOException {
        var inputs = List.of(sample(-2, 0, 1, -2, 7, -26, 97, -362),
                sample(0, 0, 1, 0, -1, 0, 1, 0), sample(3, 0, 1, 3, 17, 99, 577, 3363),
                sample(2, 4, 97));
        var blind = RegelsucheDiscovery.discoverPolynomialRecurrence(inputs, LIMITS);
        var checked = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(inputs, LIMITS, Sources.dlmfOnly());
        assertEquals(blind.status(), checked.blind().status());
        assertEquals(blind.work(), checked.blind().work());
        var expected = blind.model().orElseThrow();
        var actual = checked.blind().model().orElseThrow();
        assertEquals(expected.order(), actual.order());
        assertEquals(expected.indexDegree(), actual.indexDegree());
        assertEquals(expected.parameterDegree(), actual.parameterDegree());
        assertEquals(expected.coefficients(), actual.coefficients());
        assertEquals(List.of(CHEBYSHEV_T), checked.matchingOperators());
        var check = checked.priorDlmfChecks().stream().filter(row -> row.reference() == CHEBYSHEV_T).findFirst().orElseThrow();
        assertEquals(19, check.compared());
        assertEquals(new RecurrenceReferences.Forecast(3, 5, BigInteger.valueOf(362)), check.forecasts().getLast());
    }

    @Test void providesExplicitSourceLimitsAndRequiresObservations() throws IOException {
        var cases = List.of(sample(0, 0), sample(7, -1, 1), sample(2, Integer.MAX_VALUE, 1));
        var statuses = List.of(Status.NO_OBSERVATIONS, Status.OUTSIDE_DOMAIN, Status.LIMIT_REACHED);
        for (int i = 0; i < cases.size(); i++) {
            var report = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(
                    List.of(cases.get(i)), LIMITS, Sources.dlmfOnly());
            assertEquals(List.of(statuses.get(i)), report.priorDlmfChecks().stream().map(row -> row.status()).distinct().toList());
        }
    }

    @Test void oeisStreamsOnlyMatchingAbsoluteIndexAndPreservesRevision(@TempDir Path directory) throws IOException {
        var path = directory.resolve("synthetic.tsv");
        String revision = "a".repeat(40);
        Files.writeString(path, "# OEIS-prefix-v1 " + revision + "\nid\toffset\tsource_blob\tterms\n"
                + "A999999\t-1\t" + "b".repeat(40) + "\t5,8,13,21\n");
        var hits = new ArrayList<RecurrenceReferences.OeisCandidate>();
        var inputs = List.of(sample(10, 0, 8, 13), sample(20, 1, 8, 13), sample(30, 0));
        var report = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(inputs, LIMITS,
                new Sources(false, Optional.of(path), hits::add));
        assertTrue(report.priorDlmfChecks().isEmpty());
        assertTrue(report.matchingOperators().isEmpty());
        assertEquals(List.of(1L, 0L), report.oeisScans().stream().map(row -> row.scan().matches()).toList());
        assertEquals(1, hits.size());
        assertEquals(0, hits.getFirst().samplePosition());
        var match = hits.getFirst().match();
        assertEquals("A999999", match.id());
        assertEquals(BigInteger.valueOf(-1), match.offset());
        assertEquals(BigInteger.ZERO, match.matchIndex());
        assertEquals(revision, match.revision());
    }
}
