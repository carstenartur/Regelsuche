package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.RadixValueLaws;
import de.regelsuche.math.algorithms.sequence.SequenceMeasurementPlanner;
import de.regelsuche.discovery.scientific.SequenceMeasurementWorkflow;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RadixValueTest {
    private static final PolynomialRecurrences.Limits RECURRENCES = new PolynomialRecurrences.Limits(2, 2, 0, 100_000_000, 32768);
    private static final SequenceGenerators.Limits ORIGINAL = SequenceGenerators.Limits.standard().withStepDifferenceProducts().withSparseImplicitRecurrences();
    private static final SequenceGenerators.Limits RADIX = ORIGINAL.withRadixValues();

    private static List<BigInteger> data(int start, int count, IntUnaryOperator function) {
        return IntStream.range(start, start + count).map(function).mapToObj(BigInteger::valueOf).toList();
    }
    private static int digitSquares(int n) {
        return Integer.toString(n).chars().map(c -> (c - '0')*(c - '0')).sum();
    }
    private static RadixValueLaws.Relation model(int first, IntUnaryOperator fn, RadixValueLaws.Kind kind, int base) {
        return SequenceGenerators.discover(first, data(first, 25, fn), RADIX).attempts().getLast().models().stream()
                .map(m -> m.radixRelation().orElseThrow()).filter(r -> r.kind() == kind && r.base() == base).findFirst().orElseThrow();
    }

    @Test void signedSumReplaysHeldOutValuesAndEntersRegularPortfolio() {
        IntUnaryOperator source = n -> 7 - 3 * digitSquares(n);
        var terms = data(1, 25, source);
        var result = SequenceDiscovery.discover(1, terms, RECURRENCES, RADIX);
        assertEquals(data(26, 100, source), result.forecast(100).values());
        assertEquals(SequenceDiscovery.Decision.RADIX_VALUE, result.forecast(100).decision());
        assertTrue(result.lodaProgramForForecast(100).isPresent());
        assertTrue(SequenceGenerators.discover(1, terms, ORIGINAL).attempts().stream()
                .noneMatch(a -> a.family() == SequenceGenerators.Family.RADIX_VALUE));
        var damaged = new ArrayList<>(terms);
        damaged.set(23, BigInteger.ZERO);
        assertTrue(SequenceGenerators.discover(1, damaged, RADIX).attempts().getLast().models().isEmpty());
    }

    @Test void nextChangeOfDigitLengthSeparatesTheTwoActualHypotheses() {
        var terms = data(1, 25, n -> Integer.parseInt(Integer.toString(n) + (n+1)));
        var result = SequenceDiscovery.discover(1, terms, RECURRENCES, RADIX);
        var generators = SequenceMeasurementPlanning.Candidates.generatorsAt(0, result.generators());
        var queries = SequenceMeasurementPlanning.radixBoundaryQueries(generators, 102, (site,index) -> 3);
        var candidates = new SequenceMeasurementPlanning.Candidates(result.recurrence().model().stream().toList(), generators, List.of());
        var sample = new RationalRecurrences.Sample(BigInteger.ZERO, 1, terms.stream().map(ExactRational::integer).toList());
        var plan = RegelsucheDiscovery.planSequenceMeasurement(List.of(sample), candidates, queries,
                new SequenceMeasurementPlanning.Limits(4, 512, 50_000, 4096));
        var selected = plan.selected().orElseThrow();
        var workflow = SequenceMeasurementWorkflow.plan(1, terms, 1, RECURRENCES, RADIX,
                queries.stream().map(q -> new SequenceMeasurementPlanner.Query(
                        q.site(), q.index(), q.cost())).toList(),
                new SequenceMeasurementPlanner.Limits(4, 512, 50_000, 4096));
        assertEquals(result.forecast(1).decision().name(), workflow.forecast().decision().name());
        assertEquals(result.forecast(1).values(), workflow.forecast().values());
        assertEquals(result.lodaProgramForForecast(1), workflow.portfolio().lodaProgramForForecast(1));
        assertEquals(plan.steps(), workflow.measurement().steps());
        assertEquals(selected.query().index(), workflow.measurement().selected().orElseThrow().query().index());
        assertEquals(selected.outcomes().stream().map(SequenceMeasurementPlanning.Outcome::value).toList(),
                workflow.measurement().selected().orElseThrow().outcomes().stream()
                        .map(SequenceMeasurementPlanner.Outcome::value).toList());
        assertEquals(99, selected.query().index());
        assertEquals(List.of(ExactRational.integer(10000), ExactRational.integer(99100)),
                selected.outcomes().stream().map(SequenceMeasurementPlanning.Outcome::value).sorted().toList());
    }

    @Test void tightResourceBoundsAndNegativeDomainAbstain() {
        var terms = data(0, 25, RadixValueTest::digitSquares);
        for (var limits : List.of(new SequenceGenerators.Limits(30, 32, 4), new SequenceGenerators.Limits(100000, 3, 4))) {
            assertEquals(SequenceGenerators.Status.LIMIT_REACHED,
                    SequenceGenerators.discover(0, terms, limits.withRadixValues()).attempts().getLast().status());
        }
        assertTrue(SequenceGenerators.discover(-1, terms, RADIX).attempts().getLast().models().isEmpty());
    }

    @Test @EnabledIfEnvironmentVariable(named = "LODA_BIN", matches = ".+")
    void nativeEncodingsAgreeWithIndependentDefinitions(@TempDir Path directory) throws Exception {
        nativeCheck(directory, 4, n -> n ^ 22, RadixValueLaws.Kind.CARRYLESS_ADD, 2);
        nativeCheck(directory, 1, RadixValueTest::digitSquares, RadixValueLaws.Kind.DIGIT_POWER_SUM, 10);
        nativeCheck(directory, 0, n -> Integer.parseInt(Integer.toString(n, 3)), RadixValueLaws.Kind.RECODE, 3);
        nativeCheck(directory, 1, n -> Integer.parseInt(Integer.toString(n) + (n + 1)), RadixValueLaws.Kind.CONCAT_SUCCESSOR, 10);
    }
    private static void nativeCheck(Path directory, int first, IntUnaryOperator source, RadixValueLaws.Kind kind, int base) throws Exception {
        var relation = model(first, source, kind, base);
        for (var encoding : RadixValueLaws.Encoding.values()) {
            var path = Files.writeString(directory.resolve(kind + encoding.name() + ".asm"), relation.lodaProgram(first, encoding));
            var process = new ProcessBuilder(System.getenv("LODA_BIN"), "eval", path.toString(), "-b", "-t", "256", "-l", "error")
                    .redirectErrorStream(true).start();
            var lines = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            assertEquals(0, process.waitFor(), lines::toString);
            assertEquals(256, lines.size());
            for (int i = 0; i < lines.size(); i++) assertEquals((first+i) + " " + source.applyAsInt(first+i), lines.get(i));
        }
    }
}
