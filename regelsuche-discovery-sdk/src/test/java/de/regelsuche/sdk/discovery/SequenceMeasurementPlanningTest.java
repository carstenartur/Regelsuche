package de.regelsuche.sdk.discovery;

import static java.math.BigInteger.ONE;
import static java.math.BigInteger.ZERO;
import static java.math.BigInteger.valueOf;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.discovery.SequenceMeasurementPlanning.*;
import de.regelsuche.sdk.discovery.reference.RecurrenceReferences;
import de.regelsuche.sdk.discovery.reference.DlmfRecurrenceReference;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SequenceMeasurementPlanningTest {
    private static final PolynomialRecurrences.Limits FIT = new PolynomialRecurrences.Limits(2, 1, 1, 1_000_000, 1024);
    private static final Limits PLAN = new Limits(15, 64, 10000, 1024);

    @Test
    void sourceModeDistinguishesLegendreAndHermiteWithOneReachableObservation() throws Exception {
        var site = rationals(2, 1, 4);
        var candidates = Candidates.combine(List.of(), List.of(), Optional.of(sources(site)));
        assertEquals(2, candidates.references().size());
        var report = RegelsucheDiscovery.planSequenceMeasurement(List.of(site), candidates,
                List.of(new Query(0, 2, 1)), PLAN);
        var decision = report.selected().orElseThrow();
        assertEquals(1, decision.worstRemaining().orElseThrow());
        assertEquals(List.of(ExactRational.integer(22), ExactRational.integer(14)),
                decision.outcomes().stream().map(Outcome::value).toList());
        assertEquals(1, decision.compatibleWith(ExactRational.integer(22)).size());
        assertEquals(List.of(), decision.compatibleWith(ExactRational.integer(21)));
    }

    @Test
    void incompletePriorChecksCannotSilentlyImproveAPlanAndCanBeResolvedOnTheOriginalData() throws Exception {
        var site = rationals(1, 1, 2);
        var input = List.of(new PolynomialRecurrences.Sample(ONE, 0, List.of(ONE, valueOf(2))));
        var limited = RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(input,
                new PolynomialRecurrences.Limits(2, 1, 1, 1_000_000L, 2), RecurrenceReferences.Sources.dlmfOnly());
        var partial = Candidates.combine(List.of(), List.of(), Optional.of(limited));
        assertEquals(List.of(DlmfRecurrenceReference.LEGENDRE_SCALED, DlmfRecurrenceReference.HERMITE_H),
                partial.references());
        assertEquals(List.of(RecurrenceReferences.Status.LIMIT_REACHED),
                partial.unresolvedReferences().stream().map(RecurrenceReferences.DlmfCheck::status).toList());
        var query = List.of(new Query(0, 2, 1));
        var provisional = RegelsucheDiscovery.planSequenceMeasurement(List.of(site), partial, query, PLAN);
        assertTrue(provisional.selected().isEmpty());
        assertTrue(provisional.evaluated().getFirst().worstRemaining().isEmpty());
        assertEquals(List.of(new Hypothesis(Origin.DLMF, 0)), provisional.evaluated().getFirst().missing());
        var retried = Candidates.combine(List.of(), List.of(), Optional.of(sources(site)));
        assertTrue(retried.unresolvedReferences().isEmpty());
        var fixed = RegelsucheDiscovery.planSequenceMeasurement(List.of(site), retried, query, PLAN);
        assertEquals(List.of(ExactRational.integer(4), ExactRational.integer(2)), fixed.selected().orElseThrow().outcomes()
                .stream().map(Outcome::value).toList());
        var repeated = new Candidates(List.of(), List.of(), List.of(DlmfRecurrenceReference.LEGENDRE_SCALED,
                DlmfRecurrenceReference.LEGENDRE_SCALED, DlmfRecurrenceReference.HERMITE_H));
        assertEquals(fixed, RegelsucheDiscovery.planSequenceMeasurement(List.of(site), repeated, query, PLAN));
    }

    @Test
    void generatorPlanningChecksBitsOfTheVerifiedPrefixAsWellAsTheFutureValues() {
        var integers = IntStream.range(0, 31).mapToObj(n -> n % 2 == 0 ? valueOf(256) : ZERO).toList();
        var result = SequenceGenerators.discover(0, integers, SequenceGenerators.Limits.standard());
        var automaton = result.attempts().getFirst().models().getFirst();
        assertEquals(List.of(ZERO), automaton.forecast(1).values());
        var site = new RationalRecurrences.Sample(ZERO, 0, integers.stream().map(ExactRational::integer).toList());
        var candidate = new SiteGenerator(0, automaton);
        var candidates = new Candidates(List.of(), List.of(candidate, candidate), List.of());
        assertEquals(List.of(candidate), candidates.generators());
        var report = RegelsucheDiscovery.planSequenceMeasurement(List.of(site), candidates, List.of(new Query(0, 31, 1)),
                new Limits(1, 100, 100, 1));
        assertEquals(QueryStatus.MISSING_PREDICTION, report.evaluated().getFirst().status());
    }

    @Test
    void minimizesWorstRemainingGroupOverNewParametersAndBreaksEqualSplitsByPrice() throws Exception {
        // At x=0 all three named families have the two initial terms 1,0.
        var origin = rationals(0, 1, 0);
        var candidates = Candidates.combine(List.of(), List.of(), Optional.of(sources(origin)));
        assertEquals(3, candidates.references().size());
        var sites = List.of(origin, rationals(2), rationals(3));
        var cheapPartial = new Query(0, 2, 0);
        var full = new Query(1, 2, 10);
        var cheaperFull = new Query(2, 2, 4);
        var unavailable = new Query(0, 3, 22);
        var menu = List.of(unavailable, full, cheapPartial, cheaperFull);
        var report = RegelsucheDiscovery.planSequenceMeasurement(sites, candidates, menu, PLAN);
        assertEquals(cheaperFull, report.selected().orElseThrow().query());
        assertEquals(2, report.evaluated().get(2).worstRemaining().orElseThrow());
        assertEquals(3, report.selected().orElseThrow().outcomes().size());
        assertEquals(QueryStatus.OVER_COST, report.evaluated().getFirst().status());
        assertEquals(cheaperFull, RegelsucheDiscovery.planSequenceMeasurement(sites, candidates,
                menu.reversed(), PLAN).selected().orElseThrow().query());
        var tied = List.of(new Query(2, 2, 4), new Query(1, 2, 4));
        assertEquals(1, RegelsucheDiscovery.planSequenceMeasurement(sites, candidates, tied, PLAN)
                .selected().orElseThrow().query().site());
        assertEquals(Status.LIMIT_REACHED, RegelsucheDiscovery.planSequenceMeasurement(sites, candidates,
                menu, new Limits(15, 64, 2, 1024)).status());
    }

    @Test
    void enumerationRetainsAlternativeExactOperatorsAndHonorsItsSharedBudget() {
        var terms = IntStream.rangeClosed(1, 10).mapToObj(ExactRational::integer).toList();
        var sample = new RationalRecurrences.Sample(ZERO, 0, terms);
        var limits = new PolynomialRecurrences.Limits(2, 1, 0, 1_000_000, 512);
        var alternatives = RegelsucheDiscovery.discoverRationalPolynomialRecurrenceAlternatives(List.of(sample), limits, 5);
        assertEquals(RationalRecurrences.Completion.COMPLETE, alternatives.completion());
        assertTrue(alternatives.models().stream().anyMatch(model -> model.order() == 1 && model.indexDegree() == 1));
        assertTrue(alternatives.models().stream().anyMatch(model -> model.order() == 2 && model.indexDegree() == 0));
        var capped = RegelsucheDiscovery.discoverRationalPolynomialRecurrenceAlternatives(List.of(sample), limits, 1);
        assertEquals(RationalRecurrences.Completion.MODEL_LIMIT, capped.completion());
        assertEquals(1, capped.models().size());
        var limited = RegelsucheDiscovery.discoverRationalPolynomialRecurrenceAlternatives(List.of(sample),
                new PolynomialRecurrences.Limits(2, 1, 0, 0, 512), 5);
        assertEquals(RationalRecurrences.Completion.LIMIT_REACHED, limited.completion());
        var candidates = Candidates.combine(alternatives.models(), List.of(), Optional.empty());
        var plan = RegelsucheDiscovery.planSequenceMeasurement(List.of(sample), candidates,
                List.of(new Query(0, 10, 0)), PLAN);
        assertEquals(Status.NO_SEPARATING_QUERY, plan.status());
        assertEquals(alternatives.models().size(), plan.evaluated().getFirst().compatibleWith(ExactRational.integer(11)).size());
    }

    @Test
    void combinesFittedGeneratorsOperatorsAndSourcesAndReportsAnUnsupportedTransferQuery() throws Exception {
        var integers = Collections.nCopies(14, ONE);
        var fitted = SequenceGenerators.discover(0, integers, SequenceGenerators.Limits.standard());
        var generators = Candidates.generatorsAt(0, fitted);
        assertFalse(generators.isEmpty());
        var original = new RationalRecurrences.Sample(ONE, 0, Collections.nCopies(14, ExactRational.ONE));
        var operators = RegelsucheDiscovery.discoverRationalPolynomialRecurrenceAlternatives(List.of(original), FIT, 20);
        assertFalse(operators.models().isEmpty());
        var candidates = Candidates.combine(operators.models(), generators, Optional.of(sources(original)));
        assertFalse(candidates.references().isEmpty());
        var transfer = rationals(2, 1, 2);
        var queries = List.of(new Query(0, 14, 0), new Query(1, 2, 1));
        var plan = RegelsucheDiscovery.planSequenceMeasurement(List.of(original, transfer), candidates, queries, PLAN);
        assertEquals(Status.NO_SEPARATING_QUERY, plan.status());
        var same = plan.evaluated().getFirst();
        assertEquals(QueryStatus.SAME_PREDICTION, same.status());
        assertEquals(operators.models().size() + generators.size() + candidates.references().size(),
                same.compatibleWith(ExactRational.ONE).size());
        var missing = plan.evaluated().getLast();
        assertEquals(QueryStatus.MISSING_PREDICTION, missing.status());
        assertTrue(missing.missing().stream().anyMatch(h -> h.origin() == Origin.GENERATOR));
        assertThrows(IllegalStateException.class, () -> missing.compatibleWith(ExactRational.ONE));
    }

    @Test
    void rejectsAStaleMeasurementSiteBeforeUsingThePredictionsOfAnyFamily() throws Exception {
        var original = new RationalRecurrences.Sample(ONE, 0, Collections.nCopies(14, ExactRational.ONE));
        var generators = Candidates.generatorsAt(0,
                SequenceGenerators.discover(0, Collections.nCopies(14, ONE), SequenceGenerators.Limits.standard()));
        var operators = RegelsucheDiscovery.discoverRationalPolynomialRecurrenceAlternatives(List.of(original), FIT, 20);
        var candidates = Candidates.combine(operators.models(), generators, Optional.of(sources(original)));
        var stale = new java.util.ArrayList<>(original.terms());
        stale.set(3, ExactRational.integer(7));
        var report = RegelsucheDiscovery.planSequenceMeasurement(List.of(new RationalRecurrences.Sample(ONE, 0, stale)),
                candidates, List.of(new Query(0, 14, 0)), PLAN);
        var unavailable = report.evaluated().getFirst();
        assertEquals(QueryStatus.MISSING_PREDICTION, unavailable.status());
        assertTrue(unavailable.worstRemaining().isEmpty());
        assertEquals(candidates.polynomial().size() + generators.size() + candidates.references().size(), unavailable.missing().size());
    }

    @Test
    void keepsRationalForecastsExactAndDeclinesInsufficientOrExcessivelyDistantQueries() {
        var train = new RationalRecurrences.Sample(ZERO, 0, List.of(new ExactRational(ONE, valueOf(2)),
                new ExactRational(ONE, valueOf(4)), new ExactRational(ONE, valueOf(8)), new ExactRational(ONE, valueOf(16))));
        var model = RegelsucheDiscovery.discoverRationalPolynomialRecurrence(List.of(train), FIT).model().orElseThrow();
        var candidates = Candidates.combine(List.of(model), List.of(), Optional.empty());
        var sites = List.of(train, rationals(9));
        var report = RegelsucheDiscovery.planSequenceMeasurement(sites, candidates,
                List.of(new Query(0, 4, 1), new Query(1, 2, 1), new Query(0, 100, 1), new Query(0, 3, 1)), PLAN);
        assertEquals(new ExactRational(ONE, valueOf(32)), report.evaluated().getFirst().outcomes().getFirst().value());
        assertEquals(QueryStatus.MISSING_PREDICTION, report.evaluated().get(1).status());
        assertEquals(QueryStatus.MISSING_PREDICTION, report.evaluated().get(2).status());
        assertEquals(QueryStatus.OUTSIDE_DOMAIN, report.evaluated().get(3).status());
    }

    private static RationalRecurrences.Sample rationals(int x, int... terms) {
        return new RationalRecurrences.Sample(valueOf(x), 0, IntStream.of(terms).mapToObj(ExactRational::integer).toList());
    }
    private static RecurrenceReferences.Report sources(RationalRecurrences.Sample sample) throws Exception {
        var integers = sample.terms().stream().map(ExactRational::numerator).toList();
        var row = new PolynomialRecurrences.Sample(sample.parameter(), sample.firstIndex(), integers);
        return RegelsucheDiscovery.discoverPolynomialRecurrenceWithReferences(List.of(row), FIT, RecurrenceReferences.Sources.dlmfOnly());
    }
}
