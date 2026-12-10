package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EffectPreservingReuseTest {
    private static final IterationLimits LIMITS = new IterationLimits(100_000, 10_000, 5_000);

    private static Program source(String secondState) {
        return new Program(List.of(new Snapshot("a", "private-input-v1"), new Snapshot("k", "constants-v1"),
                new Effect("policy-1", List.of()), new Compute("first", "sha256-source", List.of("a", "k")),
                new Effect("policy-2", List.of()), new Snapshot("b", "private-input-v1"),
                new Snapshot("l", secondState), new Effect("policy-3", List.of()),
                new Compute("second", "sha256-source", List.of("b", "l"))));
    }

    @Test void retainsOpaqueEffectsIncludingEveryThrowingPrefixAndFreshResults() throws Exception {
        var source = source("constants-v1");
        var checked = EffectPreservingReuse.search(source, LIMITS, () -> false);
        var proof = checked.value().orElseThrow();
        assertEquals(1, proof.reusedComputations());
        for (int failAt = 0; failAt <= 3; failAt++) {
            var before = execute(source, failAt);
            var after = execute(proof.target(), failAt);
            assertEquals(before.effects(), after.effects());
            assertEquals(before.values().keySet(), after.values().keySet());
            for (String key : before.values().keySet()) assertArrayEquals(before.values().get(key), after.values().get(key));
            if (failAt == 0) {
                assertNotSame(after.values().get("first"), after.values().get("second"));
                after.values().get("first")[0] ^= 1;
                assertArrayEquals(before.values().get("second"), after.values().get("second"));
            }
        }
    }

    @Test void changedMutableConstantsAndInputVersionsCannotReuse() {
        var source = source("constants-v2");
        assertEquals(0, EffectPreservingReuse.search(source, LIMITS, () -> false).value().orElseThrow().reusedComputations());
        var forged = new ArrayList<>(source.events()); forged.set(8, new Copy("second", "first"));
        assertEquals("VALUE_OR_STATE_DEPENDENCY_CHANGED", EffectPreservingReuse.verify(source,
                new Program(forged), LIMITS, () -> false).reason());
        forged = new ArrayList<>(source("constants-v1").events());
        forged.set(5, new Snapshot("b", "modified-input"));
        assertEquals(0, EffectPreservingReuse.search(new Program(forged), LIMITS, () -> false)
                .value().orElseThrow().reusedComputations());
    }

    @Test void cannotElideOrMoveEffectsOrMoveSnapshotAcrossCallback() {
        var original = source("constants-v1");
        var target = new ArrayList<>(EffectPreservingReuse.search(original, LIMITS, () -> false)
                .value().orElseThrow().target().events());
        java.util.Collections.swap(target, 6, 7);
        assertEquals("SOURCE_EVENT_CHANGED", EffectPreservingReuse.verify(original, new Program(target), LIMITS, () -> false).reason());
        target.remove(7);
        assertEquals("EVENT_COUNT", EffectPreservingReuse.verify(original, new Program(target), LIMITS, () -> false).reason());
    }

    @Test void malformedAndOverBudgetProgramsNeverProduceReceipt() {
        assertTrue(EffectPreservingReuse.search(source("constants-v1"), LIMITS, () -> true).value().isEmpty());
        assertEquals("TERM_LIMIT", EffectPreservingReuse.search(source("constants-v1"),
                new IterationLimits(100_000, 2, 5_000), () -> false).reason());
        assertEquals("WORK_LIMIT", EffectPreservingReuse.search(source("constants-v1"),
                new IterationLimits(1, 10_000, 5_000), () -> false).reason());
        assertEquals("INPUT_BEFORE_DEFINITION", EffectPreservingReuse.search(new Program(List.of(
                new Compute("a", "hash", List.of("missing")))), LIMITS, () -> false).reason());
        assertEquals("DUPLICATE_VALUE_OCCURRENCE", EffectPreservingReuse.search(new Program(List.of(
                new Snapshot("a", "v1"), new Snapshot("a", "v2"))), LIMITS, () -> false).reason());
    }

    @Test void exactBoundaryIncludesIndependentVerification() {
        var original = source("constants-v1");
        long work = EffectPreservingReuse.search(original, LIMITS, () -> false).work();
        assertTrue(EffectPreservingReuse.search(original, LIMITS.withMaximumWork(work), () -> false).value().isPresent());
        assertTrue(EffectPreservingReuse.search(original, LIMITS.withMaximumWork(work - 1), () -> false).value().isEmpty());
    }

    private record Run(Map<String, byte[]> values, List<String> effects) { }
    private static Run execute(Program program, int failAt) throws Exception {
        var values = new HashMap<String, byte[]>(); var effects = new ArrayList<String>();
        for (Event event : program.events()) {
            if (event instanceof Snapshot read) values.put(read.output(), read.version().getBytes(StandardCharsets.UTF_8));
            else if (event instanceof Compute compute) {
                var digest = MessageDigest.getInstance("SHA-256");
                for (String input : compute.arguments()) digest.update(values.get(input));
                values.put(compute.output(), digest.digest());
            } else if (event instanceof Copy copy) values.put(copy.output(), values.get(copy.previous()).clone());
            else if (event instanceof Effect effect) {
                effects.add(effect.occurrence()); if (effects.size() == failAt) break;
            }
        }
        return new Run(values, effects);
    }
}
