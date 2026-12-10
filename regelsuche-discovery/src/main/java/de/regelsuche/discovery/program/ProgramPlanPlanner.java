package de.regelsuche.discovery.program;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.math.algorithms.planning.ScratchReuse;
import de.regelsuche.math.algorithms.power.OrderedPowerTrace;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import static de.regelsuche.discovery.program.ProgramPlan.*;

/** Adapts original regions to existing checked kernels under one per-run resource account. */
public final class ProgramPlanPlanner {
    public record Diagnostic(int region, String reason) { }
    public record Baseline(int region, Cost cost) { }
    public record Analysis(List<Baseline> originals, List<Alternative> alternatives, List<Diagnostic> diagnostics, long work) {
        public Analysis { originals = List.copyOf(originals); alternatives = List.copyOf(alternatives); diagnostics = List.copyOf(diagnostics); }
    }
    public record Verification(boolean accepted, String reason, long work) { }
    private ProgramPlanPlanner() { }

    /** Independent public replay of untrusted transport; does not establish caller premises. */
    public static Verification verify(ProgramPlan source, Alternative alternative, IterationLimits limits) {
        var session = new Session(source, limits);
        return session.verify(alternative);
    }

    static final class Session {
        final ProgramPlan source;
        final CertificateWork work;
        private long retained;
        private boolean inspected;
        private String stopped;
        Session(ProgramPlan source, IterationLimits limits) {
            this.source = Objects.requireNonNull(source);
            work = new CertificateWork(limits, () -> Thread.currentThread().isInterrupted());
        }
        private void inspect() {
            if (!inspected) { retained = ProgramPlanCosts.inspect(source, work); inspected = true; }
            work.charge(0);
        }
        private IterationLimits remaining() { return work.remainingLimits(retained); }
        // A nested kernel must return its completed debit before the parent observes a stop.
        // Its remaining limits already carry the parent's deadline and storage allowance.
        private boolean cancelled() { return Thread.currentThread().isInterrupted(); }
        private void debit(long used, String reason, boolean accepted) {
            work.chargeCompleted(used); work.charge(0);
            if (!accepted) {
                if (reason.endsWith("LIMIT") || reason.equals("CANCELLED")) throw new CertificateWork.Stop(reason);
                throw new Rejected(reason);
            }
        }

        Analysis discover() {
            var alternatives = new ArrayList<Alternative>();
            var originals = new ArrayList<Baseline>();
            var diagnostics = new ArrayList<Diagnostic>();
            int current = -1;
            try {
                inspect();
                for (int i = 0; i < source.regions().size(); i++) {
                    current = i; work.charge(1);
                    Region region = source.regions().get(i);
                    Cost original = ProgramPlanCosts.cost(region, null, work);
                    originals.add(new Baseline(i, original)); retained += 8; work.cells(retained);
                    try {
                        Target target = propose(region);
                        retained += ProgramPlanCosts.targetCells(target, work) + 32;
                        work.cells(retained);
                        var alternative = new Alternative(i, target, original,
                            ProgramPlanCosts.cost(region, target, work), ProgramPlanCosts.requirements(source, region, work), rule(region));
                        alternatives.add(alternative);
                    } catch (Rejected rejected) { diagnostics.add(new Diagnostic(i, rejected.getMessage())); }
                }
                // Rank exact scores before adapting to the runner's bounded int objective.
                alternatives.sort((left, right) -> {
                    work.charge(30);
                    var leftGain = left.originalCost().score(source.weights()).subtract(left.targetCost().score(source.weights()));
                    var rightGain = right.originalCost().score(source.weights()).subtract(right.targetCost().score(source.weights()));
                    return rightGain.compareTo(leftGain);
                });
            } catch (CertificateWork.Stop stop) { stopped = stop.getMessage(); diagnostics.add(new Diagnostic(current, stopped)); }
            catch (IllegalArgumentException invalid) { stopped = invalid.getMessage(); diagnostics.add(new Diagnostic(current, stopped)); }
            return new Analysis(originals, alternatives, diagnostics, work.used());
        }

        private Target propose(Region region) {
            if (region instanceof BinaryPowerLoop power) {
                if (!power.publicControl()) throw new Rejected("CONTROL_IS_NOT_PUBLIC");
                var result = OrderedPowerTrace.specialize(power.exponent(), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.verified().isPresent());
                return new PowerRuns(result.verified().orElseThrow().plan().runs());
            }
            if (region instanceof ArrayReduction reduction) {
                var result = OrderedScalarReduction.search(reduction(reduction), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.verified().isPresent());
                return new ScalarLocals(result.verified().orElseThrow().plan().target().order());
            }
            if (region instanceof FreshScratchCalls scratch) {
                var result = ScratchReuse.search(scratch.cells(), scratch.invocations(), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.verified().isPresent());
                return new ScratchBuffer(result.verified().orElseThrow().plan().resetCells());
            }
            if (region instanceof EffectSequence effects) {
                var result = EffectPreservingReuse.search(effects.body(), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.value().isPresent());
                if (result.value().orElseThrow().reusedComputations() == 0) throw new Rejected("NO_REPEATED_VALUE");
                return new ReusedValues(result.value().orElseThrow().target());
            }
            if (region instanceof RationalOutputs rational) {
                return RationalProgramPlans.propose(rational, source.weights(), work, retained)
                    .orElseThrow(() -> new Rejected("NO_SHARED_RATIONAL_DENOMINATOR"));
            }
            var concat = (ConcatConsumption) region;
            var pieces = new ArrayList<ByteSequenceSegments.Segment>();
            for (var piece : concat.input().segments()) {
                work.charge(1L + piece.version().length());
                if (piece.length() == 0) continue;
                if (!pieces.isEmpty()) {
                    var previous = pieces.getLast();
                    work.charge(previous.version().length());
                    if (previous.version().equals(piece.version()) && previous.capacity() == piece.capacity()
                            && (long) previous.offset() + previous.length() == piece.offset()
                            && (long) previous.length() + piece.length() <= Integer.MAX_VALUE) {
                        pieces.set(pieces.size() - 1, new ByteSequenceSegments.Segment(previous.version(), previous.capacity(),
                            previous.offset(), previous.length() + piece.length()));
                        continue;
                    }
                }
                pieces.add(piece); work.cells(retained + 5L * pieces.size());
            }
            var target = new ByteSequenceSegments.Input(pieces);
            var result = ByteSequenceSegments.verify(concat.input(), target, remaining(), this::cancelled);
            debit(result.work(), result.reason(), result.value().isPresent());
            return new StreamedSegments(target);
        }

        Verification verify(Alternative alternative) {
            long start = work.used();
            if (stopped != null) return new Verification(false, stopped, 0);
            try {
                inspect(); Objects.requireNonNull(alternative);
                if (alternative.region() < 0 || alternative.region() >= source.regions().size()) throw new Rejected("SOURCE_REGION");
                Region region = source.regions().get(alternative.region());
                work.cells(retained + ProgramPlanCosts.targetCells(alternative.target(), work));
                if (!rule(region).equals(alternative.rule())
                        || !ProgramPlanCosts.requirements(source, region, work).equals(alternative.requirements()))
                    throw new Rejected("PREMISES_OR_RULE_CHANGED");
                check(region, alternative.target());
                if (!ProgramPlanCosts.cost(region, null, work).equals(alternative.originalCost())
                        || !ProgramPlanCosts.cost(region, alternative.target(), work).equals(alternative.targetCost()))
                    throw new Rejected("STRUCTURAL_COST_CHANGED");
                work.charge(0);
                return new Verification(true, "VERIFIED_MODEL_IDENTITY", work.used() - start);
            } catch (CertificateWork.Stop stop) {
                stopped = stop.getMessage();
                return new Verification(false, stopped, work.used() - start);
            } catch (Rejected | IllegalArgumentException | ClassCastException invalid) {
                return new Verification(false, invalid.getMessage(), work.used() - start);
            }
        }

        private void check(Region region, Target target) {
            if (region instanceof BinaryPowerLoop power && target instanceof PowerRuns runs) {
                if (!power.publicControl()) throw new Rejected("CONTROL_IS_NOT_PUBLIC");
                var result = OrderedPowerTrace.verify(power.exponent(), new OrderedPowerTrace.Plan(power.exponent(), runs.runs()),
                    remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.verified().isPresent());
            } else if (region instanceof ArrayReduction reduction && target instanceof ScalarLocals locals) {
                var original = reduction(reduction);
                var changed = new OrderedScalarReduction.Reduction(reduction.scalar(), reduction.lanes(), locals.order(),
                    OrderedScalarReduction.Storage.BLOCK_LOCALS);
                var plan = new OrderedScalarReduction.Plan(original, changed, EnumSet.allOf(OrderedScalarReduction.Guard.class));
                var result = OrderedScalarReduction.verify(original, plan, remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.verified().isPresent());
            } else if (region instanceof FreshScratchCalls scratch && target instanceof ScratchBuffer buffer) {
                var result = ScratchReuse.verify(new ScratchReuse.Plan(scratch.cells(), buffer.resetCells()),
                    scratch.invocations(), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.verified().isPresent());
            } else if (region instanceof EffectSequence effects && target instanceof ReusedValues reuse) {
                var result = EffectPreservingReuse.verify(effects.body(), reuse.body(), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.value().isPresent());
            } else if (region instanceof ConcatConsumption concat && target instanceof StreamedSegments segments) {
                var result = ByteSequenceSegments.verify(concat.input(), segments.input(), remaining(), this::cancelled);
                debit(result.work(), result.reason(), result.value().isPresent());
            } else if (region instanceof RationalOutputs rational && target instanceof SharedDenominator shared) {
                String invalid = RationalProgramPlans.verify(rational, shared, work,
                    retained + RationalProgramPlans.targetCells(shared, work));
                if (invalid != null) throw new Rejected(invalid);
            } else throw new Rejected("TARGET_FAMILY_DIFFERS");
        }
    }
    private static OrderedScalarReduction.Reduction reduction(ArrayReduction source) {
        return new OrderedScalarReduction.Reduction(source.scalar(), source.lanes(), source.order(), OrderedScalarReduction.Storage.PRIVATE_ARRAY);
    }
    private static String rule(Region region) {
        if (region instanceof BinaryPowerLoop) return "ordered-public-power/v1";
        if (region instanceof ArrayReduction) return "ordered-scalar-locals/v1";
        if (region instanceof FreshScratchCalls) return "private-scratch-reuse/v1";
        if (region instanceof EffectSequence) return "effect-preserving-reuse/v1";
        if (region instanceof RationalOutputs) return "common-rational-denominators/v1";
        return "segmented-byte-consumption/v1";
    }
    private static final class Rejected extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Rejected(String reason) { super(reason, null, false, false); }
    }
}
