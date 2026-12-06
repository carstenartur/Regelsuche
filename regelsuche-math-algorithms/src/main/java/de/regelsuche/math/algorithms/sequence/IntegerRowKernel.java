package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.Arrays;

/** Streaming, fraction-free row elimination retaining at most one primitive row per pivot column. */
final class IntegerRowKernel {
    private final BigInteger[][] pivots;
    private final RecurrenceWork work;
    private int rank;

    IntegerRowKernel(int width, RecurrenceWork work) {
        work.charge(width);
        this.pivots = new BigInteger[width][];
        this.work = work;
    }

    boolean fullRank() { return rank == pivots.length; }

    void append(BigInteger[] row) {
        for (int i = 0; i < pivots.length; i++) {
            work.charge(1);
            if (row[i].signum() == 0) continue;
            if (pivots[i] == null) {
                primitive(row, i);
                pivots[i] = row;
                rank++;
                return;
            }
            eliminate(row, i);
        }
    }

    private void eliminate(BigInteger[] row, int i) {
        BigInteger[] pivot = pivots[i];
        BigInteger common = work.gcd(pivot[i], row[i]);
        BigInteger left = work.divide(pivot[i], common);
        BigInteger right = work.divide(row[i], common);
        row[i] = BigInteger.ZERO;
        for (int j = i + 1; j < row.length; j++) {
            row[j] = work.add(work.multiply(left, row[j]), work.multiply(right, pivot[j]).negate());
        }
        primitive(row, i + 1);
    }

    private void primitive(BigInteger[] row, int from) {
        BigInteger divisor = BigInteger.ZERO;
        int sign = 0;
        for (int i = from; i < row.length; i++) {
            work.charge(1);
            if (sign == 0) sign = row[i].signum();
            divisor = work.gcd(divisor, row[i]);
            if (divisor.equals(BigInteger.ONE)) break;
        }
        if (sign == 0) return;
        if (sign < 0) divisor = divisor.negate();
        if (!divisor.equals(BigInteger.ONE)) {
            for (int i = from; i < row.length; i++) row[i] = work.divide(row[i], divisor);
        }
    }

    BigInteger[] uniqueDirection() {
        int width = pivots.length;
        if (rank != width - 1) return null;
        work.charge(width);
        BigInteger[] answer = new BigInteger[width];
        Arrays.fill(answer, BigInteger.ZERO);
        for (int j = 0; j < width; j++) if (pivots[j] == null) answer[j] = BigInteger.ONE;
        for (int i = width - 1; i >= 0; i--) {
            if (pivots[i] == null) continue;
            BigInteger sum = BigInteger.ZERO;
            for (int j = i + 1; j < width; j++) sum = work.add(sum, work.multiply(pivots[i][j], answer[j]));
            if (sum.signum() == 0) continue;
            BigInteger gcd = work.gcd(pivots[i][i], sum);
            BigInteger scale = work.divide(pivots[i][i], gcd);
            if (!scale.equals(BigInteger.ONE)) {
                for (int j = 0; j < width; j++) answer[j] = work.multiply(answer[j], scale);
            }
            answer[i] = work.divide(sum, gcd).negate();
        }
        primitive(answer, 0);
        return answer;
    }
}
