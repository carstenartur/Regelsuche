package de.regelsuche.work;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.LongConsumer;

/** A finite allowance for one declared logical work model, never a wall-clock or JVM-cost bound. */
public record DeclaredWorkBudget(String schema, String modelRevision, List<String> phases, long maximumUnits) {
    public static final String SCHEMA = "regelsuche.declared-work-budget/v1";
    public static final String RECEIPT_SCHEMA = "regelsuche.declared-work-receipt/v1";

    public DeclaredWorkBudget(String modelRevision, List<String> phases, long maximumUnits) {
        this(SCHEMA, modelRevision, phases, maximumUnits);
    }

    public DeclaredWorkBudget {
        if (!SCHEMA.equals(schema)) throw new IllegalArgumentException("unsupported work budget schema");
        requireIdentifier(modelRevision);
        phases = List.copyOf(phases);
        if (phases.isEmpty() || phases.size() > 64 || phases.stream().distinct().count() != phases.size()
                || maximumUnits < 0) throw new IllegalArgumentException("invalid declared work budget");
        phases.forEach(DeclaredWorkBudget::requireIdentifier);
    }

    /** Includes the model revision, ordered phase inventory and allowance. */
    public String contentHash() {
        var material = new StringBuilder();
        append(material, schema);
        append(material, modelRevision);
        append(material, Long.toString(maximumUnits));
        phases.forEach(phase -> append(material, phase));
        return hash(material.toString());
    }

    public Ledger open() { return new Ledger(this); }

    public enum Coverage { MEASURED, NOT_REACHED, NOT_MEASURED }
    public enum Status { COMPLETED, BUDGET_EXHAUSTED, MEASUREMENT_UNAVAILABLE }

    /** A missing measurement has no numeric value; measured zero and an unreached phase remain distinct. */
    public record Measurement(String phase, Coverage coverage, Long units, String reason) {
        public Measurement {
            requireIdentifier(phase);
            Objects.requireNonNull(coverage);
            Objects.requireNonNull(reason);
            if (reason.codePoints().anyMatch(value -> value >= 0xD800 && value <= 0xDFFF))
                throw new IllegalArgumentException("work measurement reason is not valid Unicode");
            if (coverage == Coverage.MEASURED ? units == null || units < 0 || !reason.isEmpty()
                    : units != null || (coverage == Coverage.NOT_MEASURED ? reason.isBlank() : !reason.isEmpty())) {
                throw new IllegalArgumentException("inconsistent work measurement");
            }
        }
    }

    /** The refused operation did not run. Remaining units are not manufactured into consumed work. */
    public record DeniedCharge(String phase, long requestedUnits, long remainingUnits) implements java.io.Serializable {
        private static final long serialVersionUID = 1L;
        public DeniedCharge {
            requireIdentifier(phase);
            if (remainingUnits < 0 || requestedUnits <= remainingUnits)
                throw new IllegalArgumentException("charge fits the remaining allowance");
        }
    }

    public record Receipt(String schema, DeclaredWorkBudget budget, List<Measurement> measurements,
                          Status status, DeniedCharge deniedCharge) {
        public Receipt {
            if (!RECEIPT_SCHEMA.equals(schema)) throw new IllegalArgumentException("unsupported work receipt schema");
            Objects.requireNonNull(budget);
            measurements = List.copyOf(measurements);
            Objects.requireNonNull(status);
            if (!measurements.stream().map(Measurement::phase).toList().equals(budget.phases()))
                throw new IllegalArgumentException("work phase inventory differs from budget");
            long observed = sum(measurements);
            boolean missing = measurements.stream().anyMatch(m -> m.coverage() == Coverage.NOT_MEASURED);
            if (observed > budget.maximumUnits()
                    || (status == Status.BUDGET_EXHAUSTED) != (deniedCharge != null)
                    || (status == Status.MEASUREMENT_UNAVAILABLE) != (missing && deniedCharge == null)
                    || deniedCharge != null && (!budget.phases().contains(deniedCharge.phase())
                        || deniedCharge.remainingUnits() != budget.maximumUnits() - observed)) {
                throw new IllegalArgumentException("work receipt does not balance");
            }
        }

        public long observedUnits() { return sum(measurements); }

        /** The total of the declared model is unavailable if any executed phase was not measured. */
        public OptionalLong totalUnits() {
            return measurements.stream().anyMatch(m -> m.coverage() == Coverage.NOT_MEASURED)
                ? OptionalLong.empty() : OptionalLong.of(observedUnits());
        }

        public String contentHash() {
            var material = new StringBuilder();
            append(material, schema);
            append(material, budget.contentHash());
            append(material, status.name());
            for (var m : measurements) {
                append(material, m.phase()); append(material, m.coverage().name());
                append(material, m.units() == null ? "" : m.units().toString()); append(material, m.reason());
            }
            if (deniedCharge != null) {
                append(material, deniedCharge.phase()); append(material, Long.toString(deniedCharge.requestedUnits()));
                append(material, Long.toString(deniedCharge.remainingUnits()));
            }
            return hash(material.toString());
        }
    }

    /** One ledger is shared by all producers. Its phase values are the only source of the total. */
    public static final class Ledger {
        private final DeclaredWorkBudget budget;
        private final LinkedHashMap<String, Measurement> measurements = new LinkedHashMap<>();
        private DeniedCharge denied;
        private boolean closed;

        private Ledger(DeclaredWorkBudget budget) {
            this.budget = budget;
            budget.phases().forEach(phase -> measurements.put(phase,
                new Measurement(phase, Coverage.NOT_REACHED, null, "")));
        }

        public LongConsumer before(String phase) {
            requirePhase(phase);
            return units -> charge(phase, units);
        }

        /** A caller may catch its own stop without swallowing an enclosing producer's budget exception. */
        public boolean owns(Exhausted exhaustion) {
            return denied != null && exhaustion.deniedCharge() == denied;
        }

        /** Debit before the declared operation, including rejected attempts and unsuccessful proof work. */
        public void charge(String phase, long units) {
            if (closed) throw new IllegalStateException("work receipt already published");
            if (denied != null) throw new Exhausted(denied);
            var previous = requirePhase(phase);
            if (units < 0 || previous.coverage() == Coverage.NOT_MEASURED)
                throw new IllegalArgumentException("invalid or unavailable work charge");
            long spent = previous.units() == null ? 0 : previous.units();
            long remaining = budget.maximumUnits() - sum(measurements.values());
            if (units > remaining) {
                denied = new DeniedCharge(phase, units, remaining);
                measurements.put(phase, new Measurement(phase, Coverage.MEASURED, spent, ""));
                throw new Exhausted(denied);
            }
            measurements.put(phase, new Measurement(phase, Coverage.MEASURED, Math.addExact(spent, units), ""));
        }

        /** Records an observation gap; it cannot erase already charged work. */
        public void notMeasured(String phase, String reason) {
            if (closed || denied != null) throw new IllegalStateException("work ledger has stopped");
            if (requirePhase(phase).coverage() != Coverage.NOT_REACHED)
                throw new IllegalStateException("cannot replace an existing measurement");
            measurements.put(phase, new Measurement(phase, Coverage.NOT_MEASURED, null, reason));
        }

        public Receipt finish() {
            if (closed) throw new IllegalStateException("work receipt already published");
            closed = true;
            var values = List.copyOf(measurements.values());
            var status = denied != null ? Status.BUDGET_EXHAUSTED
                : values.stream().anyMatch(m -> m.coverage() == Coverage.NOT_MEASURED)
                    ? Status.MEASUREMENT_UNAVAILABLE : Status.COMPLETED;
            return new Receipt(RECEIPT_SCHEMA, budget, values, status, denied);
        }

        private Measurement requirePhase(String phase) {
            var measurement = measurements.get(phase);
            if (measurement == null) throw new IllegalArgumentException("undeclared work phase: " + phase);
            return measurement;
        }
    }

    /** Deliberately separate from malformed-input and local proof-limit exceptions. */
    public static final class Exhausted extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final DeniedCharge deniedCharge;
        private Exhausted(DeniedCharge deniedCharge) {
            super("declared work budget exhausted at " + deniedCharge.phase());
            this.deniedCharge = deniedCharge;
        }
        public DeniedCharge deniedCharge() { return deniedCharge; }
    }

    private static long sum(Iterable<Measurement> measurements) {
        long result = 0;
        for (var measurement : measurements) if (measurement.units() != null)
            result = Math.addExact(result, measurement.units());
        return result;
    }
    private static void requireIdentifier(String value) {
        if (value == null || !value.matches("[A-Za-z0-9._/-]{1,160}"))
            throw new IllegalArgumentException("invalid work model or phase identifier");
    }
    private static void append(StringBuilder material, String value) {
        material.append(value.length()).append(':').append(value);
    }
    private static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
