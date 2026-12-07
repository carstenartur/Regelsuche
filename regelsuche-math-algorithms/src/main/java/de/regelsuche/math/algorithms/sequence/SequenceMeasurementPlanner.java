package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** Choose a feasible observation that minimizes the largest remaining group of exact predictions. */
public final class SequenceMeasurementPlanner {
    private SequenceMeasurementPlanner() {}

    /** Site identifies an input sample, including its parameter, start index and independent initial values. */
    public record Query(int site, int index, long cost) {
        public Query {
            if (site < 0 || cost < 0) throw new IllegalArgumentException("negative site or observation cost");
        }
    }
    public record Limits(long maximumCost, int maximumStepsPerForecast, long maximumTotalSteps, int maximumBits) {
        public Limits {
            if (maximumCost < 0 || maximumStepsPerForecast < 1 || maximumStepsPerForecast > 65536
                    || maximumTotalSteps < 1 || maximumBits < 1 || maximumBits > 65536) {
                throw new IllegalArgumentException("invalid measurement planning limits");
            }
        }
    }

    public record SiteGenerator(int site, SequenceGenerators.Model model) {
        public SiteGenerator {
            if (site < 0) throw new IllegalArgumentException("negative site");
            Objects.requireNonNull(model);
        }
    }

    /** Collect the next digit-length boundaries of fitted laws. Unknown observations are priced by the caller. */
    public static List<Query> radixBoundaryQueries(List<SiteGenerator> generators, int lastIndex,
                                                    java.util.function.ToLongBiFunction<Integer, Integer> cost) {
        Objects.requireNonNull(cost);
        var sites = new java.util.TreeMap<Integer, java.util.TreeSet<Integer>>();
        for (var candidate : generators) {
            candidate.model().radixRelation().ifPresent(law -> sites
                    .computeIfAbsent(candidate.site(), ignored -> new java.util.TreeSet<>())
                    .addAll(law.boundaryIndices(candidate.model().nextIndex(), lastIndex)));
        }
        var queries = new ArrayList<Query>();
        sites.forEach((site, indices) -> indices.forEach(index ->
                queries.add(new Query(site, index, cost.applyAsLong(site, index)))));
        return List.copyOf(queries);
    }

    /** A reference predicts from its initial conditions, reserving one step per index starting at zero. */
    @FunctionalInterface
    public interface ReferenceForecast {
        Optional<BigInteger> valueAt(int index, RationalRecurrences.Sample site, int maximumSteps, int maximumBits);
    }

    public record Reference(ReferenceForecast forecast, boolean pending) {
        public Reference { Objects.requireNonNull(forecast); }
    }

    public record Candidates(List<PolynomialRecurrences.Model> polynomial, List<SiteGenerator> generators,
                             List<Reference> references) {
        public Candidates {
            polynomial = List.copyOf(polynomial).stream().distinct().toList();
            generators = List.copyOf(generators).stream().distinct().toList();
            references = List.copyOf(references);
        }
    }

    /** Indices refer to the corresponding list in Candidates. */
    public enum Origin { POLYNOMIAL, GENERATOR, REFERENCE }
    public record Hypothesis(Origin origin, int position) {}
    public record Outcome(ExactRational value, List<Hypothesis> compatible) {
        public Outcome { compatible = List.copyOf(compatible); }
    }
    public enum QueryStatus { SPLITS, SAME_PREDICTION, OVER_COST, OUTSIDE_DOMAIN, MISSING_PREDICTION, NO_CANDIDATES }
    public record Evaluation(Query query, QueryStatus status, List<Outcome> outcomes, OptionalInt worstRemaining,
                             List<Hypothesis> missing) {
        public Evaluation {
            outcomes = List.copyOf(outcomes);
            missing = List.copyOf(missing);
        }
        /** Remaining possibilities after an exact observation; a new value contradicts every quantified hypothesis. */
        public List<Hypothesis> compatibleWith(ExactRational observed) {
            if (status != QueryStatus.SPLITS && status != QueryStatus.SAME_PREDICTION) {
                throw new IllegalStateException("incomplete prediction");
            }
            return outcomes.stream().filter(outcome -> outcome.value().equals(observed)).findFirst()
                    .map(Outcome::compatible).orElse(List.of());
        }
    }
    public enum Status { SELECTED, NO_SEPARATING_QUERY, LIMIT_REACHED }
    public record Result(Status status, Optional<Evaluation> selected, List<Evaluation> evaluated, long steps) {
        public Result { evaluated = List.copyOf(evaluated); }
    }

    private record Response(Hypothesis hypothesis, Optional<ExactRational> value) {}
    private static final Comparator<Evaluation> ORDER = Comparator.<Evaluation>comparingInt(row -> row.worstRemaining().orElseThrow())
            .thenComparingLong(row -> row.query().cost()).thenComparingInt(row -> row.query().site())
            .thenComparingInt(row -> row.query().index());

    /** Check cardinalities before an adapter traverses or copies an oversized menu. */
    public static boolean exceedsCapacity(long hypotheses, int queries, int sites) {
        return hypotheses > 256 || queries > 1024 || sites > 1024;
    }

    public static Result choose(List<RationalRecurrences.Sample> sites, Candidates candidates, List<Query> queries, Limits limits) {
        Objects.requireNonNull(candidates);
        Objects.requireNonNull(limits);
        long count = (long) candidates.polynomial().size() + candidates.generators().size() + candidates.references().size();
        if (exceedsCapacity(count, queries.size(), sites.size())) {
            return new Result(Status.LIMIT_REACHED, Optional.empty(), List.of(), 0);
        }
        var samples = List.copyOf(sites);
        var menu = List.copyOf(queries);
        if (menu.stream().anyMatch(query -> query.site() >= samples.size())
                || candidates.generators().stream().anyMatch(entry -> entry.site() >= samples.size())) {
            throw new IllegalArgumentException("unknown sample position");
        }
        var budget = new PlanningBudget(limits);
        var evaluations = new ArrayList<Evaluation>();
        try {
            for (var query : menu) evaluations.add(evaluate(samples.get(query.site()), candidates, query, budget));
        } catch (Exhausted stopped) {
            return new Result(Status.LIMIT_REACHED, Optional.empty(), evaluations, budget.steps);
        }
        var selected = evaluations.stream().filter(row -> row.status() == QueryStatus.SPLITS).min(ORDER);
        return new Result(selected.isPresent() ? Status.SELECTED : Status.NO_SEPARATING_QUERY, selected, evaluations, budget.steps);
    }

    private static Evaluation evaluate(RationalRecurrences.Sample site, Candidates candidates, Query query, PlanningBudget budget) {
        if (query.cost() > budget.limits.maximumCost()) return unavailable(query, QueryStatus.OVER_COST);
        long end = (long) site.firstIndex() + site.terms().size();
        if (query.index() < end || !budget.fits(site.parameter())) return unavailable(query, QueryStatus.OUTSIDE_DOMAIN);
        var responses = new ArrayList<Response>();
        for (int i = 0; i < candidates.polynomial().size(); i++) {
            responses.add(new Response(new Hypothesis(Origin.POLYNOMIAL, i),
                    polynomial(candidates.polynomial().get(i), site, query, end, budget)));
        }
        for (int i = 0; i < candidates.generators().size(); i++) {
            responses.add(new Response(new Hypothesis(Origin.GENERATOR, i),
                    generator(candidates.generators().get(i), site, query, end, budget)));
        }
        for (int i = 0; i < candidates.references().size(); i++) {
            long steps = 1L + query.index();
            var family = candidates.references().get(i);
            var value = family.pending() || query.index() < 0 || !budget.reserve(steps)
                    ? Optional.<BigInteger>empty()
                    : family.forecast().valueAt(query.index(), site, budget.limits.maximumStepsPerForecast(), budget.limits.maximumBits());
            responses.add(new Response(new Hypothesis(Origin.REFERENCE, i), value.filter(budget::fits).map(ExactRational::integer)));
        }
        if (responses.isEmpty()) return unavailable(query, QueryStatus.NO_CANDIDATES);
        var missing = responses.stream().filter(response -> response.value().isEmpty()).map(Response::hypothesis).toList();
        if (!missing.isEmpty()) return new Evaluation(query, QueryStatus.MISSING_PREDICTION, List.of(), OptionalInt.empty(), missing);
        var groups = new LinkedHashMap<ExactRational, List<Hypothesis>>();
        for (var response : responses) {
            groups.computeIfAbsent(response.value().orElseThrow(), unused -> new ArrayList<>()).add(response.hypothesis());
        }
        var outcomes = groups.entrySet().stream().map(entry -> new Outcome(entry.getKey(), entry.getValue())).toList();
        int worst = outcomes.stream().mapToInt(outcome -> outcome.compatible().size()).max().orElse(0);
        return new Evaluation(query, outcomes.size() > 1 ? QueryStatus.SPLITS : QueryStatus.SAME_PREDICTION,
                outcomes, OptionalInt.of(worst), List.of());
    }

    private static Evaluation unavailable(Query query, QueryStatus status) {
        return new Evaluation(query, status, List.of(), OptionalInt.empty(), List.of());
    }
    private static Optional<ExactRational> polynomial(PolynomialRecurrences.Model model, RationalRecurrences.Sample site,
                                                       Query query, long end, PlanningBudget budget) {
        var known = site.terms();
        long knownWindows = known.size() - (long) model.order();
        if (knownWindows < 0 || !budget.reserve(knownWindows + query.index() - end + 1)) return Optional.empty();
        if (known.stream().anyMatch(value -> !budget.fits(value))) return Optional.empty();
        for (int start = 0; start < knownWindows; start++) {
            if (!model.satisfiesObservedWindow(site.firstIndex() + start, site.parameter(),
                    known.subList(start, start + model.order() + 1))) {
                return Optional.empty();
            }
        }
        var tail = new ArrayDeque<>(known.subList(known.size() - model.order(), known.size()));
        for (long index = end; index <= query.index(); index++) {
            var predicted = model.predictRational((int) (index - model.order()), site.parameter(), List.copyOf(tail)).value();
            if (predicted.isEmpty() || !budget.fits(predicted.orElseThrow())) return Optional.empty();
            tail.removeFirst();
            tail.addLast(predicted.orElseThrow());
        }
        return Optional.of(tail.getLast());
    }
    private static Optional<ExactRational> generator(SiteGenerator candidate, RationalRecurrences.Sample site,
                                                      Query query, long end, PlanningBudget budget) {
        var original = candidate.model().observedTerms();
        if (candidate.site() != query.site() || end != candidate.model().nextIndex()
                || original.size() != site.terms().size()) return Optional.empty();
        long steps = query.index() - end + 1;
        if (!budget.reserve(original.size() + steps)) return Optional.empty();
        for (int i = 0; i < original.size(); i++) {
            if (!budget.fits(original.get(i)) || !ExactRational.integer(original.get(i)).equals(site.terms().get(i))) {
                return Optional.empty();
            }
        }
        var forecast = candidate.model().forecast((int) steps);
        if (forecast.status() != SequenceGenerators.Status.FOUND || forecast.values().stream().anyMatch(v -> !budget.fits(v))) {
            return Optional.empty();
        }
        return Optional.of(ExactRational.integer(forecast.values().getLast()));
    }
    private static final class PlanningBudget {
        private final Limits limits;
        private long steps;
        private PlanningBudget(Limits limits) { this.limits = limits; }
        private boolean reserve(long count) {
            if (count < 1 || count > limits.maximumStepsPerForecast()) return false;
            if (count > limits.maximumTotalSteps() - steps || Thread.currentThread().isInterrupted()) throw new Exhausted();
            steps += count;
            return true;
        }
        private boolean fits(BigInteger value) { return value.abs().bitLength() <= limits.maximumBits(); }
        private boolean fits(ExactRational value) { return fits(value.numerator()) && fits(value.denominator()); }
    }
    private static final class Exhausted extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private Exhausted() { super(null, null, false, false); }
    }
}
