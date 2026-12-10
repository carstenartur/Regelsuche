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
            bound.add(256); bound.word(region.id());
            if (region instanceof BinaryPowerLoop power) bound.add(2L * power.exponent().bitLength());
            if (region instanceof FreshScratchCalls scratch) for (var invocation : scratch.invocations()) {
                bound.items(invocation.accesses().size());
                for (var access : invocation.accesses()) { bound.items(access.cells().size()); bound.add(64L + 12L * access.cells().size()); }
            }
            if (region instanceof EffectSequence effects) for (var event : effects.body().events()) {
                bound.add(128);
                if (event instanceof EffectPreservingReuse.Snapshot snapshot) { bound.word(snapshot.output()); bound.word(snapshot.version()); }
                else if (event instanceof EffectPreservingReuse.Compute compute) {
                    bound.word(compute.output()); bound.word(compute.operation()); bound.words(compute.arguments());
                } else if (event instanceof EffectPreservingReuse.Effect effect) {
                    bound.word(effect.occurrence()); bound.words(effect.arguments());
                } else if (event instanceof EffectPreservingReuse.Copy copy) { bound.word(copy.output()); bound.word(copy.previous()); }
            }
            if (region instanceof ConcatConsumption concat) for (var segment : concat.input().segments()) {
                bound.add(128); bound.word(segment.version());
            }
            if (region instanceof RationalOutputs rational) {
                bound.word(rational.variable());
                if (rational.modulus() instanceof ExplicitModulus known) bound.add(2L * known.value().bitLength());
                else bound.word(((RuntimeModulus) rational.modulus()).variable());
                for (var output : rational.outputs()) {
                    bound.add(128); bound.word(output.id()); bound.polynomial(output.numerator()); bound.polynomial(output.denominator());
                }
            }
        }
        for (Claim claim : source.claims()) { bound.add(256); bound.word(claim.region()); bound.word(claim.provenance()); }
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
