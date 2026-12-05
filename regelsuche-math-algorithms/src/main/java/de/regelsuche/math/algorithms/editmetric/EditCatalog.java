package de.regelsuche.math.algorithms.editmetric;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/** The edit alphabet consists of Unicode code points. Insert, delete and substitute cost one. */
record EditCatalog(List<String> words, int cuts, int pairs) {
    static EditCatalog read(List<String> source, CertificateWork work) {
        int n = source.size();
        work.charge(1);
        if (n < 2) throw new IllegalArgumentException("AT_LEAST_TWO_WORDS");
        // Even the list of canonical cuts would exceed the global cell budget at 21 vertices.
        if (n > 20) throw new CertificateWork.Stop("TERM_LIMIT");
        int cuts = (1 << (n - 1)) - 1;
        int pairs = n * (n - 1) / 2;
        work.cells(4L * n + cuts + 2L * pairs);
        var words = List.copyOf(source);
        var distinct = new HashSet<String>();
        for (String word : words) {
            work.charge(word.length() + 1L);
            if (!distinct.add(word)) throw new IllegalArgumentException("DUPLICATE_WORD");
        }
        return new EditCatalog(words, cuts, pairs);
    }

    static boolean separates(int mask, int left, int right) {
        return ((mask >> left ^ mask >> right) & 1) != 0;
    }

    static int distance(String left, String right, long retained, CertificateWork work) {
        Objects.requireNonNull(left);
        Objects.requireNonNull(right);
        long units = (long) left.length() + right.length();
        work.cells(retained + 2 * units + Math.min(left.length(), right.length()) + 4);
        work.charge(units + 1);
        int[] a = left.codePoints().toArray();
        int[] b = right.codePoints().toArray();
        return a.length >= b.length ? distance(a, b, work) : distance(b, a, work);
    }

    private static int distance(int[] rows, int[] columns, CertificateWork work) {
        int[] costs = new int[columns.length + 1];
        work.charge(costs.length);
        for (int j = 1; j < costs.length; j++) costs[j] = j;
        for (int i = 0; i < rows.length; i++) {
            work.charge(costs.length);
            int diagonal = costs[0];
            costs[0] = i + 1;
            for (int j = 1; j < costs.length; j++) {
                int previous = costs[j];
                int substitution = diagonal + (rows[i] == columns[j - 1] ? 0 : 1);
                costs[j] = Math.min(substitution, 1 + Math.min(previous, costs[j - 1]));
                diagonal = previous;
            }
        }
        return costs[columns.length];
    }
}
