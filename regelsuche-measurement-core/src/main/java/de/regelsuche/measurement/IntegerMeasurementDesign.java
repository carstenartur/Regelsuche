package de.regelsuche.measurement;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

/** Exact probe selection for a finite catalogue of integer signatures with one class per row. */
public final class IntegerMeasurementDesign {
    private IntegerMeasurementDesign() {}

    /** Minimum Chebyshev distance, number of exactly coincident unordered pairs and first worst pair. */
    public record Score(long gap, long aliasedPairs, int first, int second) {}

    /** Probe indices in increasing order; candidates and work describe the complete search. */
    public record Plan(List<Integer> selected, Score score, long candidates, long work) {
        public Plan { selected = List.copyOf(selected); }

        /** A tie keeps the earlier plan, including when comparing different physical layouts. */
        public boolean improves(Plan incumbent) {
            return incumbent == null || better(score, selected.size(), incumbent.score(), incumbent.selected.size());
        }
    }

    private static boolean better(Score candidate, int size, Score incumbent, int incumbentSize) {
        if (candidate.gap() != incumbent.gap()) return candidate.gap() > incumbent.gap();
        if (candidate.aliasedPairs() != incumbent.aliasedPairs()) return candidate.aliasedPairs() < incumbent.aliasedPairs();
        return size < incumbentSize;
    }

    /** Score the specified readouts; integers are widened before subtraction. */
    public static Score score(int[][] rows, int[] selected) {
        int width = width(rows);
        var seen = new BitSet();
        for (int c : selected) {
            if (c < 0 || c >= width || seen.get(c)) throw new IllegalArgumentException("Invalid or duplicate column: " + c);
            seen.set(c);
        }
        return scoreColumns(rows, selected);
    }

    private static int width(int[][] rows) {
        if (rows.length < 2) throw new IllegalArgumentException("At least two states required");
        int width = rows[0].length;
        for (var row : rows) if (row.length != width) throw new IllegalArgumentException("Ragged measurement table");
        return width;
    }

    private static Score scoreColumns(int[][] rows, int[] selected) {
        long minimum = Long.MAX_VALUE, aliases = 0;
        int first = 0, second = 1;
        for (int i = 0; i < rows.length; i++) for (int j = i + 1; j < rows.length; j++) {
            long gap = 0;
            for (int column : selected)
                gap = Math.max(gap, Math.abs((long) rows[i][column] - rows[j][column]));
            if (gap == 0) aliases++;
            if (gap < minimum) {
                minimum = gap;
                first = i;
                second = j;
            }
        }
        return new Score(minimum, aliases, first, second);
    }

    /**
     * Maximize the minimum distance, minimize aliases, then minimize probe count. Remaining ties keep
     * the first subset in increasing binary-mask order (column zero is the low bit). Each examined
     * set costs one plus its cardinality per unordered pair. Work exhaustion throws before scoring
     * the next plan, so a partial search never returns an optimum.
     */
    public static Plan search(int[][] rows, int maxColumns, long remainingWork) {
        int width = width(rows);
        if (maxColumns < 0 || remainingWork < 0) throw new IllegalArgumentException("Invalid measurement search budget");
        long pairs = (long) rows.length * (rows.length - 1) / 2;
        int[] best = new int[0];
        Score bestScore = null;
        long candidates = 0, work = 0;
        var mask = new BitSet();
        do {
            int[] columns = mask.stream().toArray();
            long cost = 1L + columns.length;
            if (pairs > (remainingWork - work) / cost) throw new IllegalArgumentException("Measurement search work limit reached");
            work += pairs * cost;
            candidates++;
            var score = scoreColumns(rows, columns);
            if (bestScore == null || better(score, columns.length, bestScore, best.length)) {
                best = columns;
                bestScore = score;
            }
        } while (advance(mask, width, maxColumns));
        return new Plan(Arrays.stream(best).boxed().toList(), bestScore, candidates, work);
    }

    /** Carry the low bit, skipping all over-budget supersets in one step. */
    private static boolean advance(BitSet mask, int width, int maxColumns) {
        if (maxColumns == 0) return false;
        int carry = mask.cardinality() < maxColumns ? 0 : mask.nextSetBit(0);
        int next = mask.nextClearBit(carry);
        if (next >= width) return false;
        mask.clear(carry, next);
        mask.set(next);
        return true;
    }
}
