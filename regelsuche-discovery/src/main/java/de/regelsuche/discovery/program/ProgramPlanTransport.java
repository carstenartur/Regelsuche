package de.regelsuche.discovery.program;

import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import java.util.List;
import static de.regelsuche.discovery.program.ProgramPlan.*;

/** Conservative encoding bound checked before Jackson can materialize a large Java input. */
final class ProgramPlanTransport {
    private long size = 512;
    private ProgramPlanTransport() { }
    static void check(ProgramPlan source) {
        var bound = new ProgramPlanTransport();
        for (Region region : source.regions()) {
            bound.region(region);
        }
        for (Claim claim : source.claims()) {
            bound.add(256); bound.word(claim.region()); bound.word(claim.provenance());
        }
    }
    private void region(Region region) {
        add(256); word(region.id());
        if (region instanceof BinaryPowerLoop power) add(2L * power.exponent().bitLength());
        if (region instanceof FreshScratchCalls scratch) scratch(scratch);
        if (region instanceof EffectSequence effects) effects(effects);
        if (region instanceof ConcatConsumption concat) concat(concat);
        if (region instanceof RationalOutputs rational) rational(rational);
    }
    private void scratch(FreshScratchCalls scratch) {
        for (var invocation : scratch.invocations()) {
            items(invocation.accesses().size());
            for (var access : invocation.accesses()) {
                items(access.cells().size()); add(64L + 12L * access.cells().size());
            }
        }
    }
    private void effects(EffectSequence effects) {
        for (var event : effects.body().events()) {
            add(128); event(event);
        }
    }
    private void event(EffectPreservingReuse.Event event) {
        if (event instanceof EffectPreservingReuse.Snapshot snapshot) { word(snapshot.output()); word(snapshot.version()); }
        else if (event instanceof EffectPreservingReuse.Compute compute) {
            word(compute.output()); word(compute.operation()); words(compute.arguments());
        } else if (event instanceof EffectPreservingReuse.Effect effect) {
            word(effect.occurrence()); words(effect.arguments());
        } else if (event instanceof EffectPreservingReuse.Copy copy) { word(copy.output()); word(copy.previous()); }
    }
    private void concat(ConcatConsumption concat) {
        for (var segment : concat.input().segments()) {
            add(128); word(segment.version());
        }
    }
    private void rational(RationalOutputs rational) {
        word(rational.variable());
        if (rational.modulus() instanceof ExplicitModulus known) add(2L * known.value().bitLength());
        else word(((RuntimeModulus) rational.modulus()).variable());
        for (var output : rational.outputs()) {
            add(128); word(output.id()); polynomial(output.numerator()); polynomial(output.denominator());
        }
    }
    private void words(List<String> values) { items(values.size()); for (String value : values) word(value); }
    private void polynomial(List<Coefficient> values) {
        for (var value : values) add(64L + 2L * (value.real().bitLength() + value.imaginary().bitLength()));
    }
    private void items(int count) { if (count > MAX_ITEMS) throw new IllegalArgumentException("PROGRAM_ITEMS"); add(count); }
    private void word(String value) { text(value); add(3L + 6L * value.length()); }
    private void add(long count) {
        size += count;
        if (size > ProgramPlanJson.MAX_INPUT_CHARACTERS) throw new IllegalArgumentException("PROGRAM_PAYLOAD_LIMIT");
    }
}
