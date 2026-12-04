package de.regelsuche.math.algorithms.approximation;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.positivity.BernsteinPositivity;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Searches rational polynomials whose matrix action has an independently certified operator error. */
public final class PolynomialApproximationSearch {
    private PolynomialApproximationSearch() {}

    /** Ascending coefficients; trailing zeroes are removed, with zero represented by a single zero. */
    public record Polynomial(List<ExactRational> coefficients) {
        public Polynomial {
            coefficients = List.copyOf(coefficients);
            if (coefficients.isEmpty()) throw new IllegalArgumentException("EMPTY_POLYNOMIAL");
            int end = coefficients.size();
            while (end > 1 && coefficients.get(end - 1).isZero()) end--;
            coefficients = List.copyOf(coefficients.subList(0, end));
        }
        public int degree() { return coefficients.size() - 1; }
    }

    /** A closed interval, including singletons. */
    public record Interval(ExactRational lower, ExactRational upper) {
        public Interval {
            Objects.requireNonNull(lower);
            Objects.requireNonNull(upper);
            if (lower.compareTo(upper) > 0) throw new IllegalArgumentException("REVERSED_INTERVAL");
        }
        public boolean singleton() { return lower.equals(upper); }
    }

    /** All real matrices with each entry in its stated interval, independently. */
    public record MatrixBox(List<List<Interval>> entries) {
        public MatrixBox {
            entries = entries.stream().map(List::copyOf).toList();
            if (entries.isEmpty()) throw new IllegalArgumentException("EMPTY_MATRIX_BOX");
            for (var row : entries) if (row.size() != entries.size()) throw new IllegalArgumentException("MATRIX_SHAPE");
        }
        public int dimension() { return entries.size(); }
        public static MatrixBox fixed(List<List<ExactRational>> matrix) {
            return new MatrixBox(matrix.stream().map(row -> row.stream().map(value -> new Interval(value, value)).toList()).toList());
        }
    }

    /** The error is in the Euclidean operator norm, uniformly over the entire entry box. */
    public record Problem(MatrixBox domain, Polynomial reference, ExactRational maximumError) {
        public Problem {
            Objects.requireNonNull(domain);
            Objects.requireNonNull(reference);
            Objects.requireNonNull(maximumError);
            if (maximumError.signum() < 0) throw new IllegalArgumentException("NEGATIVE_ERROR_BUDGET");
        }
    }

    /**
     * Proposals are truncations, exact real-line interpolation, then all coefficient words over
     * the finite alphabet, at degrees zero through maximumDegree. Duplicate proposals are counted.
     */
    public record SearchSpace(int maximumDegree, List<ExactRational> coefficientAlphabet,
                              boolean truncations, boolean interpolation, int maximumSubdivisionDepth) {
        public SearchSpace {
            coefficientAlphabet = List.copyOf(coefficientAlphabet);
            if (maximumDegree < 0 || maximumSubdivisionDepth < 0)
                throw new IllegalArgumentException("INVALID_APPROXIMATION_SEARCH_SPACE");
        }
    }

    public record Rectangle(Interval real, Interval imaginary) {
        public Rectangle { Objects.requireNonNull(real); Objects.requireNonNull(imaginary); }
    }

    public sealed interface Evidence permits EqualPolynomial, FixedMatrix, NumericalRange {}
    public record EqualPolynomial() implements Evidence {}
    /** Exact residual and LDL^T evidence for epsilon^2 I - residual^T residual >= 0. */
    public record FixedMatrix(List<List<ExactRational>> residual, List<List<ExactRational>> lower,
                              List<ExactRational> diagonal) implements Evidence {
        public FixedMatrix {
            residual = residual.stream().map(List::copyOf).toList();
            lower = lower.stream().map(List::copyOf).toList();
            diagonal = List.copyOf(diagonal);
        }
    }
    /** The Bernstein polynomial proves 4 epsilon^2/25 - |reference-candidate|^2 >= 0 on the rectangle. */
    public record NumericalRange(Rectangle rectangle, BernsteinPositivity.Certificate margin) implements Evidence {
        public NumericalRange { Objects.requireNonNull(rectangle); Objects.requireNonNull(margin); }
    }

    /** Costs of the stated dense rational Horner program; no sparsity or rounding assumptions. */
    public record Cost(int matrixVectorProducts, long scalarMultiplications, long scalarAdditions) {}

    public record Certificate(Problem source, Polynomial candidate, Evidence evidence, Cost cost) {
        public Certificate {
            Objects.requireNonNull(source);
            Objects.requireNonNull(candidate);
            Objects.requireNonNull(evidence);
            Objects.requireNonNull(cost);
        }
    }

    public enum Status { SEARCH_COMPLETE, BEST_SO_FAR, UNAVAILABLE }
    public record Result(Status status, String reason, long work, long candidatesChecked, long verifiedCandidates,
                         Optional<Certificate> certificate, Cost directCost) {
        public boolean improved() {
            return certificate.isPresent() && certificate.get().cost().matrixVectorProducts() < directCost.matrixVectorProducts();
        }
    }

    public static Result search(Problem source, SearchSpace space, long maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var state = new Search(source, space, maximumCandidates, limits, cancellation);
        try {
            ApproximationArithmetic.validate(source, state.work);
            state.work.cells(ApproximationArithmetic.sourceCells(source) + 6L * (space.maximumDegree() + 1L)
                + space.coefficientAlphabet().size());
            for (var coefficient : space.coefficientAlphabet()) state.work.check(coefficient);
            state.consider(source.reference());
            var rectangle = ApproximationArithmetic.rectangle(source.domain(), state.work);
            state.generateSourceProposals(rectangle);
            state.generateAlphabetProposals();
            state.work.charge(0);
            return state.result(Status.SEARCH_COMPLETE, "FINITE_PROPOSAL_INVENTORY_EXHAUSTED");
        } catch (CertificateWork.Stop stop) {
            return state.result(state.best == null ? Status.UNAVAILABLE : Status.BEST_SO_FAR, stop.getMessage());
        }
    }

    private static final class Search {
        private final Problem source;
        private final SearchSpace space;
        private final long maximumCandidates;
        private final BooleanSupplier cancellation;
        private final CertificateWork work;
        private final Cost directCost;
        private long checked;
        private long verified;
        private Certificate best;

        private Search(Problem source, SearchSpace space, long maximumCandidates,
                IterationLimits limits, BooleanSupplier cancellation) {
            this.source = Objects.requireNonNull(source);
            this.space = Objects.requireNonNull(space);
            this.maximumCandidates = maximumCandidates;
            this.cancellation = cancellation;
            work = new CertificateWork(limits, cancellation);
            directCost = ApproximationArithmetic.cost(source.domain().dimension(), source.reference().degree());
        }

        private void generateSourceProposals(Rectangle rectangle) {
            for (int degree = 0; degree <= space.maximumDegree(); degree++) {
                work.charge(1);
                if (space.truncations()) consider(ApproximationArithmetic.truncate(source.reference(), degree, work));
                if (space.interpolation()) {
                    beforeCandidate();
                    consider(ApproximationArithmetic.interpolate(source.reference(), rectangle.real(), degree, retained(), work));
                }
            }
        }

        private void generateAlphabetProposals() {
            if (space.coefficientAlphabet().isEmpty()) return;
            for (int degree = 0; degree <= space.maximumDegree(); degree++) {
                work.cells(retained() + 4L * (degree + 1L));
                var digits = new int[degree + 1];
                boolean more = true;
                while (more) {
                    beforeCandidate();
                    var coefficients = new ArrayList<ExactRational>(digits.length);
                    for (int digit : digits) { work.charge(1); coefficients.add(space.coefficientAlphabet().get(digit)); }
                    consider(new Polynomial(coefficients));
                    more = advance(digits);
                }
            }
        }

        private boolean advance(int[] digits) {
            for (int i = 0; i < digits.length; i++) {
                work.charge(1);
                if (++digits[i] < space.coefficientAlphabet().size()) return true;
                digits[i] = 0;
            }
            return false;
        }

        private long retained() {
            return ApproximationArithmetic.sourceCells(source) + space.coefficientAlphabet().size()
                + (best == null ? 0 : ApproximationArithmetic.certificateCells(best, work));
        }

        private void beforeCandidate() {
            work.charge(0);
            if (checked == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
        }

        private void consider(Polynomial candidate) {
            beforeCandidate();
            checked++;
            for (var coefficient : candidate.coefficients()) work.check(coefficient);
            var cost = ApproximationArithmetic.cost(source.domain().dimension(), candidate.degree());
            // A same-or-higher degree cannot improve this explicit dense Horner operation model.
            if (best != null && cost.matrixVectorProducts() >= best.cost().matrixVectorProducts()) return;
            long retained = retained() + 4L * (space.maximumDegree() + 1L) + candidate.coefficients().size();
            var residual = ApproximationArithmetic.subtract(source.reference(), candidate, retained, work);
            retained += residual.coefficients().size();
            Evidence evidence;
            if (residual.degree() == 0 && residual.coefficients().getFirst().isZero()) {
                evidence = new EqualPolynomial();
            } else if (ApproximationArithmetic.fixed(source.domain(), work)) {
                var fixed = ApproximationArithmetic.fixedEvidence(source, residual, retained, work);
                if (fixed.isEmpty()) return;
                evidence = fixed.get();
            } else {
                var rectangle = ApproximationArithmetic.rectangle(source.domain(), work);
                var margin = ApproximationArithmetic.margin(source.maximumError(), residual, rectangle, retained, work);
                var proof = BernsteinPositivity.prove(margin, space.maximumSubdivisionDepth(),
                    work.remainingLimits(retained + 6L * margin.polynomial().terms().size() + 4L * residual.coefficients().size() + 64),
                    cancellation);
                work.chargeCompleted(proof.work());
                work.charge(0);
                if (proof.status() == BernsteinPositivity.Status.UNAVAILABLE) throw new CertificateWork.Stop(proof.reason());
                if (proof.certificate().isEmpty()) return;
                evidence = new NumericalRange(rectangle, proof.certificate().get());
            }
            var certificate = new Certificate(source, candidate, evidence, cost);
            var result = PolynomialApproximationVerifier.verify(source, certificate,
                work.remainingLimits(retained + ApproximationArithmetic.certificateCells(certificate, work)
                    + 4L * residual.coefficients().size() + 64), cancellation);
            work.chargeCompleted(result.work());
            if (!result.valid()) throw new CertificateWork.Stop("OUTPUT_" + result.reason());
            work.charge(0);
            verified++;
            best = certificate;
        }

        private Result result(Status status, String reason) {
            return new Result(status, reason, work.used(), checked, verified, Optional.ofNullable(best), directCost);
        }
    }
}
