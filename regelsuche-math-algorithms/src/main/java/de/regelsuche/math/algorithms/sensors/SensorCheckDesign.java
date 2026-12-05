package de.regelsuche.math.algorithms.sensors;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Designs uniformly sampled triangle parity checks for finite undirected binary sensor networks. */
public final class SensorCheckDesign {
    private SensorCheckDesign() {}

    /** Endpoints and triangle vertices are distinct, in increasing order. */
    public record Edge(int a, int b) {
        public Edge {
            if (a < 0 || a >= b) throw new IllegalArgumentException("INVALID_EDGE");
        }
    }
    public record Triangle(int a, int b, int c) {
        public Triangle {
            if (a < 0 || a >= b || b >= c) throw new IllegalArgumentException("INVALID_TRIANGLE");
        }
    }

    /**
     * Each edge carries one relative bit. A consistent assignment has b_ij = s_i XOR s_j.
     * Select exactly checkCount distinct allowed triangles. The cap at vertex i limits the
     * number of selected checks using i. A zero cap excludes that vertex from checking.
     */
    public record Problem(int vertices, List<Edge> edges, List<Triangle> allowed,
                          int checkCount, List<Integer> incidenceCaps) {
        public Problem {
            edges = List.copyOf(edges);
            allowed = List.copyOf(allowed);
            incidenceCaps = List.copyOf(incidenceCaps);
            if (vertices < 0 || checkCount < 0 || incidenceCaps.size() != vertices
                    || incidenceCaps.stream().anyMatch(cap -> cap < 0))
                throw new IllegalArgumentException("INVALID_CHECK_CONSTRAINTS");
            var present = new HashSet<>(edges);
            if (present.size() != edges.size() || edges.stream().anyMatch(edge -> edge.b() >= vertices))
                throw new IllegalArgumentException("INVALID_EDGE_LIST");
            if (new HashSet<>(allowed).size() != allowed.size()) throw new IllegalArgumentException("DUPLICATE_CHECK");
            for (var t : allowed) {
                if (!present.contains(new Edge(t.a(), t.b())) || !present.contains(new Edge(t.b(), t.c()))
                        || !present.contains(new Edge(t.a(), t.c()))) throw new IllegalArgumentException("MISSING_EDGE");
            }
        }
    }

    /**
     * Worst edge assignment uses bit i for edges().get(i). Soundness is the minimum over
     * inconsistent assignments of (fraction of checks violated)/(fraction of edges to repair).
     * With zero selected checks, the rejection probability is defined as zero.
     */
    public record Plan(List<Triangle> checks, ExactRational soundness, int worstEdgeAssignment) {
        public Plan {
            checks = List.copyOf(checks);
            Objects.requireNonNull(soundness);
        }
    }
    /** The histogram counts every feasible check set once, including sets with blind spots. */
    public record Certificate(Problem source, Plan optimum, Map<ExactRational, Long> histogram) {
        public Certificate {
            Objects.requireNonNull(source);
            Objects.requireNonNull(optimum);
            histogram = Map.copyOf(histogram);
        }
    }
    public record Result(Optional<Certificate> certificate, boolean complete, String reason, long work) {}

    public static Result search(Problem problem, IterationLimits limits, BooleanSupplier cancellation) {
        return search(problem, Long.MAX_VALUE, limits, cancellation);
    }

    /** maximumCandidates counts complete feasible designs, including zero-soundness designs. */
    public static Result search(Problem problem, long maximumCandidates, IterationLimits limits,
                                BooleanSupplier cancellation) {
        Objects.requireNonNull(problem);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            work.charge(0);
            if (problem.checkCount() > problem.allowed().size()) return empty("NO_FEASIBLE_DESIGN", work);
            int states = stateCount(problem, work);
            var distances = cutDistances(problem, states, work);
            if (Arrays.stream(distances).allMatch(distance -> distance == 0))
                return empty("NO_INCONSISTENT_ASSIGNMENT", work);
            int[] violations = allViolations(problem, states, work);
            var totals = new Search(problem, distances, violations, maximumCandidates, work);
            totals.visit(0, problem.checkCount(), 0);
            if (totals.best == null) return empty("NO_FEASIBLE_DESIGN", work);
            var evidence = new Certificate(problem, totals.best, totals.histogram);
            // The verifier enumerates designs independently and constructs cut distances from vertex labels.
            long retained = 2L * states + sourceCells(problem) + 4L * totals.histogram.size();
            var verification = SensorCheckVerifier.verify(problem, evidence, maximumCandidates,
                work.remainingLimits(retained), cancellation);
            work.chargeCompleted(verification.work());
            if (!verification.valid()) throw new CertificateWork.Stop(verification.reason());
            work.charge(0);
            return new Result(Optional.of(evidence), true, "VERIFIED_OPTIMUM", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Result(Optional.empty(), false, stop.getMessage(), work.used());
        }
    }
    private static Result empty(String reason, CertificateWork work) {
        work.charge(0);
        return new Result(Optional.empty(), true, reason, work.used());
    }

    static long sourceCells(Problem problem) {
        return 5L * problem.vertices() + 5L * problem.allowed().size() + 5L * problem.edges().size() + 32;
    }
    static int stateCount(Problem problem, CertificateWork work) {
        if (problem.edges().size() >= Integer.SIZE - 1 || problem.allowed().size() >= Integer.SIZE - 1)
            throw new CertificateWork.Stop("TERM_LIMIT");
        int states = 1 << problem.edges().size();
        work.cells(3L * states + sourceCells(problem));
        work.charge(states + sourceCells(problem));
        return states;
    }

    /** Generate the cut space by vertex flips, then run multi-source BFS for edge repair distance. */
    private static int[] cutDistances(Problem p, int states, CertificateWork work) {
        int[] stars = new int[p.vertices()];
        for (int i = 0; i < p.edges().size(); i++) {
            var edge = p.edges().get(i);
            stars[edge.a()] |= 1 << i;
            stars[edge.b()] |= 1 << i;
        }
        int[] queue = new int[states];
        int[] distance = new int[states];
        Arrays.fill(distance, -1);
        distance[0] = 0;
        int end = 1;
        for (int head = 0; head < end; head++) {
            work.charge(stars.length + 1L);
            for (int star : stars) {
                int next = queue[head] ^ star;
                if (distance[next] < 0) {
                    distance[next] = 0;
                    queue[end++] = next;
                }
            }
        }
        for (int head = 0; head < end; head++) {
            work.charge(p.edges().size() + 1L);
            for (int bit = 0; bit < p.edges().size(); bit++) {
                int next = queue[head] ^ (1 << bit);
                if (distance[next] < 0) {
                    distance[next] = distance[queue[head]] + 1;
                    queue[end++] = next;
                }
            }
        }
        return distance;
    }

    static int checkMask(Problem p, Triangle t) {
        return (1 << p.edges().indexOf(new Edge(t.a(), t.b())))
            | (1 << p.edges().indexOf(new Edge(t.a(), t.c())))
            | (1 << p.edges().indexOf(new Edge(t.b(), t.c())));
    }
    private static int[] allViolations(Problem p, int states, CertificateWork work) {
        int[] violations = new int[states];
        for (int i = 0; i < p.allowed().size(); i++) {
            work.charge(states + 3L * p.edges().size());
            int mask = checkMask(p, p.allowed().get(i));
            for (int assignment = 0; assignment < states; assignment++) {
                if ((Integer.bitCount(assignment & mask) & 1) != 0) violations[assignment] |= 1 << i;
            }
        }
        return violations;
    }
    static ExactRational ratio(int failed, int edges, int checks, int repairs) {
        if (failed == 0) return ExactRational.ZERO;
        return new ExactRational(BigInteger.valueOf((long) failed * edges),
            BigInteger.valueOf((long) checks * repairs));
    }

    private static final class Search {
        final Problem problem;
        final int[] distance;
        final int[] violations;
        final CertificateWork work;
        final int[] used;
        final Map<ExactRational, Long> histogram = new HashMap<>();
        long remainingCandidates;
        Plan best;

        Search(Problem problem, int[] distance, int[] violations, long maximumCandidates, CertificateWork work) {
            this.remainingCandidates = maximumCandidates;
            this.problem = problem;
            this.distance = distance;
            this.violations = violations;
            this.work = work;
            this.used = new int[problem.vertices()];
        }
        void visit(int start, int remaining, int chosen) {
            work.charge(1);
            if (remaining == 0) {
                score(chosen);
                return;
            }
            for (int i = start; i <= problem.allowed().size() - remaining; i++) {
                work.charge(1);
                var t = problem.allowed().get(i);
                if (full(t.a()) || full(t.b()) || full(t.c())) continue;
                used[t.a()]++; used[t.b()]++; used[t.c()]++;
                visit(i + 1, remaining - 1, chosen | (1 << i));
                used[t.a()]--; used[t.b()]--; used[t.c()]--;
            }
        }
        boolean full(int vertex) { return used[vertex] == problem.incidenceCaps().get(vertex); }

        void score(int chosen) {
            if (remainingCandidates == 0) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            remainingCandidates--;
            work.charge(distance.length + (long) problem.allowed().size());
            int worst = -1;
            int fewest = 0;
            for (int assignment = 0; assignment < distance.length; assignment++) {
                if (distance[assignment] == 0) continue;
                int failed = Integer.bitCount(violations[assignment] & chosen);
                if (worst < 0 || failed * distance[worst] < fewest * distance[assignment]) {
                    worst = assignment;
                    fewest = failed;
                    if (failed == 0) break;
                }
            }
            var value = ratio(fewest, problem.edges().size(), problem.checkCount(), distance[worst]);
            work.cells(2L * distance.length + sourceCells(problem) + 4L * (histogram.size() + 1));
            histogram.merge(value, 1L, Long::sum);
            if (best == null || value.compareTo(best.soundness()) > 0) {
                var checks = new ArrayList<Triangle>();
                for (int i = 0; i < problem.allowed().size(); i++) {
                    if ((chosen & (1 << i)) != 0) checks.add(problem.allowed().get(i));
                }
                best = new Plan(checks, value, worst);
            }
        }
    }
}
