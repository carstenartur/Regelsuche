package de.regelsuche.discovery.program;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.planning.ByteSequenceSegments;
import de.regelsuche.math.algorithms.planning.EffectPreservingReuse;
import de.regelsuche.math.algorithms.planning.OrderedScalarReduction;
import de.regelsuche.math.algorithms.planning.ScratchReuse;
import de.regelsuche.math.algorithms.power.OrderedPowerTrace;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorPlan;
import de.regelsuche.math.algorithms.polynomial.RationalDenominatorReduction.Coefficient;
import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** Original program descriptions, not desired rewrites or source-language purity certificates. */
public record ProgramPlan(List<Region> regions, List<Claim> claims, Weights weights, IterationLimits limits) {
    public static final int MAX_REGIONS = 32;
    public static final int MAX_ITEMS = 4096;
    public ProgramPlan {
        regions = bounded(regions, MAX_REGIONS); claims = bounded(claims, 512);
        Objects.requireNonNull(weights); Objects.requireNonNull(limits);
        if (regions.isEmpty() || limits.maximumWork() > 50_000_000L || limits.maximumTerms() > 1_000_000
                || limits.timeoutMillis() > 60_000) throw new IllegalArgumentException("PROGRAM_LIMIT");
        var ids = new HashSet<String>();
        for (Region region : regions) if (!ids.add(region.id())) throw new IllegalArgumentException("DUPLICATE_REGION");
        var entries = new HashSet<String>();
        for (Claim claim : claims) if (!ids.contains(claim.region())
                || !entries.add(claim.region() + ":" + claim.obligation()))
            throw new IllegalArgumentException("INVALID_PROGRAM_CLAIM");
    }

    /** These premises are never inferred from an arbitrary source name, final reference or hash. */
    public enum Obligation {
        /** Every bound, index, input read and finalizer is total on the transformed path. */
        TOTAL_BOUNDED_ACCESSES,
        /** Values, row references and bounds remain unchanged throughout the invocation. */
        STABLE_INPUTS_AND_BOUNDS,
        /** Output cells are disjoint from inputs and exclusively accessed by this invocation. */
        EXCLUSIVE_DISJOINT_OUTPUT,
        /** No callback, volatile access, visible intermediate state or private-array identity escapes. */
        NO_OTHER_OBSERVABLE_EFFECTS,
        /** Removed or changed allocation failures cannot be observed. */
        ALLOCATION_FAILURES_UNOBSERVABLE,
        /** Every possible read and every definite write on every relevant path is represented. */
        COMPLETE_ACCESS_TRACE,
        /** Storage never escapes to a field, retained alias, callback or another invocation. */
        PRIVATE_NONESCAPING_STORAGE,
        /** Each borrow has ended before another invocation can access the reused storage. */
        NONOVERLAPPING_BORROWS,
        /** Reference identity, locks, reachability and allocation timing are unobserved. */
        STORAGE_IDENTITY_UNOBSERVED,
        /** Equal versions mean stable complete contents, including all mutable computation dependencies. */
        COMPLETE_STATE_SNAPSHOTS,
        /** Operations are deterministic from their explicit inputs, total after retained checks, and effect-free. */
        PURE_TOTAL_COMPUTATIONS,
        /** Copy produces the same complete logical value in fresh detached storage without additional effects. */
        FRESH_VALUE_COPY,
        /** Consumer state and observations depend only on ordered bytes, including empty chunks. */
        CHUNK_INVARIANT_CONSUMER,
        /** All source null/range/overflow checks and effects retain their occurrence, order and throwing behavior. */
        RETAINED_CHECKS_AND_EFFECTS,
        /** Every original denominator a+b*u is a unit: gcd(a*a+b*b, modulus)=1, not merely nonzero. */
        UNIT_DENOMINATORS,
        /** The actual runtime modulus equals the exact proposed modulus in the selected denominator plan. */
        RUNTIME_MODULUS_MATCHES_PLAN
    }
    public enum Assertion { ASSUMED, VIOLATED }
    public enum Status { OPEN, ASSUMED, VIOLATED }
    public enum Admission { MODEL_IDENTITY, CALLER_CONTRACT, OPEN, REFUTED }
    public record Claim(String region, Obligation obligation, Assertion assertion, String provenance) {
        public Claim { name(region); Objects.requireNonNull(obligation); Objects.requireNonNull(assertion); text(provenance); }
    }
    public record Requirement(Obligation obligation, Status status, String provenance) {
        public Requirement { Objects.requireNonNull(obligation); Objects.requireNonNull(status); Objects.requireNonNull(provenance); }
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = BinaryPowerLoop.class, name = "binary-power-loop"),
        @JsonSubTypes.Type(value = ArrayReduction.class, name = "array-reduction"),
        @JsonSubTypes.Type(value = FreshScratchCalls.class, name = "fresh-scratch-calls"),
        @JsonSubTypes.Type(value = EffectSequence.class, name = "effect-sequence"),
        @JsonSubTypes.Type(value = ConcatConsumption.class, name = "concat-consumption"),
        @JsonSubTypes.Type(value = RationalOutputs.class, name = "rational-outputs")})
    public sealed interface Region permits BinaryPowerLoop, ArrayReduction, FreshScratchCalls,
            EffectSequence, ConcatConsumption, RationalOutputs { String id(); }

    /** Exact low-bit-first loop: optional result multiply, then base square, including the final square. */
    public record BinaryPowerLoop(String id, BigInteger exponent, boolean publicControl) implements Region {
        public BinaryPowerLoop {
            name(id); Objects.requireNonNull(exponent);
            if (exponent.signum() < 0 || exponent.bitLength() > 4096) throw new IllegalArgumentException("POWER_LIMIT");
        }
    }
    /** A zero-created private accumulator array with independent lanes and the stated original axis order. */
    public record ArrayReduction(String id, OrderedScalarReduction.Scalar scalar, int lanes,
            List<OrderedScalarReduction.Axis> order, int terms, int blocks) implements Region {
        public ArrayReduction {
            name(id); Objects.requireNonNull(scalar); order = bounded(order, 2);
            if (lanes < 1 || lanes > 8 || terms < 0 || terms > MAX_ITEMS || blocks < 0 || blocks > MAX_ITEMS)
                throw new IllegalArgumentException("REDUCTION_LIMIT");
        }
    }
    /** Every invocation originally creates a fresh zero-filled array; no reset plan is accepted as input. */
    public record FreshScratchCalls(String id, int cells, List<ScratchReuse.Borrower> invocations) implements Region {
        public FreshScratchCalls {
            name(id); invocations = bounded(invocations, 128);
            if (cells < 1 || cells > MAX_ITEMS || invocations.isEmpty()) throw new IllegalArgumentException("SCRATCH_LIMIT");
        }
    }
    /** Original occurrence sequence; copied results have the stated uniform number of cells. */
    public record EffectSequence(String id, EffectPreservingReuse.Program body, int resultCells) implements Region {
        public EffectSequence {
            name(id); Objects.requireNonNull(body);
            if (body.events().size() > MAX_ITEMS || resultCells < 1 || resultCells > MAX_ITEMS)
                throw new IllegalArgumentException("EFFECT_LIMIT");
        }
    }
    /** One materialized concatenation followed by one consumption of its complete byte sequence. */
    public record ConcatConsumption(String id, ByteSequenceSegments.Input input) implements Region {
        public ConcatConsumption { name(id); Objects.requireNonNull(input); bounded(input.segments(), MAX_ITEMS); }
    }

    /** Independent dense Horner evaluations N_i(x) * inverse(D_i(x)), in the listed output order.
     * All coefficients belong to (Z/mZ)[u]/(u^2+1); no field or Java effect contract is implicit.
     */
    public record RationalOutputs(String id, String variable, List<RationalOutput> outputs, Modulus modulus,
            RationalWeights arithmeticWeights) implements Region {
        public RationalOutputs {
            name(id); name(variable); outputs = bounded(outputs, 16);
            Objects.requireNonNull(modulus); Objects.requireNonNull(arithmeticWeights);
            if (outputs.size() < 2) throw new IllegalArgumentException("RATIONAL_OUTPUT_LIMIT");
            var ids = new HashSet<String>();
            for (var output : outputs) if (!ids.add(output.id())) throw new IllegalArgumentException("DUPLICATE_OUTPUT");
        }
    }
    public record RationalOutput(String id, List<Coefficient> numerator, List<Coefficient> denominator) {
        public RationalOutput { name(id); numerator = RationalProgramPlans.polynomial(numerator);
            denominator = RationalProgramPlans.polynomial(denominator); }
    }
    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = ExplicitModulus.class, name = "explicit"),
        @JsonSubTypes.Type(value = RuntimeModulus.class, name = "runtime")})
    public sealed interface Modulus permits ExplicitModulus, RuntimeModulus { }
    public record ExplicitModulus(BigInteger value) implements Modulus {
        public ExplicitModulus { RationalProgramPlans.integer(value);
            if (value.compareTo(BigInteger.TWO) < 0) throw new IllegalArgumentException("RATIONAL_MODULUS"); }
    }
    /** An unbound original runtime modulus. Inference creates a visible equality guard, never a new assumption. */
    public record RuntimeModulus(String variable) implements Modulus { public RuntimeModulus { name(variable); } }
    /** Explicit uniform-by-default operation prices, shared by every original and candidate output. */
    public record RationalWeights(long addition, long multiplication, long square, long inversion) {
        public RationalWeights {
            for (long value : new long[]{addition, multiplication, square, inversion})
                if (value < 0 || value > 1_000_000) throw new IllegalArgumentException("RATIONAL_WEIGHT_LIMIT");
        }
        public static RationalWeights uniform() { return new RationalWeights(1, 1, 1, 1); }
    }
    /** Complete multioutput arithmetic counts, including all unchanged numerators and outputs. */
    public record RationalOperations(long additions, long multiplications, long squares, long inversions) {
        public RationalOperations {
            for (long value : new long[]{additions, multiplications, squares, inversions})
                if (value < 0 || value > 1_000_000) throw new IllegalArgumentException("RATIONAL_COUNT_LIMIT");
        }
        public long weighted(RationalWeights weights) {
            return additions * weights.addition() + multiplications * weights.multiplication()
                + squares * weights.square() + inversions * weights.inversion();
        }
        public long total() { return additions + multiplications + squares + inversions; }
    }

    @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "kind")
    @JsonSubTypes({@JsonSubTypes.Type(value = PowerRuns.class, name = "power-runs"),
        @JsonSubTypes.Type(value = ScalarLocals.class, name = "scalar-locals"),
        @JsonSubTypes.Type(value = ScratchBuffer.class, name = "scratch-buffer"),
        @JsonSubTypes.Type(value = ReusedValues.class, name = "reused-values"),
        @JsonSubTypes.Type(value = StreamedSegments.class, name = "streamed-segments"),
        @JsonSubTypes.Type(value = SharedDenominator.class, name = "shared-denominator")})
    public sealed interface Target permits PowerRuns, ScalarLocals, ScratchBuffer, ReusedValues, StreamedSegments, SharedDenominator { }
    public record PowerRuns(List<OrderedPowerTrace.Run> runs) implements Target {
        public PowerRuns { runs = bounded(runs, MAX_ITEMS); }
    }
    public record ScalarLocals(List<OrderedScalarReduction.Axis> order) implements Target {
        public ScalarLocals { order = bounded(order, 2); }
    }
    public record ScratchBuffer(List<Integer> resetCells) implements Target {
        public ScratchBuffer { resetCells = bounded(resetCells, MAX_ITEMS); }
    }
    public record ReusedValues(EffectPreservingReuse.Program body) implements Target {
        public ReusedValues { Objects.requireNonNull(body); bounded(body.events(), MAX_ITEMS); }
    }
    public record StreamedSegments(ByteSequenceSegments.Input input) implements Target {
        public StreamedSegments { Objects.requireNonNull(input); bounded(input.segments(), MAX_ITEMS); }
    }
    /** Only the two designated reciprocal evaluations change. Every numerator and other output is retained. */
    public record SharedDenominator(int squareOutput, int cubeOutput, RationalDenominatorPlan plan,
            RationalOperations originalOperations, RationalOperations targetOperations) implements Target {
        public SharedDenominator {
            if (squareOutput < 0 || squareOutput >= 16 || cubeOutput < 0 || cubeOutput >= 16 || squareOutput == cubeOutput)
                throw new IllegalArgumentException("RATIONAL_OUTPUT_MAPPING");
            Objects.requireNonNull(plan); Objects.requireNonNull(originalOperations); Objects.requireNonNull(targetOperations);
            RationalProgramPlans.boundedPlan(plan);
        }
    }

    /** Structural weights, not a prediction of elapsed time or a measured backend model. */
    public record Weights(long operation, long control, long access, long allocation, long allocatedCell,
            long copiedCell, long code) {
        public Weights {
            for (long value : new long[]{operation, control, access, allocation, allocatedCell, copiedCell, code})
                if (value < 0 || value > 1_000_000) throw new IllegalArgumentException("COST_WEIGHT_LIMIT");
        }
        public static Weights structural() { return new Weights(16, 1, 1, 8, 1, 1, 1); }
    }
    public record Cost(long operations, long controls, long accesses, long allocations, long allocatedCells,
            long copiedCells, long codeUnits) {
        public Cost {
            for (long value : new long[]{operations, controls, accesses, allocations, allocatedCells, copiedCells, codeUnits})
                if (value < 0) throw new IllegalArgumentException("NEGATIVE_COST");
        }
        public BigInteger score(Weights weights) {
            long[] quantities = {operations, controls, accesses, allocations, allocatedCells, copiedCells, codeUnits};
            long[] factors = {weights.operation(), weights.control(), weights.access(), weights.allocation(),
                weights.allocatedCell(), weights.copiedCell(), weights.code()};
            BigInteger total = BigInteger.ZERO;
            for (int i = 0; i < quantities.length; i++) total = total.add(BigInteger.valueOf(quantities[i]).multiply(BigInteger.valueOf(factors[i])));
            return total;
        }
    }
    public record Alternative(int region, Target target, Cost originalCost, Cost targetCost,
            List<Requirement> requirements, String rule) {
        public Alternative { Objects.requireNonNull(target); Objects.requireNonNull(originalCost);
            Objects.requireNonNull(targetCost); requirements = List.copyOf(requirements); name(rule); }
        public Admission admission() {
            if (requirements.stream().anyMatch(r -> r.status() == Status.VIOLATED)) return Admission.REFUTED;
            if (requirements.stream().anyMatch(r -> r.status() == Status.OPEN)) return Admission.OPEN;
            return requirements.isEmpty() ? Admission.MODEL_IDENTITY : Admission.CALLER_CONTRACT;
        }
    }
    static void name(String value) {
        text(value);
        if (!value.matches("[A-Za-z0-9][A-Za-z0-9._/-]*")) throw new IllegalArgumentException("PROGRAM_NAME");
    }
    static void text(String value) {
        if (value == null || value.isBlank() || value.length() > 256) throw new IllegalArgumentException("PROGRAM_TEXT");
    }
    static <T> List<T> bounded(List<T> values, int maximum) {
        Objects.requireNonNull(values);
        if (values.size() > maximum) throw new IllegalArgumentException("PROGRAM_ITEMS");
        return List.copyOf(values);
    }
}
