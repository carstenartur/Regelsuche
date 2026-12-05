package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sparse joint trace masses for each ordered pair of transmit words; scratch is private to one search. */
final class JointTraceTable {
    private record Row(int[] outcomes, long[] small, BigInteger[] wide) {}
    private final Row[][] rows;
    private final long[] smallMax;
    private final BigInteger[] wideMax;
    private final int[] touched;
    private final CertificateWork work;
    final BigInteger denominator;

    JointTraceTable(TraceTable a, TraceTable b, int size, CertificateWork work) {
        this.work = work;
        denominator = work.check(a.denominator().multiply(b.denominator()).multiply(BigInteger.valueOf(size)));
        work.cells(b.retainedCells() + 4L * (entries(a.rows()) + entries(b.rows())));
        var left = traceIds(a.rows());
        var right = traceIds(b.rows());
        long outputs = (long) left.size() * right.size();
        int n = a.rows().size();
        long retained = b.retainedCells() + 2L * outputs + (long) n*n + 4L * (left.size()+right.size());
        work.cells(retained);
        boolean narrow = denominator.bitLength() < Long.SIZE;
        touched = new int[(int) outputs];
        smallMax = narrow ? new long[(int) outputs] : null;
        wideMax = narrow ? null : new BigInteger[(int) outputs];
        rows = new Row[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
            long entries = (long) a.rows().get(i).size() * b.rows().get(j).size();
            retained += 2 * entries + 4;
            work.cells(retained);
            var row = new Row(new int[(int) entries], narrow ? new long[(int) entries] : null,
                narrow ? null : new BigInteger[(int) entries]);
            int k = 0;
            for (var x : a.rows().get(i).entrySet()) for (var y : b.rows().get(j).entrySet()) {
                row.outcomes[k] = left.get(x.getKey()) * right.size() + right.get(y.getKey());
                var mass = work.check(x.getValue().multiply(y.getValue()));
                if (narrow) row.small[k] = mass.longValueExact(); else row.wide[k] = mass;
                k++;
            }
            rows[i][j] = row;
        }
    }

    private static long entries(List<Map<String,BigInteger>> rows) {
        return rows.stream().mapToLong(Map::size).sum();
    }

    private static Map<String,Integer> traceIds(List<Map<String,BigInteger>> source) {
        var result = new HashMap<String,Integer>();
        for (var row : source) for (var key : row.keySet()) result.computeIfAbsent(key, unused -> result.size());
        return result;
    }

    BigInteger score(int[] a, int[] b) {
        int used = 0;
        for (int event = 0; event < a.length; event++) {
            var row = rows[a[event]][b[event]];
            work.charge(row.outcomes.length + 1L);
            used = smallMax == null ? mergeWide(row, used) : mergeSmall(row, used);
        }
        work.charge(used);
        if (smallMax != null) {
            long sum = 0;
            for (int i = 0; i < used; i++) { int k = touched[i]; sum += smallMax[k]; smallMax[k] = 0; }
            return BigInteger.valueOf(sum);
        }
        BigInteger sum = BigInteger.ZERO;
        for (int i = 0; i < used; i++) {
            int k = touched[i]; sum = work.check(sum.add(wideMax[k])); wideMax[k] = null;
        }
        return sum;
    }

    private int mergeSmall(Row row, int used) {
        for (int i = 0; i < row.outcomes.length; i++) {
            int k = row.outcomes[i];
            if (smallMax[k] == 0) touched[used++] = k;
            smallMax[k] = Math.max(smallMax[k], row.small[i]);
        }
        return used;
    }

    private int mergeWide(Row row, int used) {
        for (int i = 0; i < row.outcomes.length; i++) {
            int k = row.outcomes[i];
            if (wideMax[k] == null) { touched[used++] = k; wideMax[k] = row.wide[i]; }
            else wideMax[k] = wideMax[k].max(row.wide[i]);
        }
        return used;
    }
}
