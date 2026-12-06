package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Factors;
import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.PiLinear;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

/** Exact integration of (z-1)^p(2-z)^q z^(-r) with z = 1 + u² on the unit interval. */
final class RationalMoments {
    private static final PiLinear ZERO = new PiLinear(ExactRational.ZERO, ExactRational.ZERO);
    private final Map<Powers, PiLinear> moments = new HashMap<>();
    private final Map<Integer, PiLinear> powers = new HashMap<>();
    private record Powers(int p, int q, int r) {}

    PiLinear moment(Factors w, Factors h, int m) {
        var exponents = new Powers(w.p() + h.p() * m, w.q() + h.q() * m, w.r() + h.r() * m);
        return moments.computeIfAbsent(exponents, this::integrate);
    }

    private PiLinear integrate(Powers x) {
        var shifted = coefficients(x.p, -1, 1, x.q, 2, -1);
        var result = ZERO;
        for (int j = 0; j < shifted.length; j++) {
            result = result.plus(powers.computeIfAbsent(j - x.r, RationalMoments::integralPower)
                    .times(ExactRational.integer(shifted[j])));
        }
        return result;
    }

    private static PiLinear integralPower(int exponent) {
        if (exponent >= 0) {
            var polynomial = coefficients(exponent, 1, 1, 0, 0, 0);
            var sum = ExactRational.ZERO;
            for (int j = 0; j < polynomial.length; j++) {
                sum = sum.add(new ExactRational(polynomial[j], BigInteger.valueOf(2L * j + 1)));
            }
            return new PiLinear(sum, ExactRational.ZERO);
        }
        // Integral of 1/(1+u²) is π/4. The recurrence follows by differentiating u/(1+u²)^(k-1).
        var result = new PiLinear(ExactRational.ZERO, new ExactRational(BigInteger.ONE, BigInteger.valueOf(4)));
        for (int k = 2; k <= -exponent; k++) {
            var multiplier = new ExactRational(BigInteger.valueOf(2L * k - 3), BigInteger.valueOf(2L * k - 2));
            var boundary = new ExactRational(BigInteger.ONE, BigInteger.valueOf(k - 1L).shiftLeft(k));
            result = result.times(multiplier).plus(new PiLinear(boundary, ExactRational.ZERO));
        }
        return result;
    }

    /** Coefficients of (a+b*y)^p (c+d*y)^q, in ascending order. */
    static BigInteger[] coefficients(int p, int a, int b, int q, int c, int d) {
        var result = new BigInteger[p + q + 1];
        java.util.Arrays.fill(result, BigInteger.ZERO);
        result[0] = BigInteger.ONE;
        for (int i = 0; i < p + q; i++) {
            var intercept = BigInteger.valueOf(i < p ? a : c);
            var slope = BigInteger.valueOf(i < p ? b : d);
            for (int j = i + 1; j > 0; j--) {
                result[j] = result[j].multiply(intercept).add(result[j - 1].multiply(slope));
            }
            result[0] = result[0].multiply(intercept);
        }
        return result;
    }
}
