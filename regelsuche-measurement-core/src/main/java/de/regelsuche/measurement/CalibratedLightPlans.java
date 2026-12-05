package de.regelsuche.measurement;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Six-light Lambertian designs with unknown constant ambient and at most one arbitrary corrupted exposure. */
public final class CalibratedLightPlans {
    private CalibratedLightPlans() {}

    /** Effective, irradiance-weighted, calibrated directions in a common coordinate system. */
    public record Light(String id, Fraction x, Fraction y, Fraction z) {
        public Light {
            if (id.isBlank()) throw new IllegalArgumentException("EMPTY_LIGHT_ID");
            Objects.requireNonNull(x); Objects.requireNonNull(y); Objects.requireNonNull(z);
        }
        public static Light decimal(String id, java.math.BigDecimal x, java.math.BigDecimal y, java.math.BigDecimal z) {
            return new Light(id, Fraction.decimal(x), Fraction.decimal(y), Fraction.decimal(z));
        }
        Fraction[] row() { return new Fraction[] {Fraction.ONE, x, y, z}; }
    }
    public record Plan(List<Light> lights, Fraction worstInverseInfinityNorm) {
        public Plan { lights = List.copyOf(lights); }
        public List<String> lightIds() { return lights.stream().map(Light::id).toList(); }
    }
    public record Search(long subsets, long robust, Optional<Plan> best) {}
    /** Order is ambient, g_x, g_y, g_z where g is albedo times normal. */
    public record Bounds(List<Fraction> lower, List<Fraction> upper) {
        public Bounds { lower = List.copyOf(lower); upper = List.copyOf(upper); }
    }
    /** Empty value denotes a resource stop; a complete empty feasible region is an explicit inner Optional. */
    public record Result<T>(Optional<T> value, String reason, long work) {}

    public record Limits(long maximumWork, int maximumTerms, long timeoutMillis) {
        public Limits {
            if (maximumWork < 1 || maximumTerms < 1 || timeoutMillis < 1)
                throw new IllegalArgumentException("INVALID_PHOTOMETRY_LIMITS");
        }
    }

    /** Convenience for calibrated display catalogues. A resource stop is distinct from an empty feasible set. */
    public static Search search(List<Light> lights) {
        var calculation = search(lights, 200_000, new Limits(30_000_000L, 1_000_000, 30_000), () -> false);
        return calculation.value().orElseThrow(() -> new IllegalStateException(calculation.reason()));
    }

    public static Result<Search> search(List<Light> input, long candidateLimit, Limits limits,
            BooleanSupplier cancelled) {
        if (candidateLimit < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new PhotometryWork(limits, cancelled);
        try {
            var lights = source(input, work);
            int n = lights.size();
            var masks = combinations(n, 6, candidateLimit, 12L*n, work);
            var quartets = combinations(n, 4, Long.MAX_VALUE, 12L*n + 4L*masks.size(), work);
            work.cells(12L*n + 4L*masks.size() + 12L*quartets.size() + 160);
            var norms = new java.util.HashMap<Long,Fraction>();
            for (long mask : quartets) {
                var basis = new FourLightBasis(lights, mask, work);
                if (basis.inverse != null) norms.put(mask, basis.norm(work));
            }
            long robust = 0;
            Plan best = null;
            for (long mask : masks) {
                Fraction worst = worst(mask, norms, work);
                if (worst == null) continue;
                robust++;
                if (best == null || worst.compareTo(best.worstInverseInfinityNorm()) < 0)
                    best = new Plan(select(lights, mask), worst);
            }
            work.charge(0);
            return new Result<>(Optional.of(new Search(masks.size(), robust, Optional.ofNullable(best))),
                "COMPLETE", work.used());
        } catch (PhotometryWork.Stop stop) {
            return new Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static List<Light> source(List<Light> input, PhotometryWork work) {
        if (input.size() < 6) throw new IllegalArgumentException("AT_LEAST_SIX_LIGHTS");
        if (input.size() > 62) throw new PhotometryWork.Stop("LIGHT_CATALOGUE_LIMIT");
        var lights = List.copyOf(input);
        var names = new HashSet<String>();
        for (var l : lights) {
            if (!names.add(l.id())) throw new IllegalArgumentException("DUPLICATE_LIGHT_ID");
            work.check(l.x()); work.check(l.y()); work.check(l.z());
        }
        return lights;
    }

    private static List<Long> combinations(int n, int k, long maximum, long retained, PhotometryWork work) {
        long count = 1;
        for (int i = 0; i < k; i++) count = count * (n-i) / (i+1);
        if (count > maximum) throw new PhotometryWork.Stop("CANDIDATE_LIMIT");
        work.cells(retained + 4*count + 160);
        var result = new ArrayList<Long>((int)count);
        long mask = (1L << k) - 1;
        for (long i = 0; i < count; i++) {
            work.charge(1);
            result.add(mask);
            long bottom = Long.lowestOneBit(mask), carry = mask + bottom;
            mask = carry | (((mask ^ carry) >>> 2) / bottom);
        }
        return result;
    }

    private static Fraction worst(long mask, java.util.Map<Long,Fraction> norms, PhotometryWork work) {
        var worst = Fraction.ZERO;
        for (long s = mask; s > 0; s = (s-1) & mask) {
            work.charge(1);
            if (Long.bitCount(s) != 4) continue;
            var norm = norms.get(s);
            if (norm == null) return null;
            if (norm.compareTo(worst) > 0) worst = norm;
        }
        return worst;
    }

    private static List<Light> select(List<Light> lights, long mask) {
        var selected = new ArrayList<Light>(6);
        while (mask != 0) {
            selected.add(lights.get(Long.numberOfTrailingZeros(mask)));
            mask &= mask - 1;
        }
        return selected;
    }

    /**
     * Exact coordinate ranges over the union of six bounded polytopes. Each explanation must fit at least
     * five closed slabs. Every vertex is the intersection of four active, independent slab faces.
     */
    public static Result<Optional<Bounds>> reconstruct(List<Light> selected, List<Fraction> readings,
            Fraction error, Limits limits, BooleanSupplier cancelled) {
        if (selected.size() != 6 || readings.size() != 6 || error.signum() < 0)
            throw new IllegalArgumentException("REQUIRE_SIX_LIGHTS_AND_NONNEGATIVE_ERROR");
        var work = new PhotometryWork(limits, cancelled);
        try {
            var lights = source(selected, work);
            var values = List.copyOf(readings);
            work.check(error);
            values.forEach(work::check);
            var extrema = new Extrema();
            for (long quartet : combinations(6, 4, 15, 96, work)) {
                var basis = new FourLightBasis(lights, quartet, work);
                if (basis.inverse == null) throw new IllegalArgumentException("PLAN_NOT_ONE_ERROR_CORRECTING");
                for (int signs = 0; signs < (error.isZero() ? 1 : 16); signs++) {
                    var point = basis.vertex(signs, values, error, work);
                    if (fits(lights, values, point, error, work)) extrema.include(point);
                }
            }
            work.charge(0);
            return new Result<>(Optional.of(extrema.bounds()), "COMPLETE", work.used());
        } catch (PhotometryWork.Stop stop) {
            return new Result<>(Optional.empty(), stop.getMessage(), work.used());
        }
    }

    private static boolean fits(List<Light> lights, List<Fraction> values, Fraction[] point,
            Fraction error, PhotometryWork work) {
        int missed = 0;
        for (int i = 0; i < lights.size(); i++) {
            var row = lights.get(i).row();
            var predicted = FourLightBasis.dot(row, point, work);
            if (work.sub(predicted, values.get(i)).abs().compareTo(error) > 0 && ++missed > 1) return false;
        }
        return true;
    }

    private static final class Extrema {
        private Fraction[] low, high;
        void include(Fraction[] point) {
            if (low == null) { low = point.clone(); high = point.clone(); return; }
            for (int i = 0; i < 4; i++) {
                if (point[i].compareTo(low[i]) < 0) low[i] = point[i];
                if (point[i].compareTo(high[i]) > 0) high[i] = point[i];
            }
        }
        Optional<Bounds> bounds() {
            return low == null ? Optional.empty() : Optional.of(new Bounds(List.of(low), List.of(high)));
        }
    }
}
