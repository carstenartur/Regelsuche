package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.SequenceGenerators;
import de.regelsuche.math.algorithms.sequence.SequenceMeasurementPlanner;
import de.regelsuche.scalar.ExactRational;
import de.regelsuche.sdk.discovery.reference.DlmfRecurrenceReference;
import de.regelsuche.sdk.discovery.reference.RecurrenceReferences;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;

/** Choose a feasible observation that minimizes the largest remaining group of exact predictions. */
public final class SequenceMeasurementPlanning {
    private SequenceMeasurementPlanning() {}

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
        return SequenceMeasurementPlanner.radixBoundaryQueries(generators.stream()
                .map(SequenceMeasurementPlanning::toCore).toList(), lastIndex, cost).stream()
                .map(SequenceMeasurementPlanning::fromCore).toList();
    }

    /** Model lists are the caller's declared alternatives; the guarantee is conditional on these hypotheses. */
    public record Candidates(List<PolynomialRecurrences.Model> polynomial, List<SiteGenerator> generators,
                             List<DlmfRecurrenceReference> references,
                             List<RecurrenceReferences.DlmfCheck> unresolvedReferences) {
        /** Manually supplied references are declared eligible by the caller. */
        public Candidates(List<PolynomialRecurrences.Model> polynomial, List<SiteGenerator> generators,
                          List<DlmfRecurrenceReference> references) {
            this(polynomial, generators, references, List.of());
        }

        public Candidates {
            polynomial = List.copyOf(polynomial).stream().distinct().toList();
            generators = List.copyOf(generators).stream().distinct().toList();
            unresolvedReferences = List.copyOf(unresolvedReferences).stream().distinct().toList();
            if (unresolvedReferences.stream().anyMatch(check -> !unresolved(check.status()))) {
                throw new IllegalArgumentException("expected incomplete reference checks");
            }
            references = Stream.concat(List.copyOf(references).stream(),
                    unresolvedReferences.stream().map(RecurrenceReferences.DlmfCheck::reference)).distinct().toList();
        }
        private static boolean unresolved(RecurrenceReferences.Status status) {
            return switch (status) {
                case CONSISTENT, CONTRADICTED -> false;
                case LIMIT_REACHED, NO_OBSERVATIONS, OUTSIDE_DOMAIN -> true;
            };
        }
        private boolean pending(DlmfRecurrenceReference family) {
            return unresolvedReferences.stream().anyMatch(check -> check.reference() == family);
        }
        /** Include all accepted generators for the indicated sample. */
        public static List<SiteGenerator> generatorsAt(int site, SequenceGenerators.Result discovery) {
            return discovery.attempts().stream().flatMap(attempt -> attempt.models().stream())
                    .map(model -> new SiteGenerator(site, model)).toList();
        }
        /** Keep all source hypotheses except those contradicted on the prior input; keep unresolved checks explicit. */
        public static Candidates combine(List<PolynomialRecurrences.Model> polynomial, List<SiteGenerator> generators,
                                         Optional<RecurrenceReferences.Report> sources) {
            var checks = sources.stream().flatMap(report -> report.priorDlmfChecks().stream()).toList();
            var families = checks.stream().filter(check -> check.status() != RecurrenceReferences.Status.CONTRADICTED)
                    .map(RecurrenceReferences.DlmfCheck::reference).toList();
            var pending = checks.stream().filter(check -> unresolved(check.status())).toList();
            return new Candidates(polynomial, generators, families, pending);
        }
    }

    /** Indices refer to the corresponding list in Candidates. */
    public enum Origin { POLYNOMIAL, GENERATOR, DLMF }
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

    private static SequenceMeasurementPlanner.SiteGenerator toCore(SiteGenerator g) {
        return new SequenceMeasurementPlanner.SiteGenerator(g.site(), g.model());
    }
    private static Query fromCore(SequenceMeasurementPlanner.Query q) {
        return new Query(q.site(), q.index(), q.cost());
    }
    private static Hypothesis fromCore(SequenceMeasurementPlanner.Hypothesis h) {
        var origin = switch (h.origin()) {
            case REFERENCE -> Origin.DLMF;
            case GENERATOR -> Origin.GENERATOR;
            case POLYNOMIAL -> Origin.POLYNOMIAL;
        };
        return new Hypothesis(origin, h.position());
    }
    private static Evaluation fromCore(SequenceMeasurementPlanner.Evaluation e) {
        return new Evaluation(fromCore(e.query()), QueryStatus.valueOf(e.status().name()), e.outcomes().stream()
                .map(o -> new Outcome(o.value(), o.compatible().stream().map(SequenceMeasurementPlanning::fromCore).toList()))
                .toList(), e.worstRemaining(), e.missing().stream().map(SequenceMeasurementPlanning::fromCore).toList());
    }

    public static Result choose(List<RationalRecurrences.Sample> sites, Candidates candidates, List<Query> queries, Limits limits) {
        Objects.requireNonNull(limits);
        long count = (long) candidates.polynomial().size() + candidates.generators().size() + candidates.references().size();
        if (SequenceMeasurementPlanner.exceedsCapacity(count, queries.size(), sites.size())) {
            return new Result(Status.LIMIT_REACHED, Optional.empty(), List.of(), 0);
        }
        var models = new SequenceMeasurementPlanner.Candidates(candidates.polynomial(),
                candidates.generators().stream().map(SequenceMeasurementPlanning::toCore).toList(),
                candidates.references().stream().map(r -> new SequenceMeasurementPlanner.Reference(
                        r::valueAt, candidates.pending(r))).toList());
        var result = SequenceMeasurementPlanner.choose(sites, models, queries.stream()
                .map(q -> new SequenceMeasurementPlanner.Query(q.site(), q.index(), q.cost())).toList(),
                new SequenceMeasurementPlanner.Limits(limits.maximumCost(), limits.maximumStepsPerForecast(),
                        limits.maximumTotalSteps(), limits.maximumBits()));
        return new Result(Status.valueOf(result.status().name()), result.selected().map(SequenceMeasurementPlanning::fromCore),
                result.evaluated().stream().map(SequenceMeasurementPlanning::fromCore).toList(), result.steps());
    }
}
