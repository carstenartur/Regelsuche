package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.measurement.MinimumCover;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Exact nonadaptive design on a finite catalogue, conditional on a noiseless baseline measurement. */
public final class MeasurementDesign {
    private MeasurementDesign() {}

    @FunctionalInterface
    public interface Source {
        Table prepare(CertificateWork work);
    }

    public record Probe(String name, int cost) {
        public Probe {
            if (name.isBlank() || cost < 1) throw new IllegalArgumentException("INVALID_PROBE");
        }
    }

    /** Each row is one possible physical state. Only different target classes need separation. */
    public record State(String id, String target, String baseline, List<ExactRational> readings) {
        public State {
            if (id.isBlank() || target.isBlank()) throw new IllegalArgumentException("EMPTY_STATE_ID");
            Objects.requireNonNull(baseline);
            readings = List.copyOf(readings);
        }
    }

    public record Table(List<Probe> probes, List<State> states) implements Source {
        public Table {
            probes = List.copyOf(probes);
            states = List.copyOf(states);
            if (states.isEmpty()) throw new IllegalArgumentException("EMPTY_CATALOGUE");
            var names = new HashSet<String>();
            for (var probe : probes) {
                if (!names.add(probe.name())) throw new IllegalArgumentException("DUPLICATE_PROBE");
            }
            names.clear();
            for (var state : states) {
                if (!names.add(state.id()) || state.readings().size() != probes.size())
                    throw new IllegalArgumentException("INVALID_STATE_ROW");
            }
        }
        @Override public Table prepare(CertificateWork work) {
            work.cells(cells());
            for (var state : states) {
                work.charge(1);
                for (var value : state.readings()) work.check(value);
            }
            return this;
        }
        long cells() { return (long) states.size() * (4L + probes.size()) + probes.size(); }
    }

    public enum Goal { CHEAPEST_ROBUST, LARGEST_MARGIN }
    public record Request(Goal goal, int maximumCost, ExactRational error) {
        public Request {
            Objects.requireNonNull(goal);
            if (maximumCost < 0 || error.signum() < 0) throw new IllegalArgumentException("INVALID_DESIGN_REQUEST");
        }
    }
    public record Pair(String first, String second) {}

    /** An absent gap means the baseline already distinguishes every required pair. */
    public record Plan(List<Integer> probes, int cost, Optional<ExactRational> gap, Optional<Pair> worstPair) {
        public Plan {
            probes = List.copyOf(probes);
            Objects.requireNonNull(gap);
            Objects.requireNonNull(worstPair);
        }
        public boolean robust(ExactRational error) {
            if (error.signum() < 0) throw new IllegalArgumentException("NEGATIVE_ERROR");
            return gap.isEmpty() || gap.orElseThrow().compareTo(error.add(error)) > 0;
        }
    }

    public enum Status { OPTIMUM, NO_ROBUST_PLAN, UNAVAILABLE }
    /** A full-catalogue alias is a single pair that remains confusable even if every probe is used. */
    public record Report(Status status, Optional<Plan> plan, Optional<Pair> fullCatalogueAlias,
                         long candidates, long work, String reason) {}

    /** A complete result covers every subset within the cost bound, including the empty plan. */
    public static Report search(Source source, Request request, long maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        long checked = 0;
        try {
            Table table = source.prepare(work);
            var pairs = differences(table, work);
            var threshold = work.add(request.error(), request.error());
            var alias = permanentAlias(pairs, threshold, work);
            var minimum = alias.isPresent() ? OptionalInt.empty()
                : minimumRobustSize(table, pairs, threshold, request, maximumCandidates, work);
            var it = new Subsets(table.probes(), request.maximumCost());
            Plan best = null;
            do {
                work.charge(1);
                if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                checked++;
                // A proven size rules out other costs. Raw gaps still decide between tied covers.
                if (minimum.isPresent() && it.size != minimum.getAsInt()) continue;
                var candidate = score(it, pairs, work);
                if (best == null || better(candidate, best, request)) best = candidate;
            } while (it.advance(work));
            work.charge(0);
            boolean failed = request.goal() == Goal.CHEAPEST_ROBUST && !best.robust(request.error());
            return new Report(failed ? Status.NO_ROBUST_PLAN : Status.OPTIMUM, Optional.of(best), alias,
                checked, work.used(), "EXHAUSTED_COST_BOUNDED_SUBSETS");
        } catch (CertificateWork.Stop stop) {
            return new Report(Status.UNAVAILABLE, Optional.empty(), Optional.empty(), checked, work.used(), stop.getMessage());
        }
    }

    private record Difference(Pair pair, List<ExactRational> values) {}

    private static List<Difference> differences(Table table, CertificateWork work) {
        int columns = table.probes().size();
        long retained = table.cells() + 3L * table.states().size() + 3L * columns + 8;
        work.cells(retained);
        var groups = new LinkedHashMap<String, List<State>>();
        var pairs = new ArrayList<Difference>();
        for (State state : table.states()) {
            var previous = groups.computeIfAbsent(state.baseline(), ignored -> new ArrayList<>());
            work.charge(1);
            for (State other : previous) {
                work.charge(1);
                if (other.target().equals(state.target())) continue;
                retained += 4L + columns;
                work.cells(retained);
                var gap = new ArrayList<ExactRational>(columns);
                for (int i = 0; i < columns; i++)
                    gap.add(work.sub(other.readings().get(i), state.readings().get(i)).abs());
                pairs.add(new Difference(new Pair(other.id(), state.id()), gap));
            }
            previous.add(state);
        }
        return pairs;
    }

    private static OptionalInt minimumRobustSize(Table table, List<Difference> pairs, ExactRational threshold,
            Request request, long maximumCandidates, CertificateWork work) {
        int columns = table.probes().size();
        if (request.goal() != Goal.CHEAPEST_ROBUST || request.maximumCost() == 0 || pairs.isEmpty()
                || table.probes().stream().anyMatch(p -> p.cost() != 1))
            return OptionalInt.empty();

        // Retain the existing exact-gap table throughout the cover search. Inputs, copies, and the
        // deepest possible branch each own up to one bit vector per column.
        long words = Math.ceilDiv((long) pairs.size(), Long.SIZE);
        long retained = table.cells() + 3L * table.states().size() + 3L * columns + 8L
            + (4L + columns) * pairs.size();
        try {
            work.cells(retained + (4L * columns + 8) * (words + 8));
        } catch (CertificateWork.Stop stop) {
            if ("TERM_LIMIT".equals(stop.getMessage())) return OptionalInt.empty();
            throw stop;
        }

        var required = new BitSet(pairs.size());
        required.set(0, pairs.size());
        var covers = new ArrayList<BitSet>(columns);
        for (int column = 0; column < columns; column++) {
            var covered = new BitSet(pairs.size());
            for (int i = 0; i < pairs.size(); i++) {
                work.charge(1);
                if (pairs.get(i).values().get(column).compareTo(threshold) > 0) covered.set(i);
            }
            covers.add(covered);
        }
        var result = MinimumCover.solve(required, covers, maximumCandidates, false, work::charge);
        int size = result.selected().size();
        if (result.status() == MinimumCover.Status.MINIMUM && size <= request.maximumCost())
            return OptionalInt.of(size);
        // Over budget or unproven: preserve the original best attainable gap and status.
        return OptionalInt.empty();
    }

    private static Optional<Pair> permanentAlias(List<Difference> pairs, ExactRational threshold, CertificateWork work) {
        for (var pair : pairs) {
            work.charge(1L + pair.values().size());
            if (pair.values().stream().allMatch(value -> value.compareTo(threshold) <= 0))
                return Optional.of(pair.pair());
        }
        return Optional.empty();
    }

    private static Plan score(Subsets subset, List<Difference> pairs, CertificateWork work) {
        ExactRational minimum = null;
        Pair witness = null;
        for (var pair : pairs) {
            work.charge(1L + subset.size);
            var gap = ExactRational.ZERO;
            for (int i = 0; i < subset.size; i++) {
                var value = pair.values().get(subset.indices[i]);
                if (value.compareTo(gap) > 0) gap = value;
            }
            if (minimum == null || gap.compareTo(minimum) < 0) {
                minimum = gap; witness = pair.pair();
            }
            if (minimum.isZero()) break;
        }
        var selected = new ArrayList<Integer>(subset.size);
        for (int i = 0; i < subset.size; i++) selected.add(subset.indices[i]);
        return new Plan(selected, subset.cost, Optional.ofNullable(minimum), Optional.ofNullable(witness));
    }

    private static boolean better(Plan candidate, Plan best, Request request) {
        if (request.goal() == Goal.CHEAPEST_ROBUST) {
            boolean feasible = candidate.robust(request.error());
            if (feasible != best.robust(request.error())) return feasible;
            if (feasible && candidate.cost() != best.cost()) return candidate.cost() < best.cost();
        }
        // Existence of a required pair is a property of the source alone.
        int gapOrder = candidate.gap().orElse(ExactRational.ZERO).compareTo(best.gap().orElse(ExactRational.ZERO));
        return gapOrder > 0 || (gapOrder == 0 && candidate.cost() < best.cost());
    }

    /** Iterative depth-first traversal. All probe costs are positive, so an over-budget child can be skipped. */
    private static final class Subsets {
        private final List<Probe> probes;
        private final int budget;
        private final int[] indices;
        private int size;
        private int cost;
        Subsets(List<Probe> probes, int budget) {
            this.probes = probes;
            this.budget = budget;
            this.indices = new int[probes.size()];
        }
        boolean advance(CertificateWork work) {
            int next = size == 0 ? 0 : indices[size - 1] + 1;
            while (true) {
                while (next < probes.size()) {
                    work.charge(1);
                    int price = probes.get(next).cost();
                    if (price <= budget - cost) {
                        cost += price;
                        indices[size++] = next;
                        return true;
                    }
                    next++;
                }
                if (size == 0) return false;
                int last = indices[--size];
                cost -= probes.get(last).cost();
                next = last + 1;
            }
        }
    }

    /** Decode a measured vector against every compatible physical orientation, with closed error intervals. */
    public static Set<String> compatibleClasses(Table table, String baseline, List<Integer> probes,
            List<ExactRational> observed, ExactRational error) {
        if (observed.size() != probes.size() || error.signum() < 0) throw new IllegalArgumentException("INVALID_OBSERVATION");
        for (int probe : probes) Objects.checkIndex(probe, table.probes().size());
        var targets = new HashSet<String>();
        for (State state : table.states()) {
            if (!state.baseline().equals(baseline)) continue;
            boolean compatible = true;
            for (int i = 0; i < probes.size() && compatible; i++)
                compatible = state.readings().get(probes.get(i)).subtract(observed.get(i)).abs().compareTo(error) <= 0;
            if (compatible) targets.add(state.target());
        }
        return Set.copyOf(targets);
    }
}
