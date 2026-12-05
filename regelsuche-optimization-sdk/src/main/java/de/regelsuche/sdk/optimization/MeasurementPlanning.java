package de.regelsuche.sdk.optimization;

import de.regelsuche.api.StableApi;
import de.regelsuche.measurement.CalibratedLightPlans;
import de.regelsuche.measurement.EffectiveResistance;
import de.regelsuche.measurement.Fraction;
import de.regelsuche.measurement.IntegerMeasurementDesign;
import de.regelsuche.measurement.MinimumCover;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.AbstractList;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** Device-independent, exact measurement planning. All indices refer to the caller's input order. */
@StableApi(since = "1")
public final class MeasurementPlanning {
    private MeasurementPlanning() {}

    /** SEARCH_LIMIT includes a valid cover whose minimality has not been proved. */
    public enum CoverStatus { MINIMUM, SEARCH_LIMIT, UNCOVERED }

    /** The greedy baseline and best known cover are both empty if the target cannot be covered. */
    public record Cover(CoverStatus status, List<Integer> selected, List<Integer> greedy, long nodes) {
        public Cover {
            Objects.requireNonNull(status);
            selected = List.copyOf(selected);
            greedy = List.copyOf(greedy);
        }
    }

    /**
     * Find a smallest cover of the required bits. Bits outside the target do not contribute.
     * The greedy baseline uses input order for ties. The node budget must be positive.
     */
    public static Cover minimumCover(BitSet required, List<BitSet> candidates, long maximumNodes) {
        var cover = MinimumCover.solve(required, candidates, maximumNodes, false, units -> {});
        return new Cover(CoverStatus.valueOf(cover.status().name()), cover.selected(), cover.greedy(), cover.nodes());
    }

    /** Reduced exact ratio with a positive denominator. Integral results are rendered without a slash. */
    public static final class Ratio implements Comparable<Ratio> {
        private final Fraction value;

        public Ratio(BigInteger numerator, BigInteger denominator) {
            this(new Fraction(numerator, denominator));
        }

        private Ratio(Fraction value) {
            this.value = value;
        }

        /** Convert a finite decimal exactly, within the supported calibration precision. */
        public static Ratio decimal(BigDecimal value) { return new Ratio(Fraction.decimal(value)); }

        public BigInteger numerator() { return value.numerator(); }
        public BigInteger denominator() { return value.denominator(); }

        @Override public int compareTo(Ratio other) { return value.compareTo(other.value); }
        @Override public boolean equals(Object other) { return other instanceof Ratio ratio && value.equals(ratio.value); }
        @Override public int hashCode() { return value.hashCode(); }
        @Override public String toString() { return value.toString(); }
    }

    /**
     * Return the largest pairwise effective resistance between distinct, connected terminals, or
     * zero for one terminal. The symmetric integer conductance Laplacian may have up to 64 vertices.
     * Invalid matrices and invalid or disconnected terminals are rejected.
     */
    public static Ratio maximumContrast(int[][] laplacian, int[] terminals) {
        return new Ratio(EffectiveResistance.maximum(laplacian, terminals));
    }

    /** Minimum Chebyshev distance, count of exactly equal row pairs and first closest pair. */
    public record ColumnScore(long gap, long aliasedPairs, int first, int second) {
        private static ColumnScore from(IntegerMeasurementDesign.Score score) {
            return new ColumnScore(score.gap(), score.aliasedPairs(), score.first(), score.second());
        }
    }

    /** Complete search result, including all charged candidates and work units. */
    public static final class ColumnPlan {
        private final IntegerMeasurementDesign.Plan plan;

        private ColumnPlan(IntegerMeasurementDesign.Plan plan) { this.plan = plan; }

        public List<Integer> selected() { return plan.selected(); }
        public ColumnScore score() { return ColumnScore.from(plan.score()); }
        public long candidates() { return plan.candidates(); }
        public long work() { return plan.work(); }

        /** Compare gap, then aliases, then selected count. An exact tie retains the incumbent. */
        public boolean improves(ColumnPlan incumbent) {
            return plan.improves(incumbent == null ? null : incumbent.plan);
        }
    }

    /**
     * Select up to maximumColumns from a rectangular integer table with at least two rows.
     * Maximize the worst gap, minimize aliases, then minimize probe count. Ties retain the first
     * subset in increasing mask order. Each subset costs (one plus its size) per row pair.
     * Throws IllegalArgumentException if maximumWork cannot fund a complete search.
     */
    public static ColumnPlan selectColumns(int[][] rows, int maximumColumns, long maximumWork) {
        return new ColumnPlan(IntegerMeasurementDesign.search(rows, maximumColumns, maximumWork));
    }

    /** Score a fixed set of distinct columns, for example on held-out measurements. */
    public static ColumnScore scoreColumns(int[][] rows, int[] selected) {
        return ColumnScore.from(IntegerMeasurementDesign.score(rows, selected));
    }

    /** Calibrated irradiance-weighted direction with exact coordinates in a common frame. */
    public record Light(String id, Ratio x, Ratio y, Ratio z) {
        public Light {
            if (id.isBlank()) throw new IllegalArgumentException("EMPTY_LIGHT_ID");
            Objects.requireNonNull(x);
            Objects.requireNonNull(y);
            Objects.requireNonNull(z);
        }

        public static Light decimal(String id, BigDecimal x, BigDecimal y, BigDecimal z) {
            return new Light(id, Ratio.decimal(x), Ratio.decimal(y), Ratio.decimal(z));
        }

        private CalibratedLightPlans.Light toCore() {
            return new CalibratedLightPlans.Light(id, x.value, y.value, z.value);
        }

        private static Light from(CalibratedLightPlans.Light light) {
            return new Light(light.id(), new Ratio(light.x()), new Ratio(light.y()), new Ratio(light.z()));
        }
    }

    /** Six exposures that correct one arbitrary outlier and their worst four-light inverse norm. */
    public record LightPlan(List<Light> lights, Ratio worstInverseInfinityNorm) {
        public LightPlan {
            lights = List.copyOf(lights);
            Objects.requireNonNull(worstInverseInfinityNorm);
        }

        public List<String> lightIds() { return lights.stream().map(Light::id).toList(); }

        private static LightPlan from(CalibratedLightPlans.Plan plan) {
            return new LightPlan(plan.lights().stream().map(Light::from).toList(),
                    new Ratio(plan.worstInverseInfinityNorm()));
        }
    }

    /** Counts examined and robust six-element subsets; best is empty if none was robust. */
    public record LightSearch(long subsets, long robust, Optional<LightPlan> best) {
        public LightSearch { Objects.requireNonNull(best); }

        private static LightSearch from(CalibratedLightPlans.Search search) {
            return new LightSearch(search.subsets(), search.robust(), search.best().map(LightPlan::from));
        }
    }

    /** Find a robust six-light plan. Throws IllegalStateException on a resource stop. */
    public static LightSearch selectLights(List<Light> lights) {
        return LightSearch.from(CalibratedLightPlans.search(view(lights, Light::toCore)));
    }

    /** A completed calculation can prove an empty feasible set. Other statuses denote interruption. */
    public enum CalculationStatus {
        COMPLETE, CANCELLED, TIME_LIMIT, WORK_LIMIT, TERM_LIMIT,
        CANDIDATE_LIMIT, LIGHT_CATALOGUE_LIMIT, RUNTIME_BIT_LIMIT
    }

    /** Actual charged work and the distinct termination reason of a photometric calculation. */
    public record Calculation<T>(CalculationStatus status, long work, Optional<T> value) {
        public Calculation {
            Objects.requireNonNull(status);
            Objects.requireNonNull(value);
        }
    }

    /** Search with an explicit maximum number of candidates, memory, work, time and cancellation. */
    public static Calculation<LightSearch> selectLights(List<Light> lights, OptimizationBudget budget,
            CancellationToken cancellation) {
        var result = CalibratedLightPlans.search(view(lights, Light::toCore), budget.maximumCandidates(),
                limits(budget), cancellation::isCancelled);
        return new Calculation<>(CalculationStatus.valueOf(result.reason()), result.work(),
                result.value().map(LightSearch::from));
    }

    /** Exact lower and upper coordinates in the order ambient, g_x, g_y, g_z. */
    public record Bounds(List<Ratio> lower, List<Ratio> upper) {
        public Bounds {
            lower = List.copyOf(lower);
            upper = List.copyOf(upper);
        }

        private static Bounds from(CalibratedLightPlans.Bounds bounds) {
            return new Bounds(bounds.lower().stream().map(Ratio::new).toList(),
                    bounds.upper().stream().map(Ratio::new).toList());
        }
    }

    /**
     * Reconstruct bounds from a robust six-light plan and its ordered readings, assuming one arbitrary
     * outlier and the indicated closed error tolerance. COMPLETE with an empty value proves that the
     * readings admit no such explanation; a resource stop has its own status and no bounds.
     */
    public static Calculation<Bounds> reconstructPhotometry(List<Light> lights, List<Ratio> readings,
            Ratio error, OptimizationBudget budget, CancellationToken cancellation) {
        var result = CalibratedLightPlans.reconstruct(view(lights, Light::toCore),
                view(readings, ratio -> ratio.value), error.value, limits(budget), cancellation::isCancelled);
        return new Calculation<>(CalculationStatus.valueOf(result.reason()), result.work(),
                result.value().flatMap(Function.identity()).map(Bounds::from));
    }

    private static CalibratedLightPlans.Limits limits(OptimizationBudget budget) {
        return new CalibratedLightPlans.Limits(budget.maximumWork(), budget.maximumStates(), budget.timeoutMillis());
    }

    // The calculator checks catalogue size and reading count before materializing its immutable inputs.
    private static <A, B> List<B> view(List<A> input, Function<A, B> convert) {
        Objects.requireNonNull(input);
        return new AbstractList<>() {
            @Override public int size() { return input.size(); }
            @Override public B get(int index) { return convert.apply(input.get(index)); }
        };
    }
}
