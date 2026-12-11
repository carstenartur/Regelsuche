package de.regelsuche.math.algorithms.scientific;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Exact real-domain obligations for rational scientific expressions on an explicit closed box.
 * Binary64 literals are interpreted as their exact rational values. Certificates do not assert
 * absence of floating-point overflow, correct rounding, or that a fitted expression is a true law.
 */
public final class ScientificFormulaConstraints {
    private ScientificFormulaConstraints() {}

    public enum Status { CERTIFIED, VIOLATED, INCONCLUSIVE, UNSUPPORTED, UNAVAILABLE }

    /** Properties supplied by the caller, never inferred as hard constraints from observed targets. */
    public record Requirements(boolean nonnegative, List<Integer> nondecreasingAxes) {
        public Requirements {
            nondecreasingAxes = List.copyOf(nondecreasingAxes);
            if (nondecreasingAxes.stream().anyMatch(axis -> axis < 0 || axis > 1)
                    || nondecreasingAxes.stream().distinct().count() != nondecreasingAxes.size()) {
                throw new IllegalArgumentException("invalid or duplicate monotonicity axis");
            }
        }
        public static Requirements domainOnly() { return new Requirements(false, List.of()); }
    }

    public record Obligation(String property, SparsePolynomial polynomial, boolean strict, int sign,
                             Optional<BernsteinPositivity.Certificate> certificate) {
        public Obligation {
            Objects.requireNonNull(property);
            Objects.requireNonNull(polynomial);
            Objects.requireNonNull(certificate);
            if (sign != 1 && sign != -1) throw new IllegalArgumentException("sign must be one or minus one");
        }
    }

    public record Result(Status status, String reason, List<Obligation> obligations,
                         Optional<List<ExactRational>> counterexample, long work) {
        public Result {
            Objects.requireNonNull(status);
            Objects.requireNonNull(reason);
            obligations = List.copyOf(obligations);
            counterexample = counterexample.map(List::copyOf);
            if (work < 0) throw new IllegalArgumentException("negative work");
        }
    }

    public record Verification(boolean valid, String reason, long work) {}
    private record Required(String property, SparsePolynomial polynomial, boolean nonzero) {}

    public static Result check(ScientificFormula formula, List<BernsteinPositivity.Interval> box,
            Requirements requirements, int maximumDepth, IterationLimits limits) {
        Objects.requireNonNull(formula);
        Objects.requireNonNull(requirements);
        box = List.copyOf(box);
        if (maximumDepth < 0 || maximumDepth > 16) throw new IllegalArgumentException("subdivision depth outside 0..16");
        var work = new CertificateWork(limits, () -> false);
        try {
            var converter = new RationalFormulaPolynomial(box.size(), work);
            var required = requirements(formula, requirements, converter, box.size());
            var obligations = new ArrayList<Obligation>();
            long retained = converter.retainedCells();
            for (var item : required) {
                var witness = counterexample(item, box, work);
                if (witness.isPresent()) return new Result(Status.VIOLATED, item.property(), List.of(), witness, work.used());
                var proof = prove(item.polynomial(), box, maximumDepth, retained, work);
                int sign = 1;
                if (item.nonzero() && (proof.isEmpty() || proof.get().claim() != BernsteinPositivity.Claim.STRICTLY_POSITIVE)) {
                    sign = -1;
                    var negative = converter.negate(item.polynomial());
                    proof = prove(negative, box, maximumDepth, retained + negative.terms().size() + 1L, work);
                }
                if (proof.isEmpty() || item.nonzero() && proof.get().claim() != BernsteinPositivity.Claim.STRICTLY_POSITIVE) {
                    return new Result(Status.INCONCLUSIVE, item.property(), List.of(), Optional.empty(), work.used());
                }
                work.cells(obligations.size() + 1L);
                retained += certificateCells(proof.orElseThrow(), work);
                work.cells(retained);
                obligations.add(new Obligation(item.property(), item.polynomial(), item.nonzero(), sign, proof));
            }
            return new Result(Status.CERTIFIED, "EXACT_REAL_CONSTRAINTS", obligations, Optional.empty(), work.used());
        } catch (RationalFormulaPolynomial.Unsupported unsupported) {
            return new Result(Status.UNSUPPORTED, unsupported.getMessage(), List.of(), Optional.empty(), work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), List.of(), Optional.empty(), work.used());
        }
    }

    /** Rebuilds obligations from the independent source and checks all submitted Bernstein witnesses. */
    public static Verification verify(ScientificFormula formula, List<BernsteinPositivity.Interval> box,
            Requirements requirements, Result result, IterationLimits limits) {
        Objects.requireNonNull(result);
        var work = new CertificateWork(limits, () -> false);
        try {
            if (result.status() != Status.CERTIFIED || result.counterexample().isPresent()) {
                return new Verification(false, "NO_COMPLETE_CERTIFICATE", work.used());
            }
            var converter = new RationalFormulaPolynomial(box.size(), work);
            var expected = requirements(formula, requirements, converter, box.size());
            if (expected.size() != result.obligations().size()) return new Verification(false, "OBLIGATION_COUNT", work.used());
            long retained = converter.retainedCells();
            for (var submitted : result.obligations()) {
                retained += submitted.certificate().map(certificate -> certificateCells(certificate, work)).orElse(0L);
                work.cells(retained);
            }
            for (int i = 0; i < expected.size(); i++) {
                var item = expected.get(i);
                var submitted = result.obligations().get(i);
                if (!item.property().equals(submitted.property()) || !item.polynomial().equals(submitted.polynomial())
                        || item.nonzero() != submitted.strict() || !item.nonzero() && submitted.sign() != 1
                        || submitted.certificate().isEmpty()) {
                    return new Verification(false, "OBLIGATION_MISMATCH", work.used());
                }
                var polynomial = submitted.sign() == 1 ? item.polynomial() : converter.negate(item.polynomial());
                var proof = submitted.certificate().orElseThrow();
                if (item.nonzero() && proof.claim() != BernsteinPositivity.Claim.STRICTLY_POSITIVE) {
                    return new Verification(false, "NONSTRICT_DENOMINATOR", work.used());
                }
                var checked = BernsteinPositivity.verify(new BernsteinPositivity.Request(polynomial, box), proof,
                        work.remainingLimits(retained), () -> false);
                work.chargeCompleted(checked.work());
                if (!checked.valid()) return new Verification(false, checked.reason(), work.used());
            }
            work.charge(0);
            return new Verification(true, "VERIFIED", work.used());
        } catch (RationalFormulaPolynomial.Unsupported | CertificateWork.Stop stop) {
            return new Verification(false, stop.getMessage(), work.used());
        }
    }

    private static List<Required> requirements(ScientificFormula formula, Requirements requirements,
            RationalFormulaPolynomial converter, int dimensions) {
        if (requirements.nondecreasingAxes().stream().anyMatch(axis -> axis >= dimensions)) {
            throw new IllegalArgumentException("monotonicity axis outside box");
        }
        var conversion = converter.convert(formula);
        var result = new ArrayList<Required>();
        for (int i = 0; i < conversion.nonzero().size(); i++) {
            result.add(new Required("denominator:" + i, conversion.nonzero().get(i), true));
        }
        var p = conversion.value().numerator();
        var q = conversion.value().denominator();
        if (requirements.nonnegative()) result.add(new Required("nonnegative", converter.multiply(p, q), false));
        for (int axis : requirements.nondecreasingAxes()) {
            var derivative = converter.add(converter.multiply(converter.derivative(p, axis), q),
                    converter.negate(converter.multiply(p, converter.derivative(q, axis))));
            result.add(new Required("nondecreasing:" + axis, derivative, false));
        }
        return result;
    }

    private static Optional<BernsteinPositivity.Certificate> prove(SparsePolynomial polynomial,
            List<BernsteinPositivity.Interval> box, int depth, long retained, CertificateWork work) {
        var request = new BernsteinPositivity.Request(polynomial, box);
        var result = BernsteinPositivity.prove(request, depth, work.remainingLimits(retained), () -> false);
        work.chargeCompleted(result.work());
        if (result.status() == BernsteinPositivity.Status.UNAVAILABLE) throw new CertificateWork.Stop(result.reason());
        if (result.certificate().isEmpty()) return Optional.empty();
        var certificate = result.certificate().orElseThrow();
        var checked = BernsteinPositivity.verify(request, certificate,
                work.remainingLimits(retained + certificateCells(certificate, work)), () -> false);
        work.chargeCompleted(checked.work());
        if (!checked.valid()) throw new CertificateWork.Stop("OUTPUT_" + checked.reason());
        return Optional.of(certificate);
    }

    private static long certificateCells(BernsteinPositivity.Certificate certificate, CertificateWork work) {
        long cells = 1L + certificate.source().polynomial().terms().size() + certificate.steps().size();
        work.cells(cells);
        for (var step : certificate.steps()) {
            work.charge(1);
            if (step instanceof BernsteinPositivity.Leaf leaf) cells += leaf.coefficients().size() + 2L * leaf.box().size();
            work.cells(cells);
        }
        return cells;
    }

    private static Optional<List<ExactRational>> counterexample(Required required,
            List<BernsteinPositivity.Interval> box, CertificateWork work) {
        int count = box.size() == 1 ? 3 : 9;
        for (int i = 0; i < count; i++) {
            var point = new ArrayList<ExactRational>();
            int digits = i;
            for (var interval : box) {
                int digit = digits % 3;
                digits /= 3;
                point.add(digit == 0 ? interval.lower() : digit == 2 ? interval.upper()
                        : work.div(work.add(interval.lower(), interval.upper()), ExactRational.integer(2)));
            }
            var value = ExactRational.ZERO;
            for (var term : required.polynomial().terms().entrySet()) {
                var evaluated = term.getValue();
                for (int n = 0; n < term.getKey().x(); n++) evaluated = work.mul(evaluated, point.getFirst());
                for (int n = 0; n < term.getKey().y(); n++) evaluated = work.mul(evaluated, point.get(1));
                value = work.add(value, evaluated);
            }
            if (required.nonzero() ? value.isZero() : value.signum() < 0) return Optional.of(List.copyOf(point));
        }
        return Optional.empty();
    }
}
