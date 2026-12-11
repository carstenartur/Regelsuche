package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.math.algorithms.linalg.ExactRrefSolver;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.representation.RepresentationBridge.Budget;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

/** Coefficient compilation and exact-kernel reuse; no second rational elimination implementation. */
final class DarbouxLinearSystem {
    private DarbouxLinearSystem() {}
    static final class Tally { long solves; }

    static void solve(DarbouxPolynomials.Prescription request, List<DarbouxPolynomials.Certificate> certificates,
                      boolean includeConstants,
                      Tally tally, CertificateWork work, BooleanSupplier cancellation) {
        var basis = DarbouxPolynomials.basis(request.maximumDegree(), work);
        var images = new ArrayList<Map<Monomial, ExactRational>>();
        var rows = new TreeSet<>(request.field().dx().ring().monomialComparator());
        long retained = retained(certificates);
        for (var monomial : basis) {
            var image = image(request, monomial, work);
            images.add(image);
            rows.addAll(image.keySet());
            work.cells(retained + (long) basis.size() * (rows.size() + 1));
        }
        // The zero operator still needs a single all-zero row for the existing RREF representation.
        if (rows.isEmpty()) rows.add(Monomial.one(2));
        // Reserve matrix copies plus a possibly full-dimensional nullspace and
        // particular solution, including construction and canonical certificate copies.
        long workspaceCells = 6L * rows.size() * (basis.size() + 1)
            + 4L * basis.size() * (basis.size() + 1);
        work.cells(retained + workspaceCells);
        var matrix = new ArrayList<List<Rational>>();
        var origins = new ArrayList<RowOrigin>();
        for (var row : rows) {
            var coefficients = new ArrayList<Rational>();
            for (var image : images) {
                work.charge(1);
                coefficients.add(Rational.fromExact(image.getOrDefault(row, ExactRational.ZERO)));
            }
            matrix.add(coefficients);
            origins.add(new RowOrigin(origins.size(), "coefficient " + row.canonicalMaterial()));
        }
        var variables = IntStream.range(0, basis.size()).mapToObj(i -> "p" + i).toList();
        int allowance = (int) Math.min(Integer.MAX_VALUE, work.remainingLimits().maximumWork());
        tally.solves++;
        var result = new ExactRrefSolver().solveHomogeneous(new ExactMatrix(matrix), variables, origins,
            new Budget(allowance), work::charge);
        work.charge(0);
        if (result.status() == ExactRrefSolver.Status.BUDGET_INCONCLUSIVE) throw new CertificateWork.Stop("WORK_LIMIT");
        var reduction = result.reduction().orElseThrow(() -> new IllegalStateException("DARBOUX_RREF_FAILED"));
        for (var vector : reduction.nullspaceBasis()) {
            var terms = DarbouxArithmetic.terms(request.field().dx().ring());
            for (int i = 0; i < basis.size(); i++) {
                work.charge(1);
                var coefficient = work.check(vector.get(i).exactValue());
                if (!coefficient.isZero()) terms.put(basis.get(i), coefficient);
            }
            var polynomial = new SparsePolynomial<>(request.field().dx().ring(), terms);
            if (polynomial.isConstant() && !includeConstants) continue;
            var scale = polynomial.leadingCoefficient();
            var normalized = DarbouxArithmetic.terms(polynomial.ring());
            for (var term : polynomial.terms().entrySet()) {
                normalized.put(term.getKey(), work.div(term.getValue(), scale));
            }
            var certificate = new DarbouxPolynomials.Certificate(request.field(),
                new SparsePolynomial<>(polynomial.ring(), normalized), request.cofactor());
            var verification = DarbouxVerifier.verify(request.field(), certificate,
                work.remainingLimits(retained + workspaceCells), cancellation);
            work.chargeCompleted(verification.work());
            work.charge(0);
            if (!verification.valid()) {
                if (verification.inconclusive()) throw new CertificateWork.Stop(verification.reason());
                throw new IllegalStateException("DARBOUX_CERTIFICATE_REJECTED: " + verification.reason());
            }
            retained += 1L + certificate.polynomial().termCount() + certificate.cofactor().termCount();
            work.cells(retained + workspaceCells);
            certificates.add(certificate);
        }
    }

    private static long retained(List<DarbouxPolynomials.Certificate> certificates) {
        long count = 0;
        for (var certificate : certificates) count += 1L + certificate.polynomial().termCount()
            + certificate.cofactor().termCount();
        return count;
    }

    private static Map<Monomial, ExactRational> image(DarbouxPolynomials.Prescription request, Monomial monomial,
                                                     CertificateWork work) {
        var result = DarbouxArithmetic.terms(request.field().dx().ring());
        for (int axis = 0; axis < 2; axis++) {
            int power = monomial.exponent(axis);
            if (power == 0) continue;
            var derivative = Monomial.of(monomial.exponent(0) - (axis == 0 ? 1 : 0),
                monomial.exponent(1) - (axis == 1 ? 1 : 0));
            var component = axis == 0 ? request.field().dx() : request.field().dy();
            for (var term : component.terms().entrySet()) {
                var coefficient = work.mul(term.getValue(), ExactRational.integer(power));
                DarbouxArithmetic.merge(result, derivative.multiply(term.getKey()), coefficient, work);
            }
        }
        for (var term : request.cofactor().terms().entrySet()) {
            DarbouxArithmetic.merge(result, monomial.multiply(term.getKey()), term.getValue().negate(), work);
        }
        return result;
    }
}
