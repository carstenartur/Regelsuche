package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.math.algorithms.linalg.ExactRrefReduction;
import de.regelsuche.math.algorithms.linalg.ExactRrefSolver;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.representation.RepresentationBridge.Budget;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

/**
 * Grid-free rational cofactor interpolation at verified rational singularities.
 * Implements Duarte et al., arXiv:2612.09890v1, Corollary 4.4 and closure (C1),
 * on the entire shifted Newton support. Full column rank is required; face-family
 * factoring and algebraic singularity solving are not silently substituted.
 */
public final class DarbouxSpectralSearch {
    private DarbouxSpectralSearch() { }
    public enum Status { COMPLETE_FOR_RATIONAL_COFACTORS, INCONCLUSIVE }

    public record Request(DarbouxPolynomials.Field field, int maximumDegree, List<DarbouxPolynomials.Point> singularities) {
        public Request {
            Objects.requireNonNull(field); singularities = List.copyOf(singularities);
            new DarbouxPolynomials.Search(field, maximumDegree, List.of(ExactRational.ZERO), singularities,
                DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES);
        }
    }

    /** Complete means rational coefficients at the declared degree, only after full-rank enumeration finishes. */
    public record Result(Status status, List<DarbouxPolynomials.Certificate> certificates, String reason, long work,
            int cofactorSupportSize, int interpolationRank, long spectralAssignments, long spectralRejections,
            long linearSolves, List<DarbouxPolynomials.Point> interpolationPoints) {
        public Result { Objects.requireNonNull(status); certificates = List.copyOf(certificates);
            interpolationPoints = List.copyOf(interpolationPoints); }
    }

    /** Exact automatic point discovery for the explicitly supported rational field classes, then the same C1 search. */
    public static Result searchAutomatically(DarbouxPolynomials.Field field, int maximumDegree, IterationLimits limits,
            BooleanSupplier cancellation) {
        new Request(field, maximumDegree, List.of());
        var work = new CertificateWork(limits, cancellation);
        try {
            var points = DarbouxRationalSingularities.discover(field, work.remainingLimits(), cancellation);
            work.chargeCompleted(points.work());
            if (points.status() != DarbouxRationalSingularities.Status.COMPLETE_RATIONAL_POINTS)
                return new Result(Status.INCONCLUSIVE, List.of(), points.reason(), work.used(), 0, 0, 0, 0, 0, List.of());
            var result = search(new Request(field, maximumDegree, points.points()), work.remainingLimits(3L * points.points().size()), cancellation);
            work.chargeCompleted(result.work());
            return new Result(result.status(), result.certificates(), result.reason(), work.used(), result.cofactorSupportSize(),
                result.interpolationRank(), result.spectralAssignments(), result.spectralRejections(), result.linearSolves(), result.interpolationPoints());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.INCONCLUSIVE, List.of(), stop.getMessage(), work.used(), 0, 0, 0, 0, 0, List.of());
        }
    }

    public static Result search(Request request, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancellation);
        var certificates = new ArrayList<DarbouxPolynomials.Certificate>();
        var tally = new DarbouxLinearSystem.Tally();
        var selected = new ArrayList<DarbouxPolynomials.Point>();
        int supportSize = 0;
        int rank = 0;
        long assignments = 0;
        long rejections = 0;
        try {
            var support = DarbouxSupport.cofactorSupport(request.field(), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES, work);
            supportSize = support.size();
            var spectra = DarbouxSupport.spectra(new DarbouxPolynomials.Search(request.field(), request.maximumDegree(),
                List.of(ExactRational.ZERO), request.singularities(), DarbouxPolynomials.Pruning.NEWTON_AND_SINGULARITIES), work);
            if (support.isEmpty()) {
                prescribed(request, SparsePolynomial.zero(request.field().dx().ring()), certificates, tally, 0, work, cancellation);
                return result(Status.COMPLETE_FOR_RATIONAL_COFACTORS, certificates, "EMPTY_SUPPORT_ZERO_COFACTOR_COMPLETE",
                    work, 0, 0, 1, 0, tally.solves, selected);
            }
            if (spectra.isEmpty()) return result(Status.INCONCLUSIVE, certificates, "INSUFFICIENT_SINGULARITY_RANK",
                work, supportSize, 0, 0, 0, 0, selected);
            var evaluation = new ArrayList<List<Rational>>();
            for (var monomial : support) {
                var row = new ArrayList<Rational>();
                for (var spectrum : spectra) row.add(Rational.fromExact(monomialValue(monomial, spectrum.point(), work)));
                evaluation.add(row);
            }
            long workspace = 16L * supportSize * (spectra.size() + supportSize + 1);
            work.cells(workspace);
            var pivots = reduce(evaluation, work).coefficientPivots();
            rank = pivots.size();
            if (rank != supportSize) return result(Status.INCONCLUSIVE, certificates, "INSUFFICIENT_SINGULARITY_RANK",
                work, supportSize, rank, 0, 0, 0, selected);
            var selectedSpectra = new ArrayList<DarbouxSupport.Spectrum>();
            var inverseSystem = new ArrayList<List<Rational>>();
            for (int i = 0; i < supportSize; i++) {
                int pointIndex = pivots.get(i).column();
                selected.add(spectra.get(pointIndex).point()); selectedSpectra.add(spectra.get(pointIndex));
                var row = new ArrayList<Rational>();
                for (int j = 0; j < supportSize; j++) row.add(evaluation.get(j).get(pointIndex));
                for (int j = 0; j < supportSize; j++) row.add(i == j ? Rational.ONE.negate() : Rational.ZERO);
                inverseSystem.add(row);
            }
            var inverseColumns = reduce(inverseSystem, work).nullspaceBasis();
            var values = new ArrayList<List<ExactRational>>();
            for (var spectrum : selectedSpectra) values.add(rationalSpectralValues(spectrum, request.maximumDegree(), work));
            int[] digits = new int[supportSize];
            do {
                work.charge(1); assignments++;
                var terms = DarbouxArithmetic.terms(request.field().dx().ring());
                for (int i = 0; i < supportSize; i++) {
                    var coefficient = ExactRational.ZERO;
                    for (int j = 0; j < supportSize; j++) coefficient = work.add(coefficient,
                        work.mul(inverseColumns.get(j).get(i).exactValue(), values.get(j).get(digits[j])));
                    if (Math.max(coefficient.numerator().abs().bitLength(), coefficient.denominator().bitLength())
                            > DarbouxPolynomials.MAX_COFACTOR_BITS) throw new CertificateWork.Stop("COFACTOR_INPUT_BIT_LIMIT");
                    if (!coefficient.isZero()) terms.put(support.get(i), coefficient);
                }
                var cofactor = new SparsePolynomial<>(request.field().dx().ring(), terms);
                if (!DarbouxSupport.spectralMatch(cofactor, request.maximumDegree(), spectra, work)) { rejections++; continue; }
                prescribed(request, cofactor, certificates, tally, workspace, work, cancellation);
            } while (advance(digits, values, work));
            return result(Status.COMPLETE_FOR_RATIONAL_COFACTORS, certificates, "FULL_RANK_RATIONAL_SPECTRUM_COMPLETE",
                work, supportSize, rank, assignments, rejections, tally.solves, selected);
        } catch (CertificateWork.Stop stop) {
            return result(Status.INCONCLUSIVE, certificates, stop.getMessage(), work, supportSize, rank,
                assignments, rejections, tally.solves, selected);
        }
    }

    private static void prescribed(Request request, SparsePolynomial<ExactRational> cofactor,
            List<DarbouxPolynomials.Certificate> certificates, DarbouxLinearSystem.Tally tally,
            long retainedWorkspace, CertificateWork work, BooleanSupplier cancellation) {
        var nested = new CertificateWork(work.remainingLimits(retainedWorkspace), cancellation);
        try { DarbouxLinearSystem.solve(new DarbouxPolynomials.Prescription(request.field(), cofactor, request.maximumDegree()),
            certificates, false, tally, nested, cancellation); }
        finally { work.chargeCompleted(nested.used()); }
    }

    private static ExactRrefReduction reduce(List<List<Rational>> matrix, CertificateWork work) {
        int columns = matrix.getFirst().size();
        work.cells(8L * matrix.size() * (columns + 1) + 6L * columns * (columns + 1));
        var result = new ExactRrefSolver().solveHomogeneous(new ExactMatrix(matrix),
            IntStream.range(0, columns).mapToObj(i -> "s" + i).toList(),
            IntStream.range(0, matrix.size()).mapToObj(i -> new RowOrigin(i, "spectral interpolation row " + i)).toList(),
            new Budget((int) Math.min(Integer.MAX_VALUE, work.remainingLimits().maximumWork())), work::charge);
        if (result.status() == ExactRrefSolver.Status.BUDGET_INCONCLUSIVE) throw new CertificateWork.Stop("WORK_LIMIT");
        return result.reduction().orElseThrow(() -> new IllegalStateException("DARBOUX_SPECTRAL_RREF_FAILED"));
    }

    private static List<ExactRational> rationalSpectralValues(DarbouxSupport.Spectrum spectrum, int degree,
            CertificateWork work) {
        var values = new TreeSet<ExactRational>();
        var discriminant = work.check(spectrum.discriminant());
        ExactRational root = null;
        if (discriminant.numerator().signum() >= 0) {
            var numerator = work.check(discriminant.numerator().sqrt());
            var denominator = work.check(discriminant.denominator().sqrt());
            if (numerator.multiply(numerator).equals(discriminant.numerator())
                    && denominator.multiply(denominator).equals(discriminant.denominator())) root = new ExactRational(numerator, denominator);
        }
        if (root == null) {
            // A rational value requires equal multiplicities for an irrational or nonreal conjugate pair.
            for (int k = 0; k <= degree / 2; k++) values.add(work.mul(ExactRational.integer(k), spectrum.trace()));
        } else {
            var first = work.div(work.add(spectrum.trace(), root), ExactRational.integer(2));
            var second = work.div(work.sub(spectrum.trace(), root), ExactRational.integer(2));
            for (int i = 0; i <= degree; i++) for (int j = 0; j <= degree - i; j++) values.add(work.add(
                work.mul(ExactRational.integer(i), first), work.mul(ExactRational.integer(j), second)));
        }
        return List.copyOf(values);
    }

    private static ExactRational monomialValue(Monomial monomial, DarbouxPolynomials.Point point, CertificateWork work) {
        var value = ExactRational.ONE;
        for (int i = 0; i < monomial.exponent(0); i++) value = work.mul(value, point.x());
        for (int i = 0; i < monomial.exponent(1); i++) value = work.mul(value, point.y());
        return value;
    }

    private static boolean advance(int[] digits, List<List<ExactRational>> values, CertificateWork work) {
        for (int i = digits.length - 1; i >= 0; i--) {
            work.charge(1);
            if (++digits[i] < values.get(i).size()) return true;
            digits[i] = 0;
        }
        return false;
    }

    private static Result result(Status status, List<DarbouxPolynomials.Certificate> certificates, String reason,
            CertificateWork work, int support, int rank, long assignments, long rejected, long solves,
            List<DarbouxPolynomials.Point> points) {
        return new Result(status, certificates, reason, work.used(), support, rank, assignments, rejected, solves, points);
    }
}
