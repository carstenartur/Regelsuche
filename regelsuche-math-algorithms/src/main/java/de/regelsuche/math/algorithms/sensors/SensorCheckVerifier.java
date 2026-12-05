package de.regelsuche.math.algorithms.sensors;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Certificate;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Problem;
import de.regelsuche.math.algorithms.sensors.SensorCheckDesign.Triangle;
import de.regelsuche.scalar.ExactRational;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Replays the full finite design histogram and the specific worst-assignment witness. */
public final class SensorCheckVerifier {
    private SensorCheckVerifier() {}
    public record Verification(boolean valid, String reason, long work) {}

    public static Verification verify(Problem problem, Certificate certificate, IterationLimits limits,
                                      BooleanSupplier cancellation) {
        return verify(problem, certificate, Long.MAX_VALUE, limits, cancellation);
    }

    /** Caps the number of admissible plans replayed in the optimality check. */
    public static Verification verify(Problem problem, Certificate certificate, long maximumCandidates,
                                      IterationLimits limits, BooleanSupplier cancellation) {
        Objects.requireNonNull(problem);
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            var valid = replay(problem, certificate, maximumCandidates, work);
            work.charge(0);
            return new Verification(valid, valid ? "VERIFIED_OPTIMUM" : "INVALID_CERTIFICATE", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(false, stop.getMessage(), work.used());
        }
    }
    private static boolean replay(Problem p, Certificate certificate, long maximumCandidates, CertificateWork work) {
        int states = SensorCheckDesign.stateCount(p, work);
        if (certificate == null || !p.equals(certificate.source()) || p.checkCount() > p.allowed().size()) return false;
        var plan = certificate.optimum();
        if (plan.checks().size() != p.checkCount() || plan.worstEdgeAssignment() < 0
                || plan.worstEdgeAssignment() >= states) return false;
        work.check(plan.soundness());
        long retained = 3L * states + SensorCheckDesign.sourceCells(p) + 4L * certificate.histogram().size();
        work.cells(retained);
        for (var key : certificate.histogram().keySet()) work.check(key);
        int chosen = selectedMask(p, plan.checks());
        int[] distances = distancesFromLabels(p, states, work);
        int witness = plan.worstEdgeAssignment();
        if (chosen < 0 || distances[witness] == 0) return false;
        int[] failures = failurePatterns(p, states, work);
        int detected = Integer.bitCount(chosen & failures[witness]);
        var attained = SensorCheckDesign.ratio(detected, p.edges().size(), p.checkCount(), distances[witness]);
        if (!attained.equals(plan.soundness())) return false;

        return verifyDesigns(p, certificate, maximumCandidates, distances, failures, chosen, retained, work);
    }

    private static boolean verifyDesigns(Problem p, Certificate certificate, long maximumCandidates,
            int[] distances, int[] failures, int chosen, long retained, CertificateWork work) {
        var attained = certificate.optimum().soundness();
        int[] positions = new int[p.checkCount()];
        Arrays.setAll(positions, i -> i);
        int[] uses = new int[p.vertices()];
        var histogram = new HashMap<ExactRational, Long>();
        boolean foundOptimum = false;
        do {
            work.charge(1L + uses.length + positions.length);
            int mask = allowedMask(p, positions, uses);
            if (mask < 0) continue;
            if (maximumCandidates == 0) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
            maximumCandidates--;
            var value = minimum(p, mask, distances, failures, work);
            if (value.compareTo(attained) > 0) return false;
            if (mask == chosen && value.equals(attained)) foundOptimum = true;
            work.cells(retained + 4L * (histogram.size() + 1));
            histogram.merge(value, 1L, Long::sum);
        } while (advance(positions, p.allowed().size()));
        return foundOptimum && histogram.equals(certificate.histogram());
    }

    private static int selectedMask(Problem p, List<Triangle> selected) {
        int mask = 0;
        for (var check : selected) {
            int index = p.allowed().indexOf(check);
            if (index < 0 || (mask & (1 << index)) != 0) return -1;
            mask |= 1 << index;
        }
        return mask;
    }
    private static int allowedMask(Problem p, int[] positions, int[] uses) {
        Arrays.fill(uses, 0);
        int mask = 0;
        for (int i : positions) {
            var t = p.allowed().get(i);
            if (++uses[t.a()] > p.incidenceCaps().get(t.a()) || ++uses[t.b()] > p.incidenceCaps().get(t.b())
                    || ++uses[t.c()] > p.incidenceCaps().get(t.c())) return -1;
            mask |= 1 << i;
        }
        return mask;
    }
    private static boolean advance(int[] positions, int size) {
        for (int i = positions.length - 1; i >= 0; i--) {
            if (positions[i] < size - positions.length + i) {
                positions[i]++;
                for (int j = i + 1; j < positions.length; j++) positions[j] = positions[j - 1] + 1;
                return true;
            }
        }
        return false;
    }
    private static ExactRational minimum(Problem p, int design, int[] distances, int[] failures,
                                         CertificateWork work) {
        work.charge(distances.length + (long) p.checkCount() + 1);
        // Among assignments with a fixed violation count the largest repair distance is worst.
        int[] farthest = new int[p.checkCount() + 1];
        for (int assignment = 0; assignment < distances.length; assignment++) {
            int count = Integer.bitCount(design & failures[assignment]);
            farthest[count] = Math.max(farthest[count], distances[assignment]);
        }
        int bestCount = 0;
        int bestDistance = 0;
        for (int count = 0; count < farthest.length; count++) {
            if (farthest[count] > 0 && (bestDistance == 0 || count * bestDistance < bestCount * farthest[count])) {
                bestDistance = farthest[count];
                bestCount = count;
            }
        }
        return SensorCheckDesign.ratio(bestCount, p.edges().size(), p.checkCount(), bestDistance);
    }

    /**
     * Pin one sensor label in each connected component. Every other vertex label is free.
     * The Hamming distance transform of their edge patterns gives exact repair distances.
     */
    private static int[] distancesFromLabels(Problem p, int states, CertificateWork work) {
        int[] roots = new int[p.vertices()];
        Arrays.setAll(roots, i -> i);
        for (var e : p.edges()) {
            work.charge(1L + 2L * p.edges().size());
            roots[root(roots, e.a())] = root(roots, e.b());
        }
        int bits = 0;
        int[] variables = new int[p.vertices()];
        for (int v = 0; v < roots.length; v++) {
            if (roots[v] != v) variables[v] = 1 << bits++;
        }
        int[] distance = new int[states];
        Arrays.fill(distance, p.edges().size() + 1);
        for (int labels = 0; labels < (1 << bits); labels++) {
            work.charge(p.edges().size() + 1L);
            int assignment = 0;
            for (int i = 0; i < p.edges().size(); i++) {
                var e = p.edges().get(i);
                if (((labels & variables[e.a()]) == 0) != ((labels & variables[e.b()]) == 0))
                    assignment |= 1 << i;
            }
            distance[assignment] = 0;
        }
        for (int edge = 0; edge < p.edges().size(); edge++) {
            work.charge(states);
            int step = 1 << edge;
            for (int i = 0; i < states; i++)
                distance[i] = Math.min(distance[i], 1 + distance[i ^ step]);
        }
        return distance;
    }
    private static int root(int[] parents, int vertex) {
        int v = vertex;
        while (v != parents[v]) v = parents[v];
        return v;
    }
    private static int[] failurePatterns(Problem p, int states, CertificateWork work) {
        int[] incidence = new int[p.edges().size()];
        for (int e = 0; e < incidence.length; e++) {
            work.charge(p.allowed().size());
            var edge = p.edges().get(e);
            for (int t = 0; t < p.allowed().size(); t++) {
                var triangle = p.allowed().get(t);
                if (contains(triangle, edge.a()) && contains(triangle, edge.b()))
                    incidence[e] |= 1 << t;
            }
        }
        work.charge(states);
        int[] failures = new int[states];
        for (int i = 1; i < states; i++)
            failures[i] = failures[i & (i - 1)] ^ incidence[Integer.numberOfTrailingZeros(i)];
        return failures;
    }
    private static boolean contains(Triangle triangle, int v) {
        return triangle.a() == v || triangle.b() == v || triangle.c() == v;
    }
}
