package de.regelsuche.discovery.program;

import static de.regelsuche.discovery.program.ProgramPlan.*;
import static de.regelsuche.discovery.program.ProgramPlanDomainTest.*;
import static org.junit.jupiter.api.Assertions.*;

import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Independent executions of original programs and the targets returned by the direct domain runner. */
class ProgramPlanDomainSemanticsTest {
    @Test void publicPowerPlansPreserveNonassociativeAliasingAndThrowingOperationTraces() {
        for (int exponent : new int[]{0, 1, 7, 15, 63, 511, 1024}) {
            var source = new BinaryPowerLoop("state-machine", BigInteger.valueOf(exponent), true);
            var alternative = selected(source);
            assertEquals(Admission.MODEL_IDENTITY, alternative.admission());
            var target = assertInstanceOf(PowerRuns.class, alternative.target());
            for (int throwAt = -1; throwAt < 12; throwAt++)
                assertEquals(powerTrace(source, null, throwAt), powerTrace(source, target, throwAt));
        }
    }

    @Test void anOmittedPowerOperationIsRejectedByIndependentReplay() {
        var source = new BinaryPowerLoop("ordered-fold", BigInteger.valueOf(511), true);
        var original = selected(source);
        var changed = changedTarget(original, new PowerRuns(List.of()));
        assertFalse(ProgramPlanPlanner.verify(input(source, List.of()), changed, LIMITS).accepted());
        assertNotEquals(powerTrace(source, null, -1), powerTrace(source, new PowerRuns(List.of()), -1));
    }

    private static String powerTrace(BinaryPowerLoop source, PowerRuns target, int throwAt) {
        var machine = new ObservableMachine(throwAt);
        try {
            if (target == null) {
                for (BigInteger e = source.exponent(); e.signum() != 0; e = e.shiftRight(1)) machine.step(e.testBit(0));
            } else {
                for (var run : target.runs()) for (int i = 0; i < run.repetitions(); i++) machine.step(run.multiply());
            }
            return machine.trace + "=" + machine.result[0] + "," + machine.base[0];
        } catch (IllegalStateException failure) {
            return machine.trace + failure.getMessage();
        }
    }

    private static final class ObservableMachine {
        private final int throwAt;
        private final StringBuilder trace = new StringBuilder();
        private int calls;
        private int[] result = {1};
        private final int[] base = {3};

        ObservableMachine(int throwAt) { this.throwAt = throwAt; }
        void step(boolean multiply) {
            if (multiply) {
                observe("m");
                result[0] = result[0] * 5 - base[0];
                if ((calls & 1) == 0) result = base;
            }
            observe("s");
            base[0] = base[0] * 3 + 7;
        }
        private void observe(String name) {
            trace.append(name).append(':').append(result[0]).append(',').append(base[0]).append(';');
            if (calls++ == throwAt) throw new IllegalStateException("operation-stop");
        }
    }

    @Test void blockLocalsPreserveIndependentIntAndLongArrayFoldsIncludingOverflow() {
        for (var scalar : OrderedScalarReduction.Scalar.values()) for (int terms : new int[]{0, 1, 7}) {
            var source = reduction(scalar, terms);
            var target = assertInstanceOf(ScalarLocals.class, selected(source).target());
            assertEquals(List.of(OrderedScalarReduction.Axis.BLOCK, OrderedScalarReduction.Axis.TERM), target.order());
            assertArrayEquals(arrayFold(source), localFold(source));
        }
    }

    @Test void aWrongScalarScheduleDoesNotPassTheModelVerifier() {
        var source = reduction(OrderedScalarReduction.Scalar.INT64, 7);
        var forged = changedTarget(selected(source), new ScalarLocals(source.order()));
        assertFalse(ProgramPlanPlanner.verify(input(source, assumptions(source)), forged, LIMITS).accepted());
    }

    private static long[] arrayFold(ArrayReduction source) {
        long[] cells = new long[source.blocks() * source.lanes()];
        for (int term = 0; term < source.terms(); term++) for (int block = 0; block < source.blocks(); block++)
            for (int lane = 0; lane < source.lanes(); lane++) {
                int cell = block * source.lanes() + lane;
                cells[cell] = update(cells[cell], cell, term, source.scalar());
            }
        return cells;
    }

    private static long[] localFold(ArrayReduction source) {
        long[] cells = new long[source.blocks() * source.lanes()];
        for (int block = 0; block < source.blocks(); block++) {
            long first = 0, second = 0;
            for (int term = 0; term < source.terms(); term++) {
                first = update(first, 2 * block, term, source.scalar());
                second = update(second, 2 * block + 1, term, source.scalar());
            }
            cells[2 * block] = first;
            cells[2 * block + 1] = second;
        }
        return cells;
    }

    private static long update(long value, int cell, int term, OrderedScalarReduction.Scalar scalar) {
        long next = value * 6364136223846793005L + cell * 17L - term * 97L + Long.MAX_VALUE;
        return scalar == OrderedScalarReduction.Scalar.INT32 ? (int) next : next;
    }

    @Test void scratchReusePreservesEveryReadAcrossInitiallyPoisonedAndRepeatedBorrows() {
        var source = scratch();
        var target = assertInstanceOf(ScratchBuffer.class, selected(source).target());
        assertEquals(List.of(1), target.resetCells());
        assertEquals(scratchReads(source, null), scratchReads(source, target));
        var missingReset = new ScratchBuffer(List.of());
        assertNotEquals(scratchReads(source, null), scratchReads(source, missingReset));
        assertFalse(ProgramPlanPlanner.verify(input(source, assumptions(source)),
                changedTarget(selected(source), missingReset), LIMITS).accepted());
    }

    private static List<Integer> scratchReads(FreshScratchCalls source, ScratchBuffer target) {
        var observations = new ArrayList<Integer>();
        int[] shared = new int[source.cells()];
        Arrays.fill(shared, 947);
        for (int invocation = 0; invocation < source.invocations().size(); invocation++) {
            int[] storage = target == null ? new int[source.cells()] : shared;
            if (target != null) for (int cell : target.resetCells()) storage[cell] = 0;
            replayBorrow(source, invocation, storage, observations);
        }
        return observations;
    }

    private static void replayBorrow(FreshScratchCalls source, int invocation, int[] storage, List<Integer> observations) {
        for (var access : source.invocations().get(invocation).accesses()) for (int cell : access.cells()) {
            if (access.write()) storage[cell] = invocation * 37 + cell + 1;
            else observations.add(storage[cell]);
        }
    }

    @Test void effectReusePreservesCallbackOrderThrowingPrefixesAndDetachedOutputs() {
        var source = effects();
        var target = assertInstanceOf(ReusedValues.class, selected(source).target());
        for (int throwAt = -1; throwAt < 2; throwAt++)
            assertEquals(effectObservation(source.body(), throwAt), effectObservation(target.body(), throwAt));
        var events = new ArrayList<>(target.body().events());
        events.remove(1);
        var missingAudit = new ReusedValues(new EffectPreservingReuse.Program(events));
        assertFalse(ProgramPlanPlanner.verify(input(source, assumptions(source)),
                changedTarget(selected(source), missingAudit), LIMITS).accepted());
        assertNotEquals(effectObservation(source.body(), -1), effectObservation(missingAudit.body(), -1));
    }

    private static String effectObservation(EffectPreservingReuse.Program body, int throwAt) {
        var values = new LinkedHashMap<String, int[]>();
        var observations = new StringBuilder();
        int callbacks = 0;
        for (var event : body.events()) {
            if (event instanceof EffectPreservingReuse.Effect effect) {
                observations.append(effect.occurrence()).append(Arrays.toString(values.get(effect.arguments().getFirst())));
                if (callbacks++ == throwAt) return observations + ":callback-threw";
            } else executePureEvent(event, values);
        }
        assertNotSame(values.get("parsed-1"), values.get("parsed-2"));
        int first = values.get("parsed-1")[0];
        values.get("parsed-2")[0]++;
        assertEquals(first, values.get("parsed-1")[0]);
        return observations + Arrays.toString(values.get("parsed-1")) + Arrays.toString(values.get("parsed-2"));
    }

    private static void executePureEvent(EffectPreservingReuse.Event event, Map<String, int[]> values) {
        if (event instanceof EffectPreservingReuse.Snapshot snapshot)
            values.put(snapshot.output(), new int[]{17, 91});
        else if (event instanceof EffectPreservingReuse.Compute compute)
            values.put(compute.output(), new int[]{Arrays.hashCode(values.get(compute.arguments().getFirst()))});
        else if (event instanceof EffectPreservingReuse.Copy copy)
            values.put(copy.output(), values.get(copy.previous()).clone());
        else fail("unexpected pure event " + event);
    }

    @Test void segmentedConsumptionPreservesBytesOffsetsVersionsAndStatefulConsumerOutput() {
        var source = concat();
        var target = assertInstanceOf(StreamedSegments.class, selected(source).target());
        Map<String, byte[]> bytes = byteVersions();
        var original = new ByteArrayOutputStream();
        for (var segment : source.input().segments())
            original.write(bytes.get(segment.version()), segment.offset(), segment.length());
        assertEquals(consume(List.of(original.toByteArray())), consume(chunks(target.input(), bytes)));
        var segments = new ArrayList<>(target.input().segments());
        var first = segments.getFirst();
        segments.set(0, new ByteSequenceSegments.Segment("header-v2", first.capacity(), first.offset(), first.length()));
        var wrongVersion = new StreamedSegments(new ByteSequenceSegments.Input(segments));
        assertNotEquals(consume(chunks(source.input(), bytes)), consume(chunks(wrongVersion.input(), bytes)));
        assertFalse(ProgramPlanPlanner.verify(input(source, assumptions(source)),
                changedTarget(selected(source), wrongVersion), LIMITS).accepted());
    }

    private static Map<String, byte[]> byteVersions() {
        Map<String, byte[]> result = Map.of("header-v1", new byte[16], "header-v2", new byte[16], "payload-v1", new byte[32]);
        for (byte[] values : result.values()) for (int i = 0; i < values.length; i++) values[i] = (byte) (i * 13 + 19);
        result.get("header-v2")[3]++;
        return result;
    }

    private static List<byte[]> chunks(ByteSequenceSegments.Input input, Map<String, byte[]> bytes) {
        return input.segments().stream().map(s -> Arrays.copyOfRange(bytes.get(s.version()), s.offset(), s.offset() + s.length())).toList();
    }

    private static long consume(List<byte[]> chunks) {
        long state = 7;
        for (byte[] chunk : chunks) for (byte value : chunk) state = 31 * state + value;
        return state;
    }
}
