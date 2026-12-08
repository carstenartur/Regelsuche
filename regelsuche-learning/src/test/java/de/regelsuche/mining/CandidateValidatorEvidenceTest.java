package de.regelsuche.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.regelsuche.equivalence.EquivalenceService;
import de.regelsuche.equivalence.SymPyEquivalenceService;
import de.regelsuche.scoring.ExpressionScore;
import de.regelsuche.validation.CandidateProofStatus;
import de.regelsuche.validation.OracleValidator;
import de.regelsuche.validation.OracleValidator.OracleValidationStatus;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CandidateValidatorEvidenceTest {
    private static final CandidateProofStatus EXAMPLES = CandidateProofStatus.VALIDATED_BY_EXAMPLES;
    private static final CandidateProofStatus SYMBOLIC = CandidateProofStatus.SYMBOLICALLY_VERIFIED;

    @Test
    void neitherBackendBrandingNorSampleAgreementPromotesThroughThePublicMiner() {
        EquivalenceService legacy = new EquivalenceService() {
            @Override
            public boolean areEquivalent(String left, String right) {
                return true;
            }

            @Override
            public String evidence(String left, String right) {
                return "SymPy sample agreement";
            }
        };
        for (var backend : List.of(legacy, new TypedBackend(OracleValidationStatus.SAMPLE_AGREEMENT))) {
            var miner = new RuleCandidateMiner(new KnownRuleRepository(), backend);
            var path = path("x + 0", "x").withAssumptions(List.of("x != 0"));
            assertEquals(EXAMPLES, miner.mineFromSinglePathForValidatedSchema(path).orElseThrow().proofStatus());
            var paths = List.of(path("(x+1)^2", "x^2+2*x+1"), path("(x+2)^2", "x^2+4*x+4"),
                path("(x+3)^2", "x^2+6*x+9"));
            assertTrue(miner.mine(paths, new DiscoverySettings(false, 7, 3, SYMBOLIC)).isEmpty());
            var candidates = miner.mine(paths);
            assertEquals(1, candidates.size());
            assertTrue(candidates.stream().allMatch(candidate -> candidate.proofStatus() == EXAMPLES));
        }
    }

    @Test
    void requiresDecisiveTypedEvidenceForAnUnconditionalTotalIdentity() {
        var identity = pattern("A + A", "2*A");
        for (var status : List.of(OracleValidationStatus.SAMPLE_AGREEMENT,
                OracleValidationStatus.SAMPLE_DISAGREEMENT, OracleValidationStatus.UNAVAILABLE)) {
            assertEquals(EXAMPLES, new CandidateValidator(new TypedBackend(status)).proofStatus(identity));
        }
        assertEquals(SYMBOLIC, new CandidateValidator(new SymPyEquivalenceService()).proofStatus(identity));
        var mined = new RuleCandidateMiner(new KnownRuleRepository())
            .mineFromSinglePathForValidatedSchema(path("x + x", "2*x")).orElseThrow();
        assertEquals(List.of("A \u2208 {x}"), mined.parameterRelations());
        assertEquals(EXAMPLES, mined.proofStatus());
        assertEquals(SYMBOLIC, new CandidateValidator(new TypedBackend(OracleValidationStatus.AGREE)).proofStatus(identity));
    }

    @Test
    void exactCounterexampleOutweighsSixPassingFreshBindings() {
        var solver = new SymPyEquivalenceService();
        String difference = "(A-2)*(A+3)*(A-5)*(A-4)*(A+2)*(A-6)";
        for (int root : List.of(2, -3, 5, 4, -2, 6)) {
            assertTrue(solver.areEquivalent(difference.replace("A", "(" + root + ")"), "0"));
        }
        assertEquals(OracleValidationStatus.AGREE, solver.validateEquivalence(difference.replace("A", "1"), "720").status());
        var falseRule = pattern(difference + " + A", "A");
        assertEquals(OracleValidationStatus.DISAGREE,
            solver.validateEquivalence(falseRule.leftPattern(), falseRule.rightPattern()).status());
        var validator = new CandidateValidator(solver);
        assertEquals(CandidateProofStatus.REJECTED, validator.proofStatus(falseRule));
        assertFalse(validator.validate(falseRule));
    }

    @Test
    void bothMinerEntryPointsExcludeARefutedUnconditionalSchemaEvenAtTheObservedThreshold() {
        var sources = List.of(path("x + 0", "x"), path("sin(x) + 0", "sin(x)"),
            path("cos(x) + 0", "cos(x)"));
        var settings = new DiscoverySettings(false, 7, 3, CandidateProofStatus.OBSERVED);
        var positiveControl = new RuleCandidateMiner(new KnownRuleRepository(), (left, right) -> true);
        assertFalse(positiveControl.mine(sources, settings).isEmpty());
        var refuted = new RuleCandidateMiner(new KnownRuleRepository(), new TypedBackend(OracleValidationStatus.DISAGREE));
        assertTrue(refuted.mine(sources, settings).isEmpty());
        assertTrue(refuted.mineFromSinglePathForValidatedSchema(sources.getFirst()).isEmpty());
    }

    @Test
    void symbolicEqualityCannotEraseUnresolvedPremisesOrPartialDomains() {
        var solver = new SymPyEquivalenceService();
        var validator = new CandidateValidator(solver);
        assertEquals(OracleValidationStatus.AGREE, solver.validateEquivalence("A^0", "1").status());
        assertEquals(EXAMPLES, validator.proofStatus(pattern("A^0", "1")));
        assertFalse(validator.proofStatus(pattern("0^0", "1")).atLeast(SYMBOLIC));
        assertEquals(EXAMPLES, validator.proofStatus(pattern("A^0 + A", "1 + A")));
        assertEquals(EXAMPLES, validator.proofStatus(new GeneralizedPattern("A*A", "B", Map.of(), List.of("B = A^2"))));
        var exact = new CandidateValidator(new TypedBackend(OracleValidationStatus.AGREE));
        assertEquals(EXAMPLES, exact.proofStatus(pattern("A/A", "1")));
        assertEquals(EXAMPLES, exact.proofStatus(new GeneralizedPattern("A*A", "B", Map.of(), List.of("B = A^2"))));
        assertEquals(EXAMPLES, exact.proofStatus(new GeneralizedPattern("A*0", "0", Map.of(), List.of(), Map.of("A", List.of("1/x")))));
    }

    private static GeneralizedPattern pattern(String left, String right) {
        return new GeneralizedPattern(left, right, Map.of(), List.of());
    }

    private static SuccessfulTransformationPath path(String left, String right) {
        return new SuccessfulTransformationPath(left, right, List.of(left, right), List.of("observed-step"),
            new ExpressionScore(10, 4, 1, 2, 0), new ExpressionScore(1, 1, 0, 1, 0),
            true, "verified source observation", Map.of());
    }

    private record TypedBackend(OracleValidationStatus status) implements EquivalenceService, OracleValidator {
        @Override
        public boolean areEquivalent(String left, String right) {
            return true;
        }

        @Override
        public String evidence(String left, String right) {
            return "SymPy diagnostics";
        }

        @Override
        public OracleValidation validateEquivalence(String left, String right) {
            return new OracleValidation(status, "typed oracle result");
        }
    }
}
