package de.regelsuche.discovery.program;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import static de.regelsuche.discovery.program.ProgramPlan.*;

/** Structural accounting and source premises shared by proposal construction and independent replay. */
final class ProgramPlanCosts {
    private ProgramPlanCosts() { }

    static long inspect(ProgramPlan source, CertificateWork work) {
        long cells = 1;
        for (Region region : source.regions()) {
            work.charge(1L + region.id().length()); cells += 8;
            if (region instanceof BinaryPowerLoop power) work.charge(1L + power.exponent().bitLength());
            if (region instanceof FreshScratchCalls scratch) {
                for (var borrower : scratch.invocations()) {
                    work.charge(1); cells++;
                    for (var access : borrower.accesses()) {
                        work.charge(1L + access.cells().size()); cells += 1L + access.cells().size();
                        work.cells(cells);
                    }
                }
            }
            if (region instanceof EffectSequence effects) cells += events(effects.body(), work);
            if (region instanceof ConcatConsumption concat) cells += segments(concat.input(), work);
            if (region instanceof RationalOutputs rational) cells += RationalProgramPlans.inspect(rational, work);
            work.cells(cells);
        }
        for (Claim claim : source.claims()) {
            work.charge(1L + claim.region().length() + claim.provenance().length()); cells += 4;
            Region region = source.regions().stream().filter(r -> r.id().equals(claim.region())).findFirst().orElseThrow();
            work.charge(source.regions().size());
            if (!required(region).contains(claim.obligation())) throw new IllegalArgumentException("UNRELATED_PROGRAM_CLAIM");
        }
        work.cells(cells);
        return cells;
    }

    static long targetCells(Target target, CertificateWork work) {
        if (target instanceof PowerRuns power) { work.charge(power.runs().size()); return 2L + 3L * power.runs().size(); }
        if (target instanceof ScalarLocals) return 4;
        if (target instanceof ScratchBuffer scratch) { work.charge(scratch.resetCells().size()); return 2L + scratch.resetCells().size(); }
        if (target instanceof ReusedValues reused) return events(reused.body(), work);
        if (target instanceof SharedDenominator shared) return RationalProgramPlans.targetCells(shared, work);
        return segments(((StreamedSegments) target).input(), work);
    }

    private static long events(EffectPreservingReuse.Program body, CertificateWork work) {
        long cells = 1;
        for (var event : body.events()) {
            work.charge(1); cells += 4;
            if (event instanceof EffectPreservingReuse.Snapshot snapshot) {
                words(List.of(snapshot.output(), snapshot.version()), work);
            } else if (event instanceof EffectPreservingReuse.Compute compute) {
                words(List.of(compute.output(), compute.operation()), work); words(compute.arguments(), work);
                cells += compute.arguments().size();
            } else if (event instanceof EffectPreservingReuse.Effect effect) {
                words(List.of(effect.occurrence()), work); words(effect.arguments(), work); cells += effect.arguments().size();
            } else if (event instanceof EffectPreservingReuse.Copy copy) words(List.of(copy.output(), copy.previous()), work);
            work.cells(cells);
        }
        return cells;
    }
    private static void words(List<String> values, CertificateWork work) {
        for (String value : values) { work.charge(1L + value.length()); text(value); }
    }
    private static long segments(ByteSequenceSegments.Input input, CertificateWork work) {
        for (var segment : input.segments()) { work.charge(5L + segment.version().length()); text(segment.version()); }
        return 1L + 5L * input.segments().size();
    }

    static Cost cost(Region source, Target target, CertificateWork work) {
        work.charge(1);
        if (source instanceof BinaryPowerLoop power) return power(power, target, work);
        if (source instanceof ArrayReduction reduction) return reduction(reduction, target);
        if (source instanceof FreshScratchCalls scratch) return scratch(scratch, target, work);
        if (source instanceof EffectSequence effects) return effects(effects, target, work);
        if (source instanceof RationalOutputs rational) return RationalProgramPlans.cost(rational, (SharedDenominator) target, work);
        return concat((ConcatConsumption) source, target, work);
    }

    private static Cost power(BinaryPowerLoop power, Target target, CertificateWork work) {
        long bits = power.exponent().bitLength(), operations = bits + power.exponent().bitCount();
        if (target == null) return new Cost(operations, 3 * bits + 1, 0, 0, 0, 0, 8);
        var runs = ((PowerRuns) target).runs(); work.charge(runs.size());
        return new Cost(operations, 2 * bits + runs.size(), 0, 0, 0, 0, 2 + 3L * runs.size());
    }

    private static Cost reduction(ArrayReduction reduction, Target target) {
        long cells = (long) reduction.blocks() * reduction.lanes(), updates = cells * reduction.terms();
        return target == null ? new Cost(updates, 0, 2 * updates + 2 * cells, 1, cells, 0, 8)
            : new Cost(updates, 0, cells, 0, 0, 0, 8 + reduction.lanes());
    }

    private static Cost scratch(FreshScratchCalls scratch, Target target, CertificateWork work) {
        long accesses = 0;
        for (var invocation : scratch.invocations()) for (var access : invocation.accesses()) {
            work.charge(1L + access.cells().size()); accesses += access.cells().size();
        }
        long calls = scratch.invocations().size();
        return target == null ? new Cost(0, calls, accesses, calls, calls * scratch.cells(), 0, 4)
            : new Cost(0, calls, accesses + calls * ((ScratchBuffer) target).resetCells().size(),
                1, scratch.cells(), 0, 6);
    }

    private static Cost effects(EffectSequence effects, Target target, CertificateWork work) {
        var body = target == null ? effects.body() : ((ReusedValues) target).body();
        long operations = 0, controls = 0, allocations = 0, copies = 0, reads = 0;
        for (var event : body.events()) {
            work.charge(1);
            if (event instanceof EffectPreservingReuse.Compute) { operations++; allocations++; }
            if (event instanceof EffectPreservingReuse.Copy) { allocations++; copies += effects.resultCells(); }
            if (event instanceof EffectPreservingReuse.Effect) controls++;
            if (event instanceof EffectPreservingReuse.Snapshot) reads++;
        }
        return new Cost(operations, controls, reads, allocations, allocations * effects.resultCells(), copies, body.events().size());
    }

    private static Cost concat(ConcatConsumption concat, Target target, CertificateWork work) {
        var input = target == null ? concat.input() : ((StreamedSegments) target).input();
        long length = 0;
        for (var segment : input.segments()) { work.charge(1); length += segment.length(); }
        return target == null ? new Cost(0, 2, 0, 1, length, length, 4)
            : new Cost(0, input.segments().size(), 0, 0, 0, 0, 2L * input.segments().size());
    }

    static List<Requirement> requirements(ProgramPlan plan, Region region, CertificateWork work) {
        var result = new ArrayList<Requirement>();
        for (Obligation obligation : required(region)) {
            Requirement value = new Requirement(obligation, Status.OPEN, "");
            for (Claim claim : plan.claims()) {
                work.charge(1L + claim.region().length());
                if (claim.region().equals(region.id()) && claim.obligation() == obligation)
                    value = new Requirement(obligation, claim.assertion() == Assertion.ASSUMED ? Status.ASSUMED : Status.VIOLATED,
                        claim.provenance());
            }
            result.add(value);
        }
        return List.copyOf(result);
    }

    static EnumSet<Obligation> required(Region region) {
        if (region instanceof BinaryPowerLoop) return EnumSet.noneOf(Obligation.class);
        if (region instanceof ArrayReduction) return EnumSet.of(Obligation.TOTAL_BOUNDED_ACCESSES,
            Obligation.STABLE_INPUTS_AND_BOUNDS, Obligation.EXCLUSIVE_DISJOINT_OUTPUT,
            Obligation.NO_OTHER_OBSERVABLE_EFFECTS, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        if (region instanceof FreshScratchCalls) return EnumSet.of(Obligation.COMPLETE_ACCESS_TRACE,
            Obligation.PRIVATE_NONESCAPING_STORAGE, Obligation.NONOVERLAPPING_BORROWS,
            Obligation.STORAGE_IDENTITY_UNOBSERVED, Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        if (region instanceof EffectSequence) return EnumSet.of(Obligation.COMPLETE_STATE_SNAPSHOTS,
            Obligation.PURE_TOTAL_COMPUTATIONS, Obligation.FRESH_VALUE_COPY, Obligation.STORAGE_IDENTITY_UNOBSERVED,
            Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
        if (region instanceof RationalOutputs rational) return rational.modulus() instanceof ExplicitModulus
            ? EnumSet.of(Obligation.UNIT_DENOMINATORS)
            : EnumSet.of(Obligation.UNIT_DENOMINATORS, Obligation.RUNTIME_MODULUS_MATCHES_PLAN);
        return EnumSet.of(Obligation.COMPLETE_STATE_SNAPSHOTS, Obligation.CHUNK_INVARIANT_CONSUMER,
            Obligation.RETAINED_CHECKS_AND_EFFECTS, Obligation.STORAGE_IDENTITY_UNOBSERVED,
            Obligation.ALLOCATION_FAILURES_UNOBSERVABLE);
    }
}
