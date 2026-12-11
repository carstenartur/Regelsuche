package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Exact, bounded Darboux-polynomial discovery for planar rational vector fields.
 * A prescribed cofactor turns D(p) = q p into a homogeneous linear system.
 * Grid search is a finite SCoPe-inspired restriction, not the complete SCoPe algorithm.
 * Source: Duarte, Fagundes, Martins and da Mota (2026),
 * <a href="https://arxiv.org/abs/2612.09890v1">Prescribing the Cofactor</a>,
 * equation (2), section 5.1; inverse factors use section 5.4, Proposition 5.6.
 * Algorithm 5.2's face-family branching and closure are not implemented.
 */
public final class DarbouxPolynomials {
    public static final int MAX_DEGREE = 8;
    public static final int MAX_INPUT_BITS = 256;
    /**
     * A divergence coefficient adds at most two differentiated field coefficients.
     * Degree-eight differentiation adds at most three numerator bits; rational
     * addition can double the input denominator width and add one numerator bit.
     */
    public static final int MAX_COFACTOR_BITS = 2 * MAX_INPUT_BITS + 8;
    private DarbouxPolynomials() {}

    public record Field(SparsePolynomial<ExactRational> dx, SparsePolynomial<ExactRational> dy) {
        public Field {
            checkedPolynomial(dx);
            checkedPolynomial(dy);
            requireRing(dx, dy);
        }
    }

    public record Point(ExactRational x, ExactRational y) {
        public Point { checkedInput(x); checkedInput(y); }
    }

    public record Prescription(Field field, SparsePolynomial<ExactRational> cofactor, int maximumDegree) {
        public Prescription {
            Objects.requireNonNull(field);
            checkedPolynomial(cofactor, MAX_COFACTOR_BITS);
            requireRing(field.dx(), cofactor);
            checkedDegree(maximumDegree);
        }
    }

    public enum Pruning { NONE, NEWTON_AND_SINGULARITIES }
    public enum Status { COMPLETE_FOR_PRESCRIPTION, COMPLETE_FOR_GRID, INCONCLUSIVE }

    /** Zero must be in the grid, so removed Newton coefficients have a valid dense-grid embedding. */
    public record Search(Field field, int maximumDegree, List<ExactRational> coefficientGrid,
                         List<Point> singularities, Pruning pruning) {
        public Search {
            Objects.requireNonNull(field);
            checkedDegree(maximumDegree);
            coefficientGrid = List.copyOf(coefficientGrid);
            singularities = List.copyOf(singularities);
            Objects.requireNonNull(pruning);
            if (coefficientGrid.isEmpty() || coefficientGrid.size() > 33
                    || !coefficientGrid.contains(ExactRational.ZERO)
                    || new HashSet<>(coefficientGrid).size() != coefficientGrid.size()) {
                throw new IllegalArgumentException("GRID_REQUIRES_DISTINCT_VALUES_AND_ZERO");
            }
            coefficientGrid.forEach(DarbouxPolynomials::checkedInput);
            if (singularities.size() > 32 || new HashSet<>(singularities).size() != singularities.size()) {
                throw new IllegalArgumentException("INVALID_SINGULARITY_LIST");
            }
        }
    }

    /** Only the separate verifier can establish that this proposed identity is valid. */
    public record Certificate(Field source, SparsePolynomial<ExactRational> polynomial,
                              SparsePolynomial<ExactRational> cofactor) {
        public Certificate {
            Objects.requireNonNull(source);
            Objects.requireNonNull(polynomial);
            Objects.requireNonNull(cofactor);
        }
    }

    /**
     * On completion, certificates span each prescribed kernel, modulo constant
     * polynomials when the cofactor is zero. Inverse-factor discovery also retains
     * those constant directions. Inconclusive results can contain a partial basis.
     */
    public record Result(Status status, List<Certificate> certificates, String reason, long work,
                         int cofactorSupportSize, long cofactorCandidates,
                         long spectralRejections, long linearSolves) {
        public Result { certificates = List.copyOf(certificates); }
    }

    public static Result solve(Prescription request, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancellation);
        var certificates = new ArrayList<Certificate>();
        var tally = new DarbouxLinearSystem.Tally();
        try {
            DarbouxLinearSystem.solve(request, certificates, false, tally, work, cancellation);
            return result(Status.COMPLETE_FOR_PRESCRIPTION, certificates, "PRESCRIBED_KERNEL_COMPLETE", work,
                request.cofactor().termCount(), 1, 0, tally.solves);
        } catch (CertificateWork.Stop stop) {
            return result(Status.INCONCLUSIVE, certificates, stop.getMessage(), work,
                request.cofactor().termCount(), 1, 0, tally.solves);
        }
    }

    public static Result firstIntegrals(Field field, int degree, IterationLimits limits,
                                        BooleanSupplier cancellation) {
        return solve(new Prescription(field, SparsePolynomial.zero(field.dx().ring()), degree), limits, cancellation);
    }

    /** Searches polynomial inverse integrating factors V, satisfying D(V) = div(D) V. */
    public static Result inverseIntegratingFactors(Field field, int degree, IterationLimits limits,
                                                   BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        var certificates = new ArrayList<Certificate>();
        var tally = new DarbouxLinearSystem.Tally();
        try {
            var cofactor = DarbouxArithmetic.divergence(field, work);
            var request = new Prescription(field, cofactor, degree);
            DarbouxLinearSystem.solve(request, certificates, true, tally, work, cancellation);
            return result(Status.COMPLETE_FOR_PRESCRIPTION, certificates, "INVERSE_FACTOR_KERNEL_COMPLETE", work,
                cofactor.termCount(), 1, 0, tally.solves);
        } catch (CertificateWork.Stop stop) {
            return result(Status.INCONCLUSIVE, certificates, stop.getMessage(), work, 0, 1, 0, tally.solves);
        }
    }

    public static Result search(Search request, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancellation);
        var certificates = new ArrayList<Certificate>();
        int supportSize = 0;
        long candidates = 0;
        long rejections = 0;
        var tally = new DarbouxLinearSystem.Tally();
        try {
            var spectra = DarbouxSupport.spectra(request, work);
            var support = DarbouxSupport.cofactorSupport(request.field(), request.pruning(), work);
            supportSize = support.size();
            int[] digits = new int[supportSize];
            do {
                work.charge(1);
                candidates++;
                var terms = DarbouxArithmetic.terms(request.field().dx().ring());
                for (int i = 0; i < supportSize; i++) {
                    work.charge(1);
                    var value = request.coefficientGrid().get(digits[i]);
                    if (!value.isZero()) terms.put(support.get(i), value);
                }
                var cofactor = new SparsePolynomial<>(request.field().dx().ring(), terms);
                if (request.pruning() != Pruning.NONE
                        && !DarbouxSupport.spectralMatch(cofactor, request.maximumDegree(), spectra, work)) {
                    rejections++;
                    continue;
                }
                DarbouxLinearSystem.solve(new Prescription(request.field(), cofactor, request.maximumDegree()),
                    certificates, false, tally, work, cancellation);
            } while (advance(digits, request.coefficientGrid().size(), work));
            return result(Status.COMPLETE_FOR_GRID, certificates, "DECLARED_COFACTOR_GRID_COMPLETE", work,
                supportSize, candidates, rejections, tally.solves);
        } catch (CertificateWork.Stop stop) {
            return result(Status.INCONCLUSIVE, certificates, stop.getMessage(), work,
                supportSize, candidates, rejections, tally.solves);
        }
    }

    private static boolean advance(int[] digits, int radix, CertificateWork work) {
        for (int i = digits.length - 1; i >= 0; i--) {
            work.charge(1);
            if (++digits[i] < radix) return true;
            digits[i] = 0;
        }
        return false;
    }

    private static Result result(Status status, List<Certificate> certificates, String reason, CertificateWork work,
                                  int support, long candidates, long rejections, long solves) {
        return new Result(status, certificates, reason, work.used(), support, candidates, rejections, solves);
    }

    static List<Monomial> basis(int degree, CertificateWork work) {
        work.cells((long) (degree + 1) * (degree + 2) / 2);
        var result = new ArrayList<Monomial>();
        for (int total = 0; total <= degree; total++) {
            for (int x = total; x >= 0; x--) {
                work.charge(1);
                result.add(Monomial.of(x, total - x));
            }
        }
        return List.copyOf(result);
    }

    static void requireRing(SparsePolynomial<ExactRational> first, SparsePolynomial<ExactRational> second) {
        if (!first.ring().equals(second.ring())) throw new IllegalArgumentException("POLYNOMIAL_RING_MISMATCH");
    }

    private static void checkedPolynomial(SparsePolynomial<ExactRational> polynomial) {
        checkedPolynomial(polynomial, MAX_INPUT_BITS);
    }

    private static void checkedPolynomial(SparsePolynomial<ExactRational> polynomial, int bitLimit) {
        Objects.requireNonNull(polynomial);
        if (polynomial.ring().variableCount() != 2
                || polynomial.ring().coefficientDomain() != ExactRationalField.INSTANCE
                || polynomial.totalDegree() > MAX_DEGREE) {
            throw new IllegalArgumentException("EXPECTED_BOUNDED_PLANAR_RATIONAL_POLYNOMIAL");
        }
        polynomial.terms().values().forEach(value -> checkedInput(value, bitLimit));
    }

    private static void checkedInput(ExactRational value) {
        checkedInput(value, MAX_INPUT_BITS);
    }

    private static void checkedInput(ExactRational value, int bitLimit) {
        Objects.requireNonNull(value);
        if (Math.max(value.numerator().abs().bitLength(), value.denominator().bitLength()) > bitLimit) {
            throw new IllegalArgumentException("INPUT_COEFFICIENT_BIT_LIMIT");
        }
    }

    private static void checkedDegree(int degree) {
        if (degree < 1 || degree > MAX_DEGREE) throw new IllegalArgumentException("INVALID_DARBOUX_DEGREE");
    }
}
