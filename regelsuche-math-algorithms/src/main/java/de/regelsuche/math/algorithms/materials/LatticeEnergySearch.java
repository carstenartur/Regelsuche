package de.regelsuche.math.algorithms.materials;

import static de.regelsuche.scalar.ExactRational.*;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Exact infinite lattice-energy enclosures and bounded inverse design for inverse-power mixtures. */
public final class LatticeEnergySearch {
    private LatticeEnergySearch() {}
    /** Squared distance a*x*x+2*b*x*y+c*y*y; lowerEigenvalue is a supplied bound, checked separately. */
    public record Lattice(ExactRational a, ExactRational b, ExactRational c, ExactRational lowerEigenvalue) {
        public Lattice { Objects.requireNonNull(a); Objects.requireNonNull(b); Objects.requireNonNull(c); Objects.requireNonNull(lowerEigenvalue); }
    }
    /** A term coefficient*t^(-exponent), t=squared distance. Exponent>1 gives a summable 2D tail. */
    public record Power(int exponent, ExactRational coefficient) {
        public Power { Objects.requireNonNull(coefficient); if (exponent < 2) throw new IllegalArgumentException("NONSUMMABLE_POWER"); }
    }
    public record Potential(List<Power> terms) { public Potential { terms = List.copyOf(terms); } }
    public record Problem(Lattice lattice, Potential potential, int radius) {
        public Problem { Objects.requireNonNull(lattice); Objects.requireNonNull(potential); if (radius < 1) throw new IllegalArgumentException("INVALID_RADIUS"); }
    }
    /** Ordered-pair energy per particle: sum over nonzero lattice vectors, with no factor 1/2. */
    public record Certificate(Problem source, ExactRational lower, ExactRational upper) {
        public Certificate { Objects.requireNonNull(source); Objects.requireNonNull(lower); Objects.requireNonNull(upper); }
    }
    public record Result(Optional<Certificate> certificate, String reason, long work) {}
    public record Request(Lattice target, List<Lattice> competitors, List<Integer> exponents,
                          List<ExactRational> coefficientAlphabet, int radius, ExactRational requiredMargin) {
        public Request {
            Objects.requireNonNull(target); competitors = List.copyOf(competitors); exponents = List.copyOf(exponents);
            coefficientAlphabet = List.copyOf(coefficientAlphabet); Objects.requireNonNull(requiredMargin);
            if (radius < 1 || exponents.isEmpty() || coefficientAlphabet.isEmpty() || competitors.isEmpty()
                    || requiredMargin.signum() <= 0) throw new IllegalArgumentException("INVALID_LATTICE_SEARCH");
            for (int exponent : exponents) if (exponent < 2) throw new IllegalArgumentException("NONSUMMABLE_POWER");
        }
    }
    public record Design(Request source, Potential potential, Certificate target, List<Certificate> competitors) {
        public Design { Objects.requireNonNull(source); Objects.requireNonNull(potential); Objects.requireNonNull(target); competitors = List.copyOf(competitors); }
    }
    /** Complete means the coefficient grid was exhausted; no certificate can also mean overlapping bounds. */
    public record SearchResult(Optional<Design> design, boolean complete, String reason, long work, int candidatesChecked) {}
    /** This implication requires the stated external theorem; it is not a replay of its Lean proof. */
    public record ConditionalObstruction(Potential source, String theorem, boolean requiresExternalTheorem, long work) {}
    public record ClassResult(Optional<ConditionalObstruction> obstruction, String reason, long work) {}
    static final String TRIANGULAR_THEOREM = "openai/math family 090: density-one triangular universal energy minimality; forbids strictly smaller energy at the same density";

    public static Result certify(Problem source, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            var certificate = construct(source, work, cancellation, 0);
            return new Result(Optional.of(certificate), "VERIFIED_INFINITE_SUM", work.used());
        } catch (CertificateWork.Stop stop) { return new Result(Optional.empty(), stop.getMessage(), work.used()); }
    }

    public static SearchResult search(Request request, int maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        Design found = null;
        int checked = 0;
        try {
            long retained = requestCells(request) + 32L * (request.competitors().size() + 1)
                + 12L * request.exponents().size();
            work.cells(retained);
            validateRequest(request, work);
            int[] indices = new int[request.exponents().size()];
            boolean more = true;
            while (more) {
                work.charge(1);
                if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                var terms = new ArrayList<Power>();
                for (int i = 0; i < indices.length; i++) terms.add(new Power(request.exponents().get(i), request.coefficientAlphabet().get(indices[i])));
                var potential = new Potential(terms);
                var target = construct(new Problem(request.target(), potential, request.radius()), work, cancellation, retained);
                var others = new ArrayList<Certificate>();
                boolean wins = true;
                for (var lattice : request.competitors()) {
                    var other = construct(new Problem(lattice, potential, request.radius()), work, cancellation, retained);
                    others.add(other);
                    if (work.sub(other.lower(), target.upper()).compareTo(request.requiredMargin()) < 0) wins = false;
                }
                if (wins && found == null) {
                    var proposal = new Design(request, potential, target, others);
                    var verified = LatticeEnergyVerifier.verifyDesign(request, proposal, work.remainingLimits(retained), cancellation);
                    work.chargeCompleted(verified.work());
                    if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
                    found = proposal;
                }
                checked++;
                more = advance(indices, request.coefficientAlphabet().size(), work);
            }
            work.charge(0);
            return new SearchResult(Optional.ofNullable(found), true, "COMPLETE_COEFFICIENT_GRID", work.used(), checked);
        } catch (CertificateWork.Stop stop) { return new SearchResult(Optional.ofNullable(found), false, stop.getMessage(), work.used(), checked); }
    }

    /** Recognizes a sufficient completely-monotone class and exposes the dependency of a no-go deduction. */
    public static ClassResult triangularObstruction(Potential potential,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(potential);
        var work = new CertificateWork(limits, cancellation);
        try {
            work.cells(3L * potential.terms().size() + 8);
            for (var term : potential.terms()) {
                work.charge(1);
                // (-1)^k d^k t^-s = s(s+1)...(s+k-1)t^(-s-k) >= 0 for every k.
                if (work.check(term.coefficient()).signum() < 0) return new ClassResult(Optional.empty(), "OUTSIDE_SUFFICIENT_POSITIVE_MIXTURE_CLASS", work.used());
            }
            var proposal = new ConditionalObstruction(potential, TRIANGULAR_THEOREM, true, 0);
            var checked = LatticeEnergyVerifier.verifyObstruction(potential, proposal, work.remainingLimits(3L * potential.terms().size() + 8), cancellation);
            work.chargeCompleted(checked.work());
            if (!checked.valid()) throw new CertificateWork.Stop("OUTPUT_" + checked.reason());
            work.charge(0);
            return new ClassResult(Optional.of(new ConditionalObstruction(potential, TRIANGULAR_THEOREM, true, work.used())),
                "RECOGNIZED_WITH_EXTERNAL_THEOREM_DEPENDENCY", work.used());
        } catch (CertificateWork.Stop stop) { return new ClassResult(Optional.empty(), stop.getMessage(), work.used()); }
    }

    private static Certificate construct(Problem source, CertificateWork work, BooleanSupplier cancellation, long retained) {
        Objects.requireNonNull(source);
        work.cells(retained + 6L * source.potential().terms().size() + 48);
        validate(source.lattice(), work);
        var lower = ZERO;
        var upper = ZERO;
        int radius = source.radius();
        if (radius > 1_000_000) throw new CertificateWork.Stop("PATCH_LIMIT");
        work.charge((2L * radius + 1) * (2L * radius + 1));
        for (var term : source.potential().terms()) {
            var coefficient = work.check(term.coefficient());
            var sum = ZERO;
            for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) {
                work.charge(1);
                if (x == 0 && y == 0) continue;
                var q = work.add(work.add(work.mul(source.lattice().a(), integer((long) x * x)),
                    work.mul(source.lattice().b(), integer(2L * x * y))), work.mul(source.lattice().c(), integer((long) y * y)));
                sum = work.add(sum, work.div(ONE, power(q, term.exponent(), work)));
            }
            // Shell k has 8k points, q>=mu*k^2; sum_{k>R} k^(1-2s) <= integral_R^infinity.
            var tail = work.div(integer(8), work.mul(work.mul(power(source.lattice().lowerEigenvalue(), term.exponent(), work),
                integer(2L * term.exponent() - 2)), power(integer(radius), 2L * term.exponent() - 2, work)));
            var finite = work.mul(coefficient, sum);
            var remainder = work.mul(coefficient, tail);
            lower = work.add(lower, coefficient.signum() < 0 ? work.add(finite, remainder) : finite);
            upper = work.add(upper, coefficient.signum() > 0 ? work.add(finite, remainder) : finite);
        }
        var certificate = new Certificate(source, lower, upper);
        var verified = LatticeEnergyVerifier.verify(source, certificate, work.remainingLimits(retained + 3L * source.potential().terms().size() + 16), cancellation);
        work.chargeCompleted(verified.work());
        if (!verified.valid()) throw new CertificateWork.Stop("OUTPUT_" + verified.reason());
        return certificate;
    }

    static void validate(Lattice lattice, CertificateWork work) {
        var mu = work.check(lattice.lowerEigenvalue());
        var a = work.sub(lattice.a(), mu);
        var c = work.sub(lattice.c(), mu);
        if (mu.signum() <= 0 || a.signum() < 0 || c.signum() < 0
                || work.sub(work.mul(a, c), work.mul(lattice.b(), lattice.b())).signum() < 0)
            throw new CertificateWork.Stop("INVALID_COERCIVITY_BOUND");
    }
    static void validateRequest(Request request, CertificateWork work) {
        validate(request.target(), work);
        var determinant = work.sub(work.mul(request.target().a(), request.target().c()), work.mul(request.target().b(), request.target().b()));
        for (var lattice : request.competitors()) {
            validate(lattice, work);
            var other = work.sub(work.mul(lattice.a(), lattice.c()), work.mul(lattice.b(), lattice.b()));
            if (!determinant.equals(other)) throw new CertificateWork.Stop("DENSITY_MISMATCH");
        }
        work.check(request.requiredMargin());
        for (var coefficient : request.coefficientAlphabet()) work.check(coefficient);
    }
    static long requestCells(Request request) {
        return 12L + 5L * request.competitors().size() + request.exponents().size() + request.coefficientAlphabet().size();
    }
    static ExactRational power(ExactRational base, long exponent, CertificateWork work) {
        var value = ONE;
        while (exponent > 0) {
            work.charge(1);
            if ((exponent & 1) != 0) value = work.mul(value, base);
            exponent >>>= 1;
            if (exponent != 0) base = work.mul(base, base);
        }
        return value;
    }
    private static boolean advance(int[] indices, int radix, CertificateWork work) {
        for (int i = indices.length - 1; i >= 0; i--) {
            work.charge(1);
            if (++indices[i] < radix) return true;
            indices[i] = 0;
        }
        return false;
    }
}
