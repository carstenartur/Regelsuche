package de.regelsuche.math.algorithms.design;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.iteration.IterationLimits;
import de.regelsuche.scalar.ExactRational;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/** Rebuilds the source, computes distances from raw rows, and replays alternatives in cardinality order. */
public final class MeasurementDesignVerifier {
    private MeasurementDesignVerifier() {}
    public record Verification(boolean valid, String reason, long work) {}
    private record Rows(MeasurementDesign.State a, MeasurementDesign.State b) {}

    public static Verification verify(MeasurementDesign.Source source, MeasurementDesign.Request request,
            MeasurementDesign.Report report, IterationLimits limits, BooleanSupplier cancellation) {
        return verify(source, request, report, Long.MAX_VALUE, limits, cancellation);
    }

    public static Verification verify(MeasurementDesign.Source source, MeasurementDesign.Request request,
            MeasurementDesign.Report report, long maximumCandidates, IterationLimits limits, BooleanSupplier cancellation) {
        if (maximumCandidates < 1) throw new IllegalArgumentException("INVALID_CANDIDATE_LIMIT");
        var work = new CertificateWork(limits, cancellation);
        try {
            if (report.status() == null || report.status() == MeasurementDesign.Status.UNAVAILABLE
                    || report.candidates() < 1 || report.plan().isEmpty())
                return new Verification(false, "MISSING_COMPLETE_PLAN", work.used());
            var table = source.prepare(work);
            var rows = collisions(table, work);
            var plan = report.plan().orElseThrow();
            var indices = plan.probes();
            long cost = 0;
            for (int i = 0; i < indices.size(); i++) {
                work.charge(1);
                int p = indices.get(i);
                if (p < 0 || p >= table.probes().size() || (i > 0 && indices.get(i - 1) >= p))
                    return new Verification(false, "INVALID_INDICES", work.used());
                cost += table.probes().get(p).cost();
            }
            if (cost != plan.cost() || cost > request.maximumCost())
                return new Verification(false, "WRONG_COST", work.used());
            var replay = evaluate(indices, (int) cost, rows, work);
            if (!replay.gap().equals(plan.gap()) || !replay.worstPair().equals(plan.worstPair()))
                return new Verification(false, "WRONG_MARGIN_OR_WITNESS", work.used());
            var threshold = work.add(request.error(), request.error());
            var all = java.util.stream.IntStream.range(0, table.probes().size()).boxed().toList();
            if (!firstAlias(all, rows, threshold, work).equals(report.fullCatalogueAlias()))
                return new Verification(false, "WRONG_FULL_CATALOGUE_ALIAS", work.used());
            boolean impossible = request.goal() == MeasurementDesign.Goal.CHEAPEST_ROBUST && !replay.robust(request.error());
            if (impossible != (report.status() == MeasurementDesign.Status.NO_ROBUST_PLAN))
                return new Verification(false, "WRONG_STATUS", work.used());
            long count = replayAlternatives(table, rows, request, plan, maximumCandidates, work);
            work.charge(0);
            return new Verification(count == report.candidates(), count == report.candidates()
                ? "VERIFIED_EXHAUSTIVE_OPTIMUM" : "BETTER_PLAN_OR_INCORRECT_COUNT", work.used());
        } catch (CertificateWork.Stop stop) {
            return new Verification(false, stop.getMessage(), work.used());
        }
    }

    private static Optional<MeasurementDesign.Pair> firstAlias(List<Integer> all, List<Rows> pairs,
            ExactRational threshold, CertificateWork work) {
        for (var row : pairs) {
            work.charge(1);
            boolean overlaps = true;
            for (int column : all) {
                var delta = work.sub(row.a().readings().get(column), row.b().readings().get(column)).abs();
                if (delta.compareTo(threshold) > 0) { overlaps = false; break; }
            }
            if (overlaps) return Optional.of(new MeasurementDesign.Pair(row.a().id(), row.b().id()));
        }
        return Optional.empty();
    }

    private static List<Rows> collisions(MeasurementDesign.Table table, CertificateWork work) {
        var groups = new HashMap<String, List<MeasurementDesign.State>>();
        var pairs = new ArrayList<Rows>();
        long base = table.cells() + 3L * table.states().size() + 4L * table.probes().size() + 8;
        work.cells(base);
        for (var row : table.states()) {
            var previous = groups.computeIfAbsent(row.baseline(), ignored -> new ArrayList<>());
            work.charge(1);
            for (var other : previous) {
                work.charge(1);
                if (!other.target().equals(row.target())) {
                    work.cells(base + 3L * (pairs.size() + 1));
                    pairs.add(new Rows(other, row));
                }
            }
            previous.add(row);
        }
        return pairs;
    }

    private static MeasurementDesign.Plan evaluate(List<Integer> columns, int cost, List<Rows> rows,
            CertificateWork work) {
        ExactRational worst = null;
        MeasurementDesign.Pair witness = null;
        for (var row : rows) {
            work.charge(1);
            var distance = ExactRational.ZERO;
            for (int column : columns) {
                var delta = work.sub(row.a().readings().get(column), row.b().readings().get(column)).abs();
                if (delta.compareTo(distance) > 0) distance = delta;
            }
            if (worst == null || worst.compareTo(distance) > 0) {
                worst = distance;
                witness = new MeasurementDesign.Pair(row.a().id(), row.b().id());
            }
        }
        return new MeasurementDesign.Plan(columns, cost, Optional.ofNullable(worst), Optional.ofNullable(witness));
    }

    private static long replayAlternatives(MeasurementDesign.Table table, List<Rows> rows,
            MeasurementDesign.Request request, MeasurementDesign.Plan optimum, long maximumCandidates, CertificateWork work) {
        long count = 0;
        int n = table.probes().size();
        int cheapest = table.probes().stream().mapToInt(MeasurementDesign.Probe::cost).min().orElse(1);
        int maxSize = Math.min(n, request.maximumCost() / cheapest);
        for (int size = 0; size <= maxSize; size++) {
            int[] indices = new int[size];
            for (int i = 0; i < size; i++) indices[i] = i;
            do {
                work.charge(1L + size);
                long cost = 0;
                var columns = new ArrayList<Integer>(size);
                for (int column : indices) {
                    cost += table.probes().get(column).cost();
                    columns.add(column);
                }
                if (cost <= request.maximumCost()) {
                    if (count == maximumCandidates) throw new CertificateWork.Stop("CANDIDATE_LIMIT");
                    count++;
                    var alternative = evaluate(columns, (int) cost, rows, work);
                    if (strictlyImproves(alternative, optimum, request)) return -1;
                }
            } while (increment(indices, n));
        }
        return count;
    }

    private static boolean strictlyImproves(MeasurementDesign.Plan challenger, MeasurementDesign.Plan claimed,
            MeasurementDesign.Request request) {
        if (claimed.gap().isEmpty()) return challenger.cost() < claimed.cost();
        var d = challenger.gap().orElseThrow();
        var best = claimed.gap().orElseThrow();
        if (request.goal() == MeasurementDesign.Goal.CHEAPEST_ROBUST) {
            var threshold = request.error().add(request.error());
            if (best.compareTo(threshold) > 0) {
                return d.compareTo(threshold) > 0 && (challenger.cost() < claimed.cost()
                    || (challenger.cost() == claimed.cost() && d.compareTo(best) > 0));
            }
        }
        int order = d.compareTo(best);
        return order > 0 || (order == 0 && challenger.cost() < claimed.cost());
    }

    private static boolean increment(int[] indices, int n) {
        int i = indices.length - 1;
        while (i >= 0 && indices[i] == n - indices.length + i) i--;
        if (i < 0) return false;
        indices[i]++;
        for (int j = i + 1; j < indices.length; j++) indices[j] = indices[j - 1] + 1;
        return true;
    }
}
