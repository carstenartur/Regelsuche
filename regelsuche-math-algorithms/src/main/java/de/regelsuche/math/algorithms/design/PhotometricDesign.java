package de.regelsuche.math.algorithms.design;

import de.regelsuche.measurement.CalibratedLightPlans;
import de.regelsuche.measurement.Fraction;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Six-light Lambertian designs with unknown constant ambient and at most one arbitrary corrupted exposure. */
public final class PhotometricDesign {
    private PhotometricDesign() {}

    /** Effective, irradiance-weighted, calibrated directions in a common coordinate system. */
    public record Light(String id, ExactRational x, ExactRational y, ExactRational z) {
        public Light {
            if (id.isBlank()) throw new IllegalArgumentException("EMPTY_LIGHT_ID");
            Objects.requireNonNull(x); Objects.requireNonNull(y); Objects.requireNonNull(z);
        }
        CalibratedLightPlans.Light calibrated() {
            return new CalibratedLightPlans.Light(id, fraction(x), fraction(y), fraction(z));
        }
    }
    public record Plan(List<Light> lights, ExactRational worstInverseInfinityNorm) {
        public Plan { lights = List.copyOf(lights); }
    }
    public record Search(long subsets, long robust, Optional<Plan> best) {}
    /** Order is ambient, g_x, g_y, g_z where g is albedo times normal. */
    public record Bounds(List<ExactRational> lower, List<ExactRational> upper) {
        public Bounds { lower = List.copyOf(lower); upper = List.copyOf(upper); }
    }
    /** Empty value denotes a resource stop; a complete empty feasible region is an explicit inner Optional. */
    public record Result<T>(Optional<T> value, String reason, long work) {}

    public static Result<Search> search(List<Light> input, long candidateLimit, IterationLimits limits,
            BooleanSupplier cancelled) {
        if (candidateLimit < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        if (input.size() > 62) return new Result<>(Optional.empty(), "LIGHT_CATALOGUE_LIMIT", 0);
        var lights = List.copyOf(input);
        var result = CalibratedLightPlans.search(lights.stream().map(Light::calibrated).toList(),
            candidateLimit, limits(limits), cancelled);
        var value = result.value().map(search -> new Search(search.subsets(), search.robust(), search.best().map(plan ->
            new Plan(plan.lights().stream().map(l -> new Light(l.id(), exact(l.x()), exact(l.y()), exact(l.z()))).toList(),
                exact(plan.worstInverseInfinityNorm())))));
        return new Result<>(value, result.reason(), result.work());
    }

    public static Result<Optional<Bounds>> reconstruct(List<Light> selected, List<ExactRational> readings,
            ExactRational error, IterationLimits limits, BooleanSupplier cancelled) {
        if (selected.size() != 6 || readings.size() != 6 || error.signum() < 0)
            throw new IllegalArgumentException("REQUIRE_SIX_LIGHTS_AND_NONNEGATIVE_ERROR");
        var result = CalibratedLightPlans.reconstruct(selected.stream().map(Light::calibrated).toList(),
            readings.stream().map(PhotometricDesign::fraction).toList(), fraction(error), limits(limits), cancelled);
        var value = result.value().map(region -> region.map(bounds -> new Bounds(
            bounds.lower().stream().map(PhotometricDesign::exact).toList(),
            bounds.upper().stream().map(PhotometricDesign::exact).toList())));
        return new Result<>(value, result.reason(), result.work());
    }

    private static CalibratedLightPlans.Limits limits(IterationLimits limits) {
        return new CalibratedLightPlans.Limits(limits.maximumWork(), limits.maximumTerms(), limits.timeoutMillis());
    }
    private static Fraction fraction(ExactRational r) { return new Fraction(r.numerator(), r.denominator()); }
    private static ExactRational exact(Fraction r) { return new ExactRational(r.numerator(), r.denominator()); }
}
