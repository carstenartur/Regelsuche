package de.regelsuche.measurement;

import java.math.BigDecimal;
import java.math.BigInteger;

/** An exact measurement or result in lowest terms with a positive denominator. */
public record Fraction(BigInteger numerator, BigInteger denominator) implements Comparable<Fraction> {
    public static final Fraction ZERO = new Fraction(BigInteger.ZERO, BigInteger.ONE);
    public static final Fraction ONE = new Fraction(BigInteger.ONE, BigInteger.ONE);

    public Fraction {
        if (denominator.signum() == 0) throw new IllegalArgumentException("ZERO_DENOMINATOR");
        BigInteger divisor = numerator.gcd(denominator);
        if (denominator.signum() < 0) divisor = divisor.negate();
        numerator = numerator.divide(divisor);
        denominator = denominator.divide(divisor);
    }

    /** Exact conversion of finite calibration decimals. The scale is bounded before exponentiation. */
    public static Fraction decimal(BigDecimal value) {
        if (Math.abs((long) value.scale()) > 19000 || value.unscaledValue().bitLength() > 65536)
            throw new IllegalArgumentException("CALIBRATION_DECIMAL_TOO_LARGE");
        return value.scale() < 0
            ? new Fraction(value.unscaledValue().multiply(BigInteger.TEN.pow(-value.scale())), BigInteger.ONE)
            : new Fraction(value.unscaledValue(), BigInteger.TEN.pow(value.scale()));
    }

    Fraction negate() { return new Fraction(numerator.negate(), denominator); }
    Fraction abs() { return numerator.signum() < 0 ? negate() : this; }
    boolean isZero() { return numerator.signum() == 0; }
    int signum() { return numerator.signum(); }
    Fraction add(Fraction b) {
        return new Fraction(numerator.multiply(b.denominator).add(b.numerator.multiply(denominator)),
            denominator.multiply(b.denominator));
    }
    Fraction subtract(Fraction b) { return add(b.negate()); }
    Fraction multiply(Fraction b) { return new Fraction(numerator.multiply(b.numerator), denominator.multiply(b.denominator)); }
    Fraction divide(Fraction b) { return new Fraction(numerator.multiply(b.denominator), denominator.multiply(b.numerator)); }

    @Override public int compareTo(Fraction b) {
        return numerator.multiply(b.denominator).compareTo(b.numerator.multiply(denominator));
    }
    @Override public String toString() {
        return denominator.equals(BigInteger.ONE) ? numerator.toString() : numerator + "/" + denominator;
    }
}
