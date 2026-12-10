package de.regelsuche.math.algorithms.planning;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Reuses deterministic value computations while retaining every source event in its original slot.
 * A consumer must prove purity, totality after the retained checks, stable snapshots, and unobserved
 * result identity from source. In particular, a final array reference does not prove stable contents.
 */
public final class EffectPreservingReuse {
    public sealed interface Event permits Snapshot, Effect, Compute, Copy { }

    /** A value read at this exact source occurrence. Equal versions mean equal complete values,
     * including every mutable state dependency of a later computation. The read itself is retained.
     */
    public record Snapshot(String output, String version) implements Event {
        public Snapshot { text(output); text(version); }
    }

    /** An opaque effect, retained even if it is the constructor of an otherwise redundant helper. */
    public record Effect(String occurrence, List<String> arguments) implements Event {
        public Effect { text(occurrence); arguments = names(arguments); }
    }

    /** A source-qualified deterministic operation; state dependencies are explicit arguments. */
    public record Compute(String output, String operation, List<String> arguments) implements Event {
        public Compute { text(output); text(operation); arguments = names(arguments); }
    }

    /** Produce a fresh detached value, never an identity alias, at the original compute occurrence. */
    public record Copy(String output, String previous) implements Event {
        public Copy { text(output); text(previous); }
    }

    public record Program(List<Event> events) {
        public Program { events = List.copyOf(events); }
    }

    public record Result(Optional<Verified> value, String reason, long work) { }

    /** Only independent verification constructs this receipt. It is not a Java purity certificate. */
    public static final class Verified {
        private final Program source;
        private final Program target;
        private final int copies;
        private Verified(Program source, Program target, int copies) {
            this.source = source; this.target = target; this.copies = copies;
        }
        public Program source() { return source; }
        public Program target() { return target; }
        public int reusedComputations() { return copies; }
    }

    private record Value(String operation, List<Integer> arguments) { }
    private EffectPreservingReuse() { }

    /** Deterministic linear discovery followed by a separately reconstructed value/event check. */
    public static Result search(Program source, IterationLimits limits, BooleanSupplier cancelled) {
        Objects.requireNonNull(source);
        var work = new CertificateWork(limits, cancelled);
        try {
            long retained = cells(source, work);
            work.cells(retained);
            var values = new HashMap<String, Integer>();
            var interns = new HashMap<Value, Integer>();
            var previous = new HashMap<Integer, String>();
            var target = new ArrayList<Event>(source.events().size());
            var effects = new HashSet<String>();
            for (Event event : source.events()) {
                work.charge(1);
                int id = evaluate(event, values, interns, effects, work, false);
                Event replacement = event;
                if (event instanceof Compute compute) {
                    String earlier = previous.putIfAbsent(id, compute.output());
                    if (earlier != null) replacement = new Copy(compute.output(), earlier);
                }
                target.add(replacement);
            }
            var checked = verify(source, new Program(target), work.remainingLimits(retained), cancelled);
            work.chargeCompleted(checked.work());
            work.charge(0);
            return new Result(checked.value(), checked.reason(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        } catch (IllegalArgumentException invalid) {
            return new Result(Optional.empty(), invalid.getMessage(), work.used());
        }
    }

    public static Result verify(Program source, Program target, IterationLimits limits,
            BooleanSupplier cancelled) {
        Objects.requireNonNull(source); Objects.requireNonNull(target);
        var work = new CertificateWork(limits, cancelled);
        try {
            work.cells(cells(source, work) + cells(target, work));
            require(source.events().size() == target.events().size(), "EVENT_COUNT");
            var original = new HashMap<String, Integer>();
            var rewritten = new HashMap<String, Integer>();
            var interns = new HashMap<Value, Integer>();
            var oldEffects = new HashSet<String>();
            var newEffects = new HashSet<String>();
            int copies = 0;
            for (int i = 0; i < source.events().size(); i++) {
                work.charge(1);
                Event before = source.events().get(i), after = target.events().get(i);
                if (before instanceof Compute compute && after instanceof Copy copy) {
                    require(compute.output().equals(copy.output()), "RESULT_OCCURRENCE");
                    copies++;
                } else require(before.equals(after), "SOURCE_EVENT_CHANGED");
                int expected = evaluate(before, original, interns, oldEffects, work, false);
                int actual = evaluate(after, rewritten, interns, newEffects, work, true);
                require(expected == actual, "VALUE_OR_STATE_DEPENDENCY_CHANGED");
            }
            work.charge(0);
            return new Result(Optional.of(new Verified(source, target, copies)), "VERIFIED", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), stop.getMessage(), work.used());
        } catch (IllegalArgumentException invalid) {
            return new Result(Optional.empty(), invalid.getMessage(), work.used());
        }
    }

    private static int evaluate(Event event, HashMap<String, Integer> variables,
            HashMap<Value, Integer> interns, HashSet<String> effects, CertificateWork work, boolean copies) {
        if (event instanceof Effect effect) {
            charge(effect.occurrence(), work);
            require(effects.add(effect.occurrence()), "DUPLICATE_EFFECT_OCCURRENCE");
            // Effect arguments can be observed as values. Their identities must remain a consumer obligation.
            return intern(new Value("effect:" + effect.occurrence(), inputs(effect.arguments(), variables, work)), interns);
        }
        String output;
        int value;
        if (event instanceof Snapshot snapshot) {
            output = snapshot.output(); charge(snapshot.version(), work);
            value = intern(new Value("snapshot:" + snapshot.version(), List.of()), interns);
        } else if (event instanceof Compute compute) {
            output = compute.output(); charge(compute.operation(), work);
            value = intern(new Value("compute:" + compute.operation(), inputs(compute.arguments(), variables, work)), interns);
        } else if (event instanceof Copy copy && copies) {
            output = copy.output(); charge(copy.previous(), work);
            Integer earlier = variables.get(copy.previous());
            require(earlier != null, "COPY_BEFORE_DEFINITION");
            value = earlier;
        } else throw new IllegalArgumentException("INVALID_SOURCE_EVENT");
        charge(output, work);
        require(variables.putIfAbsent(output, value) == null, "DUPLICATE_VALUE_OCCURRENCE");
        return value;
    }

    private static List<Integer> inputs(List<String> names, HashMap<String, Integer> values, CertificateWork work) {
        work.cells(names.size());
        var result = new ArrayList<Integer>(names.size());
        for (String name : names) {
            charge(name, work); Integer id = values.get(name);
            require(id != null, "INPUT_BEFORE_DEFINITION"); result.add(id);
        }
        return List.copyOf(result);
    }
    private static int intern(Value value, HashMap<Value, Integer> values) {
        return values.computeIfAbsent(value, ignored -> values.size());
    }
    private static void charge(String name, CertificateWork work) { work.charge(1L + name.length()); }
    private static long cells(Program program, CertificateWork work) {
        long result = 10L * program.events().size();
        work.cells(result);
        for (Event event : program.events()) {
            work.charge(1);
            if (event instanceof Compute compute) result += 2L * compute.arguments().size();
            if (event instanceof Effect effect) result += 2L * effect.arguments().size();
            work.cells(result);
        }
        return result;
    }
    private static void require(boolean value, String reason) {
        if (!value) throw new IllegalArgumentException(reason);
    }
    private static void text(String value) {
        if (value == null || value.isEmpty()) throw new IllegalArgumentException("EMPTY_SOURCE_NAME");
    }
    private static List<String> names(List<String> values) {
        var result = List.copyOf(values); result.forEach(EffectPreservingReuse::text); return result;
    }
}
