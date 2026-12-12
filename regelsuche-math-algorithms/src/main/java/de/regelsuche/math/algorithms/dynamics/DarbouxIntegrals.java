package de.regelsuche.math.algorithms.dynamics;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.ExactMatrix;
import de.regelsuche.math.algorithms.linalg.ExactLinearSystem.RowOrigin;
import de.regelsuche.math.algorithms.linalg.ExactRrefSolver;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.representation.RepresentationBridge.Budget;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

/**
 * Exact first integrals P + sum(lambda_i log|p_i|) from declared Darboux factors.
 * D(p_i)=q_i p_i reduces their construction to D(P)+sum(lambda_i q_i)=0.
 * Source: Duarte et al., arXiv:2612.09890v1, section 1.1 and equation (3);
 * this polynomial-plus-log ansatz and its bounded platform integration are an adaptation.
 */
public final class DarbouxIntegrals {
    public static final int MAX_FACTORS = 32;
    public static final String DOMAIN = "each connected real component where every listed factor is nonzero";
    private DarbouxIntegrals() { }

    public enum Form { POLYNOMIAL_LOGARITHMIC, RATIONAL_PRODUCT }
    public enum Status { COMPLETE_FOR_DECLARED_ANSATZ, INCONCLUSIVE }

    public record Request(DarbouxPolynomials.Field field, int maximumPolynomialDegree,
            List<DarbouxPolynomials.Certificate> factors) {
        public Request {
            Objects.requireNonNull(field);
            factors = List.copyOf(factors);
            if (maximumPolynomialDegree < 0 || maximumPolynomialDegree > DarbouxPolynomials.MAX_DEGREE
                    || factors.size() > MAX_FACTORS) throw new IllegalArgumentException("DARBOUX_INTEGRAL_INPUT_LIMIT");
            for (var factor : factors) {
                if (!field.equals(factor.source()) || factor.polynomial().isConstant())
                    throw new IllegalArgumentException("DARBOUX_INTEGRAL_FACTOR_SOURCE_OR_CONSTANT");
                DarbouxPolynomials.requireRing(field.dx(), factor.polynomial());
                DarbouxPolynomials.requireRing(field.dx(), factor.cofactor());
            }
        }
    }

    /** A coefficient of log|factor|, or an integer power when the form is RATIONAL_PRODUCT. */
    public record FactorTerm(SparsePolynomial<ExactRational> factor, ExactRational coefficient) {
        public FactorTerm { Objects.requireNonNull(factor); Objects.requireNonNull(coefficient); }
    }

    /** Proposed formula; construction alone does not establish a differential identity. */
    public record Certificate(DarbouxPolynomials.Field source, Form form,
            SparsePolynomial<ExactRational> polynomialPart, List<FactorTerm> factors) {
        public Certificate {
            Objects.requireNonNull(source); Objects.requireNonNull(form); Objects.requireNonNull(polynomialPart);
            factors = List.copyOf(factors);
        }
        public String domain() { return DOMAIN; }
    }

    /** Completeness is relative to the supplied factors and polynomial degree, modulo locally constant functions. */
    public record Result(Status status, List<Certificate> certificates, String reason, long work) {
        public Result { Objects.requireNonNull(status); certificates = List.copyOf(certificates); }
    }

    public static Result synthesize(Request request, IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(request);
        var work = new CertificateWork(limits, cancellation);
        var retained = new ArrayList<Certificate>();
        try {
            verifyFactors(request, work, cancellation);
            var basis = DarbouxPolynomials.basis(request.maximumPolynomialDegree(), work).stream()
                .filter(m -> m.totalDegree() != 0).toList();
            int columns = basis.size() + request.factors().size();
            if (columns == 0) return new Result(Status.COMPLETE_FOR_DECLARED_ANSATZ, retained, "EMPTY_DECLARED_ANSATZ", work.used());
            var images = new ArrayList<SparsePolynomial<ExactRational>>();
            var rows = new TreeSet<>(request.field().dx().ring().monomialComparator());
            long imageCells = factorCells(request);
            for (var monomial : basis) {
                // Reserve the accumulated images before creating the next derivative image.
                work.cells(imageCells + 8L * (request.field().dx().termCount() + request.field().dy().termCount() + 2));
                var polynomial = new SparsePolynomial<>(request.field().dx().ring(), java.util.Map.of(monomial, ExactRational.ONE));
                var image = DarbouxIntegralArithmetic.along(request.field(), polynomial, work);
                imageCells += image.termCount();
                work.cells(imageCells);
                images.add(image);
            }
            for (var factor : request.factors()) images.add(factor.cofactor());
            images.forEach(p -> rows.addAll(p.terms().keySet()));
            if (rows.isEmpty()) rows.add(Monomial.one(2));
            long workspace = 8L * rows.size() * (columns + 1) + 6L * columns * (columns + 1) + factorCells(request);
            work.cells(workspace);
            var matrix = new ArrayList<List<Rational>>();
            var origins = new ArrayList<RowOrigin>();
            for (var row : rows) {
                var values = new ArrayList<Rational>();
                for (var image : images) {
                    work.charge(1);
                    values.add(Rational.fromExact(work.check(image.terms().getOrDefault(row, ExactRational.ZERO))));
                }
                matrix.add(values); origins.add(new RowOrigin(origins.size(), "integral derivative " + row.canonicalMaterial()));
            }
            var reduction = new ExactRrefSolver().solveHomogeneous(new ExactMatrix(matrix),
                IntStream.range(0, columns).mapToObj(i -> "h" + i).toList(), origins,
                new Budget((int) Math.min(Integer.MAX_VALUE, work.remainingLimits().maximumWork())), work::charge);
            if (reduction.status() == ExactRrefSolver.Status.BUDGET_INCONCLUSIVE) throw new CertificateWork.Stop("WORK_LIMIT");
            var kernel = reduction.reduction().orElseThrow(() -> new IllegalStateException("DARBOUX_INTEGRAL_RREF_FAILED"));
            for (var vector : kernel.nullspaceBasis()) {
                var coefficients = vector.values().stream().map(r -> work.check(r.exactValue())).toList();
                var certificate = certificate(request, basis, coefficients, work);
                retainVerified(request.field(), certificate, retained, workspace, work, cancellation);
                if (certificate.polynomialPart().isZero() && !certificate.factors().isEmpty())
                    retainVerified(request.field(), rationalProduct(certificate, work), retained, workspace, work, cancellation);
            }
            return new Result(Status.COMPLETE_FOR_DECLARED_ANSATZ, retained, "DECLARED_INTEGRAL_ANSATZ_COMPLETE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.INCONCLUSIVE, retained, stop.getMessage(), work.used());
        }
    }

    private static void verifyFactors(Request request, CertificateWork work, BooleanSupplier cancellation) {
        long cells = factorCells(request);
        work.cells(cells);
        for (var factor : request.factors()) {
            var verified = DarbouxVerifier.verify(request.field(), factor, work.remainingLimits(cells), cancellation);
            work.chargeCompleted(verified.work());
            if (verified.inconclusive()) throw new CertificateWork.Stop(verified.reason());
            if (!verified.valid()) throw new IllegalArgumentException("INVALID_DARBOUX_INTEGRAL_FACTOR: " + verified.reason());
        }
    }

    private static Certificate certificate(Request request, List<Monomial> basis, List<ExactRational> vector,
            CertificateWork work) {
        var scale = vector.stream().filter(v -> !v.isZero()).findFirst().orElseThrow();
        var terms = DarbouxArithmetic.terms(request.field().dx().ring());
        for (int i = 0; i < basis.size(); i++) {
            var value = work.div(vector.get(i), scale);
            if (!value.isZero()) terms.put(basis.get(i), value);
        }
        var factors = new ArrayList<FactorTerm>();
        for (int i = 0; i < request.factors().size(); i++) {
            var value = work.div(vector.get(basis.size() + i), scale);
            if (!value.isZero()) factors.add(new FactorTerm(request.factors().get(i).polynomial(), value));
        }
        return new Certificate(request.field(), Form.POLYNOMIAL_LOGARITHMIC,
            new SparsePolynomial<>(request.field().dx().ring(), terms), factors);
    }

    private static Certificate rationalProduct(Certificate additive, CertificateWork work) {
        BigInteger denominator = BigInteger.ONE;
        for (var term : additive.factors()) {
            var next = term.coefficient().denominator();
            denominator = work.check(denominator.divide(denominator.gcd(next)).multiply(next));
        }
        var integer = ExactRational.integer(denominator);
        var powers = new ArrayList<FactorTerm>();
        for (var term : additive.factors()) powers.add(new FactorTerm(term.factor(), work.mul(term.coefficient(), integer)));
        return new Certificate(additive.source(), Form.RATIONAL_PRODUCT, additive.polynomialPart(), powers);
    }

    private static void retainVerified(DarbouxPolynomials.Field field, Certificate certificate,
            List<Certificate> retained, long workspace, CertificateWork work, BooleanSupplier cancellation) {
        long live = workspace + cells(retained) + cells(List.of(certificate));
        var verified = DarbouxIntegralVerifier.verify(field, certificate, work.remainingLimits(live), cancellation);
        work.chargeCompleted(verified.work());
        if (verified.inconclusive()) throw new CertificateWork.Stop(verified.reason());
        if ("LOCALLY_CONSTANT_INTEGRAL".equals(verified.reason())) return;
        if (!verified.valid()) throw new IllegalStateException("DARBOUX_INTEGRAL_CERTIFICATE_REJECTED: " + verified.reason());
        work.cells(live);
        retained.add(certificate);
    }

    private static long factorCells(Request request) {
        return request.factors().stream().mapToLong(c -> 1L + c.polynomial().termCount() + c.cofactor().termCount()).sum();
    }

    static long cells(List<Certificate> certificates) {
        long total = 0;
        for (var certificate : certificates) {
            total += 1L + certificate.polynomialPart().termCount();
            for (var factor : certificate.factors()) total += 1L + factor.factor().termCount();
        }
        return total;
    }
}
