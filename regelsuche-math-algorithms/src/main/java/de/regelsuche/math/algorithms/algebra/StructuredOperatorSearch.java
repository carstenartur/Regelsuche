package de.regelsuche.math.algorithms.algebra;

import static de.regelsuche.math.algorithms.algebra.OperatorResidualPlans.*;

import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.equivalence.Rational;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.ExactMatrixAlgebra;
import de.regelsuche.math.algorithms.linalg.ExactMatrixExpression;
import de.regelsuche.math.algorithms.linalg.SymbolicLinearSystem.PolynomialMatrix;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Discovers block and tensor-product predictors from the source and repairs every residual exactly. */
public final class StructuredOperatorSearch {
    private StructuredOperatorSearch() {}
    public enum Kind { ZERO, IDENTITY, DIAGONAL, TRIDIAGONAL, CONTIGUOUS_BLOCKS, INTERLEAVED_BLOCKS, KRONECKER }
    public record Proposal(Kind kind, int width) {
        public Proposal {
            Objects.requireNonNull(kind);
            if (width < 0 || (kind == Kind.CONTIGUOUS_BLOCKS || kind == Kind.INTERLEAVED_BLOCKS || kind == Kind.KRONECKER) && width < 1)
                throw new IllegalArgumentException("INVALID_STRUCTURE_WIDTH");
        }
    }
    public record Policy(List<Proposal> proposals, int maximumResidualRank) {
        public Policy { proposals = List.copyOf(proposals); if (maximumResidualRank < 0) throw new IllegalArgumentException("INVALID_RESIDUAL_RANK"); }
        /** A dimension-derived grammar, with no supplied factors, eigenbasis or example-specific answer. */
        public static Policy defaults(int dimension, int maximumResidualRank) {
            if (dimension < 1 || dimension > ExactMatrixAlgebra.MAX_DIMENSION) throw new IllegalArgumentException("INVALID_OPERATOR_DIMENSION");
            var proposals = new ArrayList<Proposal>();
            proposals.add(new Proposal(Kind.ZERO,0)); proposals.add(new Proposal(Kind.IDENTITY,0));
            proposals.add(new Proposal(Kind.DIAGONAL,0)); proposals.add(new Proposal(Kind.TRIDIAGONAL,0));
            for (int width = 2; width < dimension; width++) if (dimension % width == 0) {
                proposals.add(new Proposal(Kind.CONTIGUOUS_BLOCKS,width));
                proposals.add(new Proposal(Kind.INTERLEAVED_BLOCKS,width));
                proposals.add(new Proposal(Kind.KRONECKER,width));
            }
            return new Policy(proposals,maximumResidualRank);
        }
    }
    /** Empty cost means the proposal is inapplicable or its residual exceeds the declared rank bound. */
    public record Candidate(Proposal proposal, int residualRank, Optional<Cost> cost) {}
    public record Discovery(PreparedOperator operator, List<Candidate> candidates) {
        public Discovery { Objects.requireNonNull(operator); candidates = List.copyOf(candidates); }
    }

    public static Result<Discovery> discover(PolynomialMatrix source, Policy policy, int maximumCandidates,
            IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(policy);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        return OperatorChecks.run(limits,cancellation,checks -> {
            checks.input(source);
            checks.reserveCells(4L * policy.proposals().size());
            if (policy.proposals().size() > maximumCandidates) throw new OperatorChecks.Rejected(Status.STOPPED,"CANDIDATE_LIMIT");
            var direct = new Plan(source,new ExactMatrixExpression.Matrix("source",source),Optional.empty());
            var best = PreparedOperator.create(source,direct,OperatorResidualSearch.Predictor.DIRECT,0,null,checks);
            var candidates = new ArrayList<Candidate>();
            for (var proposal : policy.proposals()) {
                checks.work.charge(1);
                var predictor = predictor(source,proposal,checks);
                if (predictor == null) { candidates.add(new Candidate(proposal,-1,Optional.empty())); continue; }
                checks.reserve(source.rows(),source.columns());
                var expanded = checks.algebra.evaluate(predictor);
                var factors = OperatorResidualSearch.factorResidual(source,expanded,checks);
                int rank = factors.map(f -> f.lift().columns()).orElse(0);
                if (rank > policy.maximumResidualRank()) { candidates.add(new Candidate(proposal,rank,Optional.empty())); continue; }
                var prepared = PreparedOperator.create(source,new Plan(source,predictor,factors),
                    OperatorResidualSearch.Predictor.SUPPLIED,rank,best.directCost(),checks);
                candidates.add(new Candidate(proposal,rank,Optional.of(prepared.cost())));
                if (prepared.cost().total() < best.cost().total()) best = prepared;
            }
            return new Discovery(best,candidates);
        });
    }

    private static ExactMatrixExpression predictor(PolynomialMatrix source, Proposal proposal, OperatorChecks checks) {
        var old = switch (proposal.kind()) {
            case ZERO -> OperatorResidualSearch.Predictor.ZERO;
            case IDENTITY -> OperatorResidualSearch.Predictor.IDENTITY;
            case DIAGONAL -> OperatorResidualSearch.Predictor.DIAGONAL;
            case TRIDIAGONAL -> OperatorResidualSearch.Predictor.TRIDIAGONAL;
            default -> null;
        };
        if (old != null) {
            if (old == OperatorResidualSearch.Predictor.IDENTITY && source.rows() != source.columns()) return null;
            return OperatorResidualSearch.predictor(source,old,checks);
        }
        if (proposal.kind() == Kind.KRONECKER) return kronecker(source,proposal.width(),checks);
        int width = proposal.width();
        var matrix = checks.matrix(source.rows(),source.columns(),(i,j) -> {
            boolean sameBlock = proposal.kind() == Kind.CONTIGUOUS_BLOCKS ? i / width == j / width : i % width == j % width;
            return sameBlock ? source.get(i,j) : Polynomial.zero();
        });
        return new ExactMatrixExpression.Matrix(proposal.kind().name(),matrix);
    }

    private static ExactMatrixExpression kronecker(PolynomialMatrix source, int width, OperatorChecks checks) {
        int n = source.rows();
        if (n != source.columns() || width >= n || n % width != 0) return null;
        int pivotRow = -1; int pivotColumn = -1;
        for (int i = 0; i < n && pivotRow < 0; i++) for (int j = 0; j < n; j++) {
            checks.work.charge(1);
            if (!source.get(i,j).isZero()) { pivotRow=i; pivotColumn=j; break; }
        }
        if (pivotRow < 0) return null;
        int innerRow = pivotRow % width; int innerColumn = pivotColumn % width;
        int originRow = pivotRow - innerRow; int originColumn = pivotColumn - innerColumn;
        var pivot = OperatorResidualSearch.rational(source.get(pivotRow,pivotColumn),checks);
        var a = checks.matrix(n / width,n / width,(i,j) -> source.get(i * width + innerRow,j * width + innerColumn));
        var b = checks.matrix(width,width,(i,j) -> Polynomial.constant(Rational.fromExact(checks.work.div(
            OperatorResidualSearch.rational(source.get(originRow+i,originColumn+j),checks),pivot))));
        // (A tensor I)(I tensor B), compiled to two sparse stages. All source expansion and repair costs are paid.
        var left = checks.matrix(n,n,(i,j) -> i % width == j % width ? a.get(i / width,j / width) : Polynomial.zero());
        var right = checks.matrix(n,n,(i,j) -> i / width == j / width ? b.get(i % width,j % width) : Polynomial.zero());
        return new ExactMatrixExpression.Product(new ExactMatrixExpression.Matrix("A_tensor_I",left),new ExactMatrixExpression.Matrix("I_tensor_B",right));
    }
}
