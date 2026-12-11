package de.regelsuche.egraph;

import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.assumption.Assumption;
import de.regelsuche.ast.Expr;
import de.regelsuche.egraph.proof.ProofLimits;
import de.regelsuche.egraph.proof.ScalarCertificateCodec;
import de.regelsuche.egraph.proof.ScalarExtractionProof;
import de.regelsuche.parse.ExpressionParser;
import de.regelsuche.transform.AstRewriteTransformationEngine;
import de.regelsuche.transform.RewriteRule;
import de.regelsuche.work.DeclaredWorkBudget;
import java.util.List;
import java.util.function.Predicate;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;

class NativeScalarWorkBudgetTest {
    private static final List<RewriteRule> RULES = AstRewriteTransformationEngine.allBuiltInRules();
    private static final long GENEROUS = 20_000_000;
    private final ExpressionParser parser = new ExpressionParser();

    @Test void historicalObservationMatchesTheSeparatelyBuiltAcceptedSource() throws java.io.IOException {
        try (var input = getClass().getResourceAsStream("native-scalar-da6ffdde.json.gz")) {
            assertNotNull(input, "independently generated baseline observation");
            try (var original = new GZIPInputStream(input)) {
                assertArrayEquals(original.readAllBytes(), NativeScalarHistoricalSnapshot.capture());
            }
        }
    }

    private record Fixture(Expr input, List<RewriteRule> rules, ScalarExtractionProof.Context context, NativeScalarSaturation.Budget budget) {
        NativeScalarSaturation.BudgetedResult run(long work) {
            return new EqualitySaturation(rules).saturateExactScalars(input, context, budget,
                NativeScalarSaturation.Matcher.CONTEXTUAL, NativeScalarSaturation.workBudget(work));
        }
    }

    private Fixture fixture(String source, List<Assumption> assumptions, NativeScalarSaturation.Schedule schedule) {
        return new Fixture(parser.parseTerm(source), RULES, ScalarExtractionProof.Context.create(RULES, assumptions, "a".repeat(40)),
            new NativeScalarSaturation.Budget(4, 128, 500, schedule));
    }

    @Test void bothSchedulersPreserveTheLegacyResultAndCertificateBytesUnderAGenerousAllowance() {
        for (var schedule : NativeScalarSaturation.Schedule.values()) {
            var f = fixture("f(((b+0)*a)/a)", List.of(Assumption.nonZero("a")), schedule);
            var historical = new EqualitySaturation(RULES).observeExactScalars(f.input(), f.context(), f.budget());
            var bounded = f.run(GENEROUS);
            assertEquals(DeclaredWorkBudget.Status.COMPLETED, bounded.work().status());
            assertEquals(historical.result(), bounded.result().orElseThrow());
            assertEquals(historical.result().analysisEvaluations(), units(bounded, "analysis"));
            assertEquals(historical.result().ledger().values().stream().mapToLong(NativeScalarSaturation.RuleWork::fuelSpent).sum(), units(bounded, "matching"));
            for (String phase : List.of("sourcePreparation", "scheduler", "graphStructure", "representativeForest", "guardChecks", "proofProduction"))
                assertEquals(historical.producerStages().get(phase).longValue(), units(bounded, phase), phase);
            assertEquals(historical.producerStages().get("extraction")
                + historical.result().extractions().stream().mapToLong(NativeScalarSaturation.Extraction::rawNodes).sum(), units(bounded, "extraction"));
            for (int i = 0; i < 2; i++) {
                var old = historical.result().extractions().get(i);
                var current = bounded.result().orElseThrow().extractions().get(i);
                assertArrayEquals(ScalarCertificateCodec.encode(old.proof().orElseThrow(), ProofLimits.defaults()),
                    ScalarCertificateCodec.encode(current.proof().orElseThrow(), ProofLimits.defaults()));
                assertTrue(ScalarExtractionProof.check(f.input(), current.expression(), f.context(), current.proof().orElseThrow(), ProofLimits.defaults()));
            }
        }
    }

    @Test void zeroBudgetAndAnInsufficientInitialReservationDoNotBuildASourceGraph() {
        var f = fixture("x+0", List.of(), NativeScalarSaturation.Schedule.ROUND_ROBIN);
        for (long maximum : new long[]{0, f.context().inventory().size()}) {
            var stopped = f.run(maximum);
            assertTrue(stopped.result().isEmpty());
            assertEquals("SOURCE_PREPARATION", stopped.stopPoint());
            assertEquals("sourcePreparation", stopped.work().deniedCharge().phase());
            assertEquals(0, stopped.work().observedUnits());
            assertEquals(maximum, stopped.work().deniedCharge().remainingUnits());
            assertTrue(stopped.work().measurements().stream().skip(1)
                .allMatch(m -> m.coverage() == DeclaredWorkBudget.Coverage.NOT_REACHED));
        }
    }

    @Test void exactObservedAllowanceCompletesAndOneUnitLessPublishesNoCandidate() {
        var f = fixture("x+0", List.of(), NativeScalarSaturation.Schedule.ROUND_ROBIN);
        var reference = f.run(GENEROUS);
        long required = reference.work().totalUnits().orElseThrow();
        var exact = f.run(required);
        assertEquals(reference.result(), exact.result());
        assertEquals(required, exact.work().totalUnits().orElseThrow());
        var shortRun = f.run(required - 1);
        assertEquals(DeclaredWorkBudget.Status.BUDGET_EXHAUSTED, shortRun.work().status());
        assertTrue(shortRun.result().isEmpty());
        assertTrue(shortRun.work().observedUnits() <= required - 1);
        assertEquals(required - 1 - shortRun.work().observedUnits(), shortRun.work().deniedCharge().remainingUnits());
        assertEquals("RESULT_SNAPSHOT", shortRun.stopPoint());
    }

    @Test void exhaustionDuringTheSecondProofDoesNotStartFinalAnalysisOrReturnTheFirstCandidate() {
        var f = fixture("x+0", List.of(), NativeScalarSaturation.Schedule.ROUND_ROBIN);
        var complete = f.run(GENEROUS);
        long allowance = firstAllowance(f, complete.work().totalUnits().orElseThrow(), result ->
            result.result().isPresent() || result.stopPoint().equals("FINAL_ANALYSIS") || result.stopPoint().equals("RESULT_SNAPSHOT")
                || result.stopPoint().startsWith("EXTRACTION_DIVISION_PENALTY/PROOF")
                || result.stopPoint().startsWith("EXTRACTION_DIVISION_PENALTY/RESULT"));
        var stopped = f.run(allowance);
        assertEquals("EXTRACTION_DIVISION_PENALTY/PROOF", stopped.stopPoint());
        assertEquals("proofProduction", stopped.work().deniedCharge().phase());
        assertTrue(stopped.result().isEmpty());
        assertTrue(units(stopped, "proofProduction") < units(complete, "proofProduction"));
        assertTrue(units(stopped, "resultAssembly") < units(complete, "resultAssembly"));
        assertEquals(stopped, f.run(allowance));
    }

    @Test void rejectedGuardsAndContextualMatchingStillConsumeTheirActualWork() {
        for (var schedule : NativeScalarSaturation.Schedule.values()) {
            var f = fixture("(a*b)/a", List.of(), schedule);
            var result = f.run(GENEROUS);
            assertTrue(units(result, "guardChecks") > 0);
            assertNotEquals(parser.parseTerm("b"), result.result().orElseThrow().extractions().getFirst().expression());
            assertTrue(result.result().orElseThrow().guards().stream().anyMatch(g -> g.result().equals("UNKNOWN") && !g.applied()));
            var doubles = fixture("f(a*b+c+a*b+a*b)", List.of(), schedule);
            var observed = new EqualitySaturation(RULES).observeExactScalars(doubles.input(), doubles.context(), doubles.budget());
            var bounded = doubles.run(GENEROUS);
            assertEquals(observed.result(), bounded.result().orElseThrow());
            assertEquals(observed.result().ledger().values().stream().mapToLong(NativeScalarSaturation.RuleWork::fuelSpent).sum(), units(bounded, "matching"));
        }
    }

    @Test void theFirstMatchingAnalysisGraphAndGuardChargeCanEachStopTheOwnedProducer() {
        var f = guardedCancellation();
        var complete = f.run(GENEROUS);
        assertEquals(parser.parseTerm("b"), complete.result().orElseThrow().extractions().getFirst().expression());
        for (String phase : List.of("matching", "analysis", "graphStructure", "guardChecks")) {
            long allowance = firstAllowance(f, complete.work().totalUnits().orElseThrow(), result ->
                measurement(result, phase).coverage() != DeclaredWorkBudget.Coverage.NOT_REACHED);
            var stopped = f.run(allowance);
            assertEquals(phase, stopped.work().deniedCharge().phase(), phase);
            assertEquals(0, units(stopped, phase), phase);
            assertTrue(stopped.result().isEmpty(), phase);
            assertEquals(DeclaredWorkBudget.Coverage.NOT_REACHED, measurement(stopped, "resultAssembly").coverage(), phase);
            assertEquals(allowance - stopped.work().observedUnits(), stopped.work().deniedCharge().remainingUnits(), phase);
        }
    }

    @Test void aPendingCheckedUnionDoesNotGetAFreeRebuildOrExtraction() {
        var f = guardedCancellation();
        var complete = f.run(GENEROUS);
        // This fixture has one rule and one round: after its rebuild only result production remains.
        long allowance = firstAllowance(f, complete.work().totalUnits().orElseThrow(), result ->
            result.result().isPresent() || result.stopPoint().endsWith("/GRAPH_REBUILD")
                || result.stopPoint().startsWith("RESULT_") || result.stopPoint().startsWith("EXTRACTION_")
                || result.stopPoint().equals("FINAL_ANALYSIS"));
        var stopped = f.run(allowance);
        assertEquals("RULE_ast_cancel_division_factor/GRAPH_REBUILD", stopped.stopPoint());
        assertEquals("graphStructure", stopped.work().deniedCharge().phase());
        assertTrue(units(stopped, "guardChecks") > 0);
        assertTrue(units(stopped, "proofProduction") > 0);
        assertTrue(stopped.result().isEmpty());
        assertEquals(DeclaredWorkBudget.Coverage.NOT_REACHED, measurement(stopped, "resultAssembly").coverage());
        assertTrue(units(stopped, "extraction") < units(complete, "extraction"));
    }

    private Fixture guardedCancellation() {
        var rules = RULES.stream().filter(rule -> rule.id().equals("ast_cancel_division_factor")).toList();
        assertEquals(1, rules.size());
        return new Fixture(parser.parseTerm("(a*b)/a"), rules,
            ScalarExtractionProof.Context.create(rules, List.of(Assumption.nonZero("a")), "a".repeat(40)),
            new NativeScalarSaturation.Budget(1, 64, 100, NativeScalarSaturation.Schedule.ROUND_ROBIN));
    }

    @Test void aForeignModelOrPhaseInventoryCannotAuthorizeTheNativeProducer() {
        var f = fixture("x", List.of(), NativeScalarSaturation.Schedule.ROUND_ROBIN);
        var engine = new EqualitySaturation(RULES);
        var proper = NativeScalarSaturation.workBudget(1000);
        for (var foreign : List.of(new DeclaredWorkBudget("foreign/v1", proper.phases(), 1000),
                new DeclaredWorkBudget(proper.modelRevision(), proper.phases().reversed(), 1000))) {
            assertThrows(IllegalArgumentException.class, () -> engine.saturateExactScalars(f.input(), f.context(), f.budget(),
                NativeScalarSaturation.Matcher.CONTEXTUAL, foreign));
        }
    }

    private static long units(NativeScalarSaturation.BudgetedResult result, String phase) {
        var measurement = measurement(result, phase);
        return measurement.units() == null ? 0 : measurement.units();
    }

    private static DeclaredWorkBudget.Measurement measurement(NativeScalarSaturation.BudgetedResult result, String phase) {
        return result.work().measurements().stream().filter(m -> m.phase().equals(phase)).findFirst().orElseThrow();
    }

    private static long firstAllowance(Fixture fixture, long maximum, Predicate<NativeScalarSaturation.BudgetedResult> reached) {
        long low = 0, high = maximum;
        while (low < high) {
            long mid = low + (high - low) / 2;
            if (reached.test(fixture.run(mid))) high = mid; else low = mid + 1;
        }
        return low;
    }
}
