package de.regelsuche.math.algorithms.signals;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.positivity.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

/** Search-side arithmetic. The checker recomputes correlations and polynomial identities separately. */
final class SignalArithmetic {
    private SignalArithmetic() {}

    static boolean feasible(BinarySignalSearch.Request request, byte[] signs, CertificateWork work) {
        int sum = 0;
        int changes = 0;
        for (int i = 0; i < signs.length; i++) {
            work.charge(1);
            sum += signs[i];
            if (i > 0 && signs[i] != signs[i - 1]) changes++;
        }
        return (request.requiredSum().isEmpty() || request.requiredSum().getAsInt() == sum)
            && changes >= request.minimumSignChanges() && changes <= request.maximumSignChanges();
    }

    static boolean increment(byte[] signs, CertificateWork work) {
        for (int i = 0; i < signs.length; i++) {
            work.charge(1);
            if (signs[i] == -1) { signs[i] = 1; return true; }
            signs[i] = -1;
        }
        return false;
    }

    static List<BigInteger> correlations(byte[] signs, CertificateWork work) {
        var result = new ArrayList<BigInteger>(Math.max(0, signs.length - 1));
        for (int lag = 1; lag < signs.length; lag++) {
            long sum = 0;
            for (int i = 0; i < signs.length - lag; i++) {
                work.charge(1);
                sum += signs[i] * signs[i + lag];
            }
            result.add(work.check(BigInteger.valueOf(sum)));
        }
        return List.copyOf(result);
    }

    static BigInteger energy(List<BigInteger> correlations, CertificateWork work) {
        BigInteger result = BigInteger.ZERO;
        for (var correlation : correlations) {
            work.charge(2);
            result = work.check(result.add(work.check(correlation.multiply(correlation))));
        }
        return result;
    }

    static SparsePolynomial spectrum(int n, List<BigInteger> correlations, CertificateWork work) {
        var sum = new BigInteger[n];
        var previous = new BigInteger[n];
        var current = new BigInteger[n];
        work.charge(3L * n);
        Arrays.fill(sum, BigInteger.ZERO);
        Arrays.fill(previous, BigInteger.ZERO);
        Arrays.fill(current, BigInteger.ZERO);
        sum[0] = BigInteger.valueOf(n);
        previous[0] = BigInteger.ONE;
        if (n > 1) current[1] = BigInteger.ONE;
        for (int k = 1; k < n; k++) {
            var factor = work.check(correlations.get(k - 1).shiftLeft(1));
            for (int j = 0; j <= k; j++) {
                work.charge(2);
                sum[j] = work.check(sum[j].add(work.check(current[j].multiply(factor))));
            }
            if (k + 1 < n) {
                var next = new BigInteger[n];
                work.charge(n);
                for (int j = 0; j < n; j++) {
                    next[j] = work.check((j == 0 ? BigInteger.ZERO : current[j - 1].shiftLeft(1)).subtract(previous[j]));
                }
                previous = current;
                current = next;
            }
        }
        var terms = new TreeMap<SparsePolynomial.Exponent, ExactRational>();
        for (int i = 0; i < n; i++) {
            work.charge(1);
            if (sum[i].signum() != 0) terms.put(new SparsePolynomial.Exponent(i, 0), work.check(ExactRational.integer(sum[i])));
        }
        return new SparsePolynomial(List.of(n - 1), terms);
    }

    static long cells(BinarySignalSearch.Certificate certificate, CertificateWork work) {
        work.cells((long) certificate.patches().size() + certificate.sequence().size()
            + certificate.autocorrelations().size() + 3L * certificate.spectrum().terms().size());
        long result = 16L + certificate.sequence().size() + certificate.autocorrelations().size()
            + 3L * certificate.spectrum().terms().size();
        for (var patch : certificate.patches()) {
            work.charge(1);
            result += 12L + patch.coefficients().size() + 3L * patch.source().polynomial().terms().size();
        }
        work.cells(result);
        return result;
    }
}
