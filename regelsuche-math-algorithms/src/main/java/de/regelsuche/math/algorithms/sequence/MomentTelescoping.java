package de.regelsuche.math.algorithms.sequence;

import de.regelsuche.math.algorithms.sequence.PositiveMomentIdentities.Witness;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import java.util.List;

/** Creative telescoping of rational moments, checked by univariate polynomial identities of bounded degree. */
final class MomentTelescoping {
    private MomentTelescoping() {}

    static boolean proves(List<BigInteger> a, List<BigInteger> b, Witness witness) {
        var h = witness.step();
        // Numerators of H², H, 1 over (1+y)^(2r), stored with their powers of y as offsets.
        var twice = RationalMoments.coefficients(2 * h.q(), 1, -1, 0, 0, 0);
        var once = RationalMoments.coefficients(h.q(), 1, -1, h.r(), 1, 1);
        var unit = RationalMoments.coefficients(2 * h.r(), 1, 1, 0, 0, 0);
        int maxPower = Math.max(2 * h.p() + twice.length, Math.max(h.p() + once.length, unit.length)) - 1;
        int scaleDegree = witness.scale().size() - 1;
        int inputDegree = Math.max(2 * scaleDegree, Math.max(a.size() - 1 + scaleDegree, b.size() - 1));
        // After solving for T_0..T_M, both tail residuals have numerator degree <= inputDegree+M+1 in m.
        for (int m = 0; m <= inputDegree + maxPower + 1; m++) {
            var previous = PositiveMomentIdentities.evaluate(witness.scale(), m);
            var current = PositiveMomentIdentities.evaluate(witness.scale(), m + 1);
            var lhs = new BigInteger[maxPower + 1];
            java.util.Arrays.fill(lhs, BigInteger.ZERO);
            add(lhs, twice, 2 * h.p(), previous.multiply(current));
            add(lhs, once, h.p(), previous.multiply(PositiveMomentIdentities.evaluate(a, m + 1)).negate());
            add(lhs, unit, 0, PositiveMomentIdentities.evaluate(b, m + 1).negate());
            if (!isTotalDerivative(witness, m, lhs)) return false;
        }
        return true;
    }

    private static void add(BigInteger[] sum, BigInteger[] row, int start, BigInteger factor) {
        for (int i = 0; i < row.length; i++) sum[start + i] = sum[start + i].add(row[i].multiply(factor));
    }

    private static boolean isTotalDerivative(Witness w, int m, BigInteger[] lhs) {
        var h = w.step();
        int p = w.weight().p() + m * h.p();
        int q = w.weight().q() + m * h.q();
        int r = w.weight().r() + m * h.r();
        int constant = 1 + 2 * p;
        int linear = -2 * (q + 2 * h.r() + r);
        int quadratic = -5 - 2 * (p + q) + 4 * h.r() + 2 * r;
        var twoBack = ExactRational.ZERO;
        var oneBack = ExactRational.ZERO;
        // Differentiate W H^m u(1-y)(1+y)^(1-2h.r) T(y). Match the coefficients from y^0 upward.
        for (int j = 0; j < lhs.length + 2; j++) {
            var target = j < lhs.length ? ExactRational.integer(lhs[j]) : ExactRational.ZERO;
            var residual = target.subtract(oneBack.multiply(ExactRational.integer(linear)))
                    .subtract(twoBack.multiply(ExactRational.integer(quadratic - 2L * (j - 2))));
            if (j >= lhs.length && !residual.isZero()) return false;
            twoBack = oneBack;
            oneBack = residual.divide(ExactRational.integer(constant + 2L * j));
        }
        return true;
    }
}
