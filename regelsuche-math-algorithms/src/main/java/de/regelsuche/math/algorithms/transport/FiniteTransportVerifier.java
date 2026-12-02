package de.regelsuche.math.algorithms.transport;

import static de.regelsuche.math.algorithms.transport.FiniteTransport.Status.INVALID;
import static de.regelsuche.math.algorithms.transport.FiniteTransport.Status.UNAVAILABLE;
import static de.regelsuche.math.algorithms.transport.FiniteTransport.Status.VERIFIED;
import static de.regelsuche.scalar.ExactRational.ZERO;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Certificate;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Problem;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Status;
import de.regelsuche.math.algorithms.transport.FiniteTransport.Tuple;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Direct transport checks and finite map enumeration. Neither operation uses an LP. */
public final class FiniteTransportVerifier {
    private FiniteTransportVerifier() {}

    public record Verification(Status status, String reason, long work) {
        public boolean valid() { return status == VERIFIED; }
    }

    /**
     * When verified, minimumCost is the least cost over feasible maps from the first marginal's
     * positive-mass atoms, or empty if no such map exists. Only complete enumerations report results.
     */
    public record DeterministicComparison(Status status, String reason, long work, long assignmentsChecked,
                                          Optional<ExactRational> minimumCost) {
        public boolean valid() { return status == VERIFIED; }
    }

    public static Verification verify(Problem p, Certificate c, IterationLimits limits, BooleanSupplier cancellation) {
        var work = new CertificateWork(limits, cancellation);
        try {
            return check(p, c, work);
        } catch (CertificateWork.Stop stop) {
            return new Verification(UNAVAILABLE, stop.getMessage(), work.used());
        }
    }

    static Verification check(Problem p, Certificate c, CertificateWork work) {
        long sourceCells = p.sourceCells(work);
        if (c == null) return new Verification(INVALID, "MISSING_CERTIFICATE", work.used());
        if (p != c.source()) {
            work.cells(sourceCells + c.source().sourceCells(work));
            if (!sameSource(p, c.source(), work)) return new Verification(INVALID, "SOURCE_MISMATCH", work.used());
        }
        if (!p.hasProbabilityMarginals(work)) return new Verification(INVALID, "INVALID_PROBABILITY", work.used());
        int arity = p.marginals().size();
        int tuples = p.tuples().size();
        if (c.plan().size() != tuples || c.potentials().size() != arity) {
            return new Verification(INVALID, "WITNESS_DIMENSION", work.used());
        }
        long marginalCells = arity;
        for (int m = 0; m < arity; m++) {
            work.charge(1);
            int size = p.marginals().get(m).size();
            if (c.potentials().get(m).size() != size) return new Verification(INVALID, "WITNESS_DIMENSION", work.used());
            marginalCells += size;
        }
        work.cells((p == c.source() ? sourceCells : 2 * sourceCells) + tuples + 2 * marginalCells + 4);
        var mass = zeroMass(p, work);
        var primal = ZERO;
        for (int i = 0; i < tuples; i++) {
            var weight = work.check(c.plan().get(i));
            if (weight.signum() < 0) return new Verification(INVALID, "NEGATIVE_PLAN", work.used());
            var tuple = p.tuples().get(i);
            var cost = work.check(tuple.cost());
            var sum = ZERO;
            for (int m = 0; m < arity; m++) {
                int atom = tuple.atoms().get(m);
                mass[m][atom] = work.add(mass[m][atom], weight);
                sum = work.add(sum, c.potentials().get(m).get(atom));
            }
            if (work.sub(sum, cost).signum() > 0) return new Verification(INVALID, "DUAL_INEQUALITY", work.used());
            primal = work.add(primal, work.mul(cost, weight));
        }
        var dual = ZERO;
        for (int m = 0; m < arity; m++) {
            var marginal = p.marginals().get(m);
            for (int a = 0; a < marginal.size(); a++) {
                var wanted = marginal.get(a);
                if (!work.check(mass[m][a]).equals(wanted)) return new Verification(INVALID, "MARGINAL", work.used());
                dual = work.add(dual, work.mul(wanted, c.potentials().get(m).get(a)));
            }
        }
        if (!work.check(c.cost()).equals(primal) || !primal.equals(dual)) {
            return new Verification(INVALID, "OBJECTIVE", work.used());
        }
        work.charge(0);
        return new Verification(VERIFIED, "VERIFIED", work.used());
    }

    private static boolean sameSource(Problem p, Problem q, CertificateWork work) {
        if (p.marginals().size() != q.marginals().size() || p.tuples().size() != q.tuples().size()) return false;
        for (int m = 0; m < p.marginals().size(); m++) {
            var left = p.marginals().get(m);
            var right = q.marginals().get(m);
            if (left.size() != right.size()) return false;
            for (int a = 0; a < left.size(); a++) {
                if (!work.check(left.get(a)).equals(work.check(right.get(a)))) return false;
            }
        }
        for (int i = 0; i < p.tuples().size(); i++) {
            var left = p.tuples().get(i);
            var right = q.tuples().get(i);
            work.charge(left.atoms().size());
            if (!left.atoms().equals(right.atoms()) || !work.check(left.cost()).equals(work.check(right.cost()))) return false;
        }
        return true;
    }

    private static ExactRational[][] zeroMass(Problem p, CertificateWork work) {
        var mass = new ExactRational[p.marginals().size()][];
        for (int m = 0; m < mass.length; m++) {
            int size = p.marginals().get(m).size();
            work.charge(size + 1L);
            mass[m] = new ExactRational[size];
            Arrays.fill(mass[m], ZERO);
        }
        return mass;
    }

    /** Enumerates allowed tuple choices per positive source atom and checks their exact pushforwards. */
    public static DeterministicComparison compareDeterministic(Problem p, Certificate c,
            IterationLimits limits, BooleanSupplier cancellation) {
        return compareDeterministic(p, c, Long.MAX_VALUE, limits, cancellation);
    }

    /** Stops before enumerating if the number of tuple assignments exceeds maximumAssignments. */
    public static DeterministicComparison compareDeterministic(Problem p, Certificate c, long maximumAssignments,
            IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumAssignments < 1) throw new IllegalArgumentException("INVALID_ASSIGNMENT_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            var checked = check(p, c, work);
            if (!checked.valid()) return new DeterministicComparison(checked.status(), checked.reason(),
                work.used(), 0, Optional.empty());
            return enumerate(p, c, maximumAssignments, work);
        } catch (CertificateWork.Stop stop) {
            return new DeterministicComparison(UNAVAILABLE, stop.getMessage(), work.used(), 0, Optional.empty());
        }
    }

    private static DeterministicComparison enumerate(Problem p, Certificate c, long maximumAssignments, CertificateWork work) {
        var first = p.marginals().getFirst();
        long sourceCells = p.sourceCells(work);
        long marginalCells = p.marginals().size();
        for (var marginal : p.marginals()) marginalCells += marginal.size();
        // Source(s), plan, potentials, one marginal accumulator, tuple groups and choice counters.
        work.cells((p == c.source() ? sourceCells : 2 * sourceCells) + 2 * marginalCells
            + 3L * p.tuples().size() + 6L * first.size() + 8);
        var bySource = new ArrayList<List<Tuple>>(first.size());
        for (int a = 0; a < first.size(); a++) {
            work.charge(1);
            bySource.add(new ArrayList<>());
        }
        for (var tuple : p.tuples()) {
            work.charge(1);
            bySource.get(tuple.atoms().getFirst()).add(tuple);
        }
        var groups = new ArrayList<List<Tuple>>();
        long totalAssignments = 1;
        for (int a = 0; a < first.size(); a++) {
            if (work.check(first.get(a)).isZero()) continue;
            // A verified plan supplies at least one tuple at each positive source atom.
            var group = bySource.get(a);
            if (totalAssignments > maximumAssignments / group.size()) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            totalAssignments *= group.size();
            groups.add(group);
        }
        int[] choices = new int[groups.size()];
        long count = 0;
        ExactRational best = null;
        try {
            do {
                var cost = mapCost(p, groups, choices, work);
                count++;
                if (cost != null && (best == null || work.sub(cost, best).signum() < 0)) best = cost;
            } while (advance(groups, choices, work));
            work.charge(0);
            return new DeterministicComparison(VERIFIED, "VERIFIED", work.used(), count, Optional.ofNullable(best));
        } catch (CertificateWork.Stop stop) {
            return new DeterministicComparison(UNAVAILABLE, stop.getMessage(), work.used(), count, Optional.empty());
        }
    }

    private static boolean advance(List<List<Tuple>> groups, int[] choices, CertificateWork work) {
        for (int i = choices.length - 1; i >= 0; i--) {
            work.charge(1);
            if (++choices[i] < groups.get(i).size()) return true;
            choices[i] = 0;
        }
        return false;
    }

    /** Null denotes an assignment whose image masses differ from a requested marginal. */
    private static ExactRational mapCost(Problem p, List<List<Tuple>> groups, int[] choices, CertificateWork work) {
        var mass = zeroMass(p, work);
        var cost = ZERO;
        for (int i = 0; i < choices.length; i++) {
            var tuple = groups.get(i).get(choices[i]);
            var weight = p.marginals().getFirst().get(tuple.atoms().getFirst());
            cost = work.add(cost, work.mul(weight, tuple.cost()));
            for (int m = 1; m < mass.length; m++) {
                int atom = tuple.atoms().get(m);
                mass[m][atom] = work.add(mass[m][atom], weight);
            }
        }
        for (int m = 1; m < mass.length; m++) {
            for (int a = 0; a < mass[m].length; a++) {
                if (!work.check(mass[m][a]).equals(p.marginals().get(m).get(a))) return null;
            }
        }
        return cost;
    }
}
