package de.regelsuche.discovery.program;

import static de.regelsuche.discovery.program.ProgramPlan.*;
import static de.regelsuche.discovery.program.ProgramPlanDomainTest.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.discovery.domain.DomainDiscoveryRunner;
import de.regelsuche.discovery.domain.DiscoveryDomain.DiscoveryBudget;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.math.algorithms.planning.ScratchReuse;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProgramPlanTransportTest {
    @Test void allFiveOriginalFamiliesRoundTripAndYieldDeterministicEvidence() {
        var sources = new ArrayList<>(conditionalSources());
        sources.add(new BinaryPowerLoop("public-loop", BigInteger.valueOf(511), true));
        for (Region region : sources) {
            var source = input(region, assumptions(region));
            String encoded = ProgramPlanJson.encode(source);
            assertEquals(source, ProgramPlanJson.decode(encoded));
            assertEquals(encoded, ProgramPlanJson.encode(ProgramPlanJson.decode(encoded)));
            assertEquals(run(source).evidence().toCanonicalJson(), run(source).evidence().toCanonicalJson());
        }
    }

    @Test void seedParserRejectsUnknownTypesPropertiesTrailingValuesAndScalarCoercion() {
        String encoded = ProgramPlanJson.encode(input(new BinaryPowerLoop("public-loop", BigInteger.valueOf(511), true), List.of()));
        List<String> invalid = List.of("null", encoded + "{}", encoded.replace("binary-power-loop", "java.lang.Runtime"),
                encoded.replace("\"publicControl\":true", "\"publicControl\":\"true\""),
                encoded.replace("\"publicControl\":true", "\"publicControl\":null"),
                "{\"unrecognized\":true," + encoded.substring(1),
                encoded.replace("\"publicControl\":true", "\"publicControl\":true,\"publicControl\":false"));
        for (String payload : invalid) assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode(payload), payload);
    }

    @Test void fractionalCountsCannotSilentlyChangeTheRequestedOriginalProgram() {
        String encoded = ProgramPlanJson.encode(input(reduction(OrderedScalarReduction.Scalar.INT32, 7), List.of()));
        for (String fractional : List.of(encoded.replace("\"terms\":7", "\"terms\":7.75"),
                encoded.replace("\"blocks\":20", "\"blocks\":20.5"),
                encoded.replace("\"maximumWork\":200000", "\"maximumWork\":200000.25"))) {
            assertNotEquals(encoded, fractional);
            assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode(fractional));
        }
        String power = ProgramPlanJson.encode(input(new BinaryPowerLoop("exact-exponent", BigInteger.valueOf(511), true), List.of()));
        String fractionalPower = power.replace("\"exponent\":511", "\"exponent\":511.25");
        assertNotEquals(power, fractionalPower);
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode(fractionalPower));
    }

    @Test void malformedSeedCannotProduceASelectionThroughTheDirectRunner() {
        var budget = new DiscoveryBudget(8, 500, 5000, 128, 128, 10_000);
        assertThrows(IllegalArgumentException.class, () -> new DomainDiscoveryRunner().run("invalid-program",
                new ProgramPlanDiscoveryDomain(), seed("{}"), budget));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.decode(null));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.encode(null));
        assertThrows(IllegalArgumentException.class,
                () -> ProgramPlanJson.decode(" ".repeat(ProgramPlanJson.MAX_INPUT_CHARACTERS + 1)));
    }

    @Test void claimsCannotReferToMissingRegionsDuplicateObligationsOrDifferentFamilies() {
        var source = scratch();
        var claim = assumptions(source).getFirst();
        assertThrows(IllegalArgumentException.class, () -> input(source, List.of(claim, claim)));
        assertThrows(IllegalArgumentException.class, () -> input(source,
                List.of(new Claim("missing", claim.obligation(), Assertion.ASSUMED, "external-contract"))));
        var unrelated = input(source, List.of(new Claim(source.id(), Obligation.CHUNK_INVARIANT_CONSUMER,
                Assertion.ASSUMED, "wrong-family-contract")));
        var result = run(unrelated);
        assertTrue(result.selectedCertificate().isEmpty());
        assertTrue(result.evidence().toCanonicalJson().contains("UNRELATED_PROGRAM_CLAIM"));
    }

    @Test void programBoundsAreCheckedBeforePlanningOrAllocation() {
        var source = new BinaryPowerLoop("bounded-loop", BigInteger.ONE, true);
        assertThrows(IllegalArgumentException.class, () -> input(new BinaryPowerLoop("bad name", BigInteger.ONE, true), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new BinaryPowerLoop("negative", BigInteger.ONE.negate(), true));
        assertThrows(IllegalArgumentException.class, () -> new BinaryPowerLoop("too-large", BigInteger.ONE.shiftLeft(4096), true));
        assertThrows(IllegalArgumentException.class, () -> new ProgramPlan(List.of(source, source), List.of(), Weights.structural(), LIMITS));
        assertThrows(IllegalArgumentException.class, () -> new ProgramPlan(List.of(), List.of(), Weights.structural(), LIMITS));
        assertThrows(IllegalArgumentException.class, () -> new ProgramPlan(List.of(source), List.of(), Weights.structural(),
                new IterationLimits(50_000_001, 30_000, 10_000)));
    }

    @Test void oversizedNestedAccessAndEventArgumentsAreRejectedBeforeEncoding() {
        var tooManyAccesses = new FreshScratchCalls("oversized-accesses", 2, List.of(new ScratchReuse.Borrower(
                Collections.nCopies(MAX_ITEMS + 1, ScratchReuse.Access.write(0)))));
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.encode(input(tooManyAccesses, List.of())));
        var tooManyArguments = new EffectSequence("oversized-arguments", new EffectPreservingReuse.Program(List.of(
                new EffectPreservingReuse.Effect("callback", Collections.nCopies(MAX_ITEMS + 1, "argument")))), 1);
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.encode(input(tooManyArguments, List.of())));
    }

    @Test void cumulativeTransportLimitRejectsManyIndividuallyBoundedEvents() {
        var events = Collections.<EffectPreservingReuse.Event>nCopies(3000,
                new EffectPreservingReuse.Snapshot("result", "state-version"));
        var source = new EffectSequence("large-original", new EffectPreservingReuse.Program(events), 1);
        assertThrows(IllegalArgumentException.class, () -> ProgramPlanJson.encode(input(source, List.of())));
    }
}
