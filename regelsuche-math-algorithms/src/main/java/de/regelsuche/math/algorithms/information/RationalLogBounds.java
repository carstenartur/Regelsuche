package de.regelsuche.math.algorithms.information;

import de.regelsuche.math.algorithms.certificates.CertificateWork;
import de.regelsuche.math.algorithms.information.FiniteInformation.Interval;
import de.regelsuche.scalar.ExactRational;
import java.math.BigInteger;
import static de.regelsuche.scalar.ExactRational.ONE;
import static de.regelsuche.scalar.ExactRational.ZERO;

/** Rational interval arithmetic for the nonzero summands of mutual information. */
final class RationalLogBounds {
    // Running sum, ln(2), numerator/log result, and the next interval can coexist.
    static final int INTERVAL_CELLS = 8;
    private static final ExactRational TWO = ExactRational.integer(2);
    private final int terms;
    private final CertificateWork work;
    private Interval lnTwo;

    RationalLogBounds(int terms, CertificateWork work) {
        this.terms = terms;
        this.work = work;
    }

    Interval addContribution(Interval total, ExactRational joint, ExactRational row, ExactRational column) {
        if (joint.isZero()) return total; // 0 log 0 = 0, including an empty marginal row or column.
        var ratio = work.div(joint, work.mul(row, column));
        var logarithm = log2(ratio);
        return new Interval(work.add(total.lower(), work.mul(joint, logarithm.lower())),
            work.add(total.upper(), work.mul(joint, logarithm.upper())));
    }

    /** Write r=2^k u with 1 <= u < 2. Only ln(u) and ln(2) need series bounds. */
    private Interval log2(ExactRational ratio) {
        int exponent = ratio.numerator().bitLength() - ratio.denominator().bitLength();
        var power = ExactRational.integer(work.check(BigInteger.ONE.shiftLeft(Math.abs(exponent))));
        var u = exponent >= 0 ? work.div(ratio, power) : work.mul(ratio, power);
        if (u.compareTo(ONE) < 0) {
            u = work.mul(u, TWO);
            exponent--;
        }
        var integer = ExactRational.integer(exponent);
        if (u.isOne()) return new Interval(integer, integer);
        if (lnTwo == null) lnTwo = naturalLog(TWO);
        var numerator = naturalLog(u);
        return new Interval(work.add(integer, work.div(numerator.lower(), lnTwo.upper())),
            work.add(integer, work.div(numerator.upper(), lnTwo.lower())));
    }

    /**
     * For z=(u-1)/(u+1), 0 <= z <= 1/3, integrate the geometric series for
     * 2/(1-z²) to obtain ln(u)=2 sum z^(2j+1)/(2j+1).
     * After n terms the remaining denominators are at least 2n+1; the tail
     * is bounded above by 2 z^(2n+1) / ((2n+1)(1-z²)).
     */
    private Interval naturalLog(ExactRational u) {
        var z = work.div(work.sub(u, ONE), work.add(u, ONE));
        var square = work.mul(z, z);
        var next = z;
        var sum = ZERO;
        for (int j = 0; j < terms; j++) {
            sum = work.add(sum, work.div(next, ExactRational.integer(2L * j + 1)));
            next = work.mul(next, square);
        }
        var lower = work.mul(TWO, sum);
        var remainder = work.div(work.mul(TWO, next),
            work.mul(ExactRational.integer(2L * terms + 1), work.sub(ONE, square)));
        return new Interval(lower, work.add(lower, remainder));
    }
}
