package de.regelsuche.math.algorithms.deletion;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import java.util.List;

/** Both baseline distances on indices of a fixed equal-length source population. */
record CodebookDistances(int[][] hamming, int[][] insertionDeletion, long retainedCells) {
    static CodebookDistances build(List<String> words, CertificateWork work, long reserved) {
        int size = words.size();
        int length = words.getFirst().length();
        long retained = reserved + 2L * size * (size + 1L);
        work.cells(retained + 1L + length);
        work.charge(2L * size * size);
        int[][] hamming = new int[size][size];
        int[][] indel = new int[size][size];
        for (int high = 1; high < size; high++) {
            for (int low = 0; low < high; low++) {
                String left = words.get(low), right = words.get(high);
                work.charge(length);
                for (int i = 0; i < length; i++) {
                    if (left.charAt(i) != right.charAt(i)) hamming[low][high]++;
                }
                indel[low][high] = 2 * (length - commonSubsequenceLength(left, right, work));
            }
        }
        return new CodebookDistances(hamming, indel, retained);
    }

    private static int commonSubsequenceLength(String left, String right, CertificateWork work) {
        int[] row = new int[right.length() + 1];
        for (int i = 0; i < left.length(); i++) {
            work.charge(row.length);
            int diagonal = 0;
            for (int j = 1; j < row.length; j++) {
                int old = row[j];
                row[j] = left.charAt(i) == right.charAt(j - 1)
                    ? diagonal + 1 : Math.max(row[j], row[j - 1]);
                diagonal = old;
            }
        }
        return row[right.length()];
    }

    static int minimum(int[][] distances, int[] selected, CertificateWork work) {
        int minimum = Integer.MAX_VALUE;
        for (int high = 1; high < selected.length; high++) {
            work.charge(high);
            for (int low = 0; low < high; low++) {
                minimum = Math.min(minimum, distances[selected[low]][selected[high]]);
            }
        }
        return minimum;
    }
}
