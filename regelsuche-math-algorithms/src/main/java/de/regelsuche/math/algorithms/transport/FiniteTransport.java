package de.regelsuche.math.algorithms.transport;

import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.linalg.LinearProgramCertificates;
import de.regelsuche.math.algorithms.linalg.LinearProgramSearch;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Minimum cost coupling of finite rational probability marginals on an explicit support. */
public final class FiniteTransport {
    private FiniteTransport() {}

    public enum Status { VERIFIED, INVALID, UNAVAILABLE }

    /** Zero-based atom indices, one per marginal, in marginal order. */
    public record Tuple(List<Integer> atoms, ExactRational cost) {
        public Tuple {
            atoms = List.copyOf(atoms);
            Objects.requireNonNull(cost);
        }
    }

    /** Each tuple is allowed once. Every omitted tuple has mass zero. */
    public record Problem(List<List<ExactRational>> marginals, List<Tuple> tuples) {
        public Problem {
            marginals = copyRows(marginals);
            tuples = List.copyOf(tuples);
            if (marginals.isEmpty() || marginals.stream().anyMatch(List::isEmpty)) {
                throw new IllegalArgumentException("EMPTY_MARGINAL");
            }
            var seen = new HashSet<List<Integer>>();
            for (var tuple : tuples) {
                if (tuple.atoms().size() != marginals.size()) throw new IllegalArgumentException("TUPLE_DIMENSION");
                for (int i = 0; i < marginals.size(); i++) {
                    int atom = tuple.atoms().get(i);
                    if (atom < 0 || atom >= marginals.get(i).size()) throw new IllegalArgumentException("ATOM_INDEX");
                }
                if (!seen.add(tuple.atoms())) throw new IllegalArgumentException("DUPLICATE_TUPLE");
            }
        }

        long sourceCells(CertificateWork work) {
            long cells = marginals.size() + (long) tuples.size() * (marginals.size() + 3L);
            work.cells(cells);
            for (var mass : marginals) {
                work.charge(1);
                cells += mass.size();
                work.cells(cells);
            }
            return cells;
        }

        boolean hasProbabilityMarginals(CertificateWork work) {
            for (var mass : marginals) {
                ExactRational sum = ZERO;
                for (var value : mass) {
                    if (work.check(value).signum() < 0) return false;
                    sum = work.add(sum, value);
                }
                if (!sum.equals(ONE)) return false;
            }
            return true;
        }
    }

    /** Masses in tuple order and potentials in the original marginal/atom order. */
    public record Certificate(Problem source, List<ExactRational> plan, List<List<ExactRational>> potentials,
                              ExactRational cost) {
        public Certificate {
            Objects.requireNonNull(source);
            plan = List.copyOf(plan);
            potentials = copyRows(potentials);
            Objects.requireNonNull(cost);
        }
    }

    private static List<List<ExactRational>> copyRows(List<List<ExactRational>> rows) {
        return rows.stream().map(List::copyOf).toList();
    }

    /** Only VERIFIED carries an optimal plan. */
    public record Result(Status status, String reason, long work, Optional<Certificate> certificate) {}

    public static Result search(Problem problem, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            long sourceCells = problem.sourceCells(work);
            if (!problem.hasProbabilityMarginals(work)) {
                return new Result(Status.INVALID, "INVALID_PROBABILITY", work.used(), Optional.empty());
            }
            if (problem.tuples().isEmpty()) throw new CertificateWork.Stop("NO_OPTIMAL_PLAN");
            var candidate = findCandidate(problem, sourceCells, work, cancellation);
            var checked = FiniteTransportVerifier.check(problem, candidate, work);
            if (!checked.valid()) throw new CertificateWork.Stop("OUTPUT_" + checked.reason());
            work.charge(0);
            return new Result(Status.VERIFIED, "VERIFIED", work.used(), Optional.of(candidate));
        } catch (CertificateWork.Stop stop) {
            return new Result(Status.UNAVAILABLE, stop.getMessage(), work.used(), Optional.empty());
        }
    }

    /** Maximize the marginal-weighted potentials, with one sum-of-potentials inequality per allowed tuple. */
    private static Certificate findCandidate(Problem p, long sourceCells, CertificateWork work,
                                              BooleanSupplier cancellation) {
        var lp = dualProblem(p, sourceCells, work);
        var result = LinearProgramSearch.search(lp, work.remainingLimits(sourceCells), cancellation);
        work.chargeCompleted(result.work());
        work.charge(0);
        if (result.certificate().isEmpty()) throw new CertificateWork.Stop(result.reason());
        if (!(result.certificate().orElseThrow() instanceof LinearProgramCertificates.Optimal optimum)) {
            throw new CertificateWork.Stop("NO_OPTIMAL_PLAN");
        }
        // LP row multipliers are transport masses. Its unrestricted variables are the potentials.
        int atoms = lp.variables();
        int tuples = lp.constraints();
        work.cells(sourceCells + (long) tuples * (atoms + 2L) + 4L * atoms + 2L * tuples
            + 2L * p.marginals().size() + 4);
        work.charge(2L * atoms + tuples + 2L * p.marginals().size());
        var potentials = new ArrayList<List<ExactRational>>(p.marginals().size());
        int offset = 0;
        for (var marginal : p.marginals()) {
            potentials.add(optimum.x().subList(offset, offset + marginal.size()));
            offset += marginal.size();
        }
        var cost = ZERO;
        for (int i = 0; i < tuples; i++) cost = work.add(cost, work.mul(optimum.y().get(i), lp.b().get(i)));
        return new Certificate(p, optimum.y(), potentials, cost);
    }

    private static LinearProgramCertificates.Problem dualProblem(Problem p, long sourceCells, CertificateWork work) {
        int arity = p.marginals().size();
        int atoms = p.marginals().stream().mapToInt(List::size).sum(); // bounded by sourceCells
        int tuples = p.tuples().size();
        long lpCells = (long) tuples * (atoms + 2L) + atoms;
        work.cells(sourceCells + 2 * lpCells + arity + atoms);
        work.charge(2 * lpCells + arity);
        var offsets = new int[arity];
        var objective = new ArrayList<ExactRational>(atoms);
        for (int m = 0; m < arity; m++) {
            offsets[m] = objective.size();
            objective.addAll(p.marginals().get(m));
        }
        var rows = new ArrayList<List<ExactRational>>(tuples);
        var costs = new ArrayList<ExactRational>(tuples);
        for (var tuple : p.tuples()) {
            work.charge(arity + (long) atoms);
            var row = new ExactRational[atoms];
            Arrays.fill(row, ZERO);
            for (int m = 0; m < arity; m++) row[offsets[m] + tuple.atoms().get(m)] = ONE;
            rows.add(Arrays.asList(row));
            costs.add(work.check(tuple.cost()));
        }
        return new LinearProgramCertificates.Problem(rows, costs, objective);
    }
}
