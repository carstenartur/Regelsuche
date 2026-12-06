package de.regelsuche.math.algorithms.sequence;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Checks a supplied telescoper as a bivariate polynomial identity and applies the Franel Apéry-limit theorem. */
public final class BinomialPowerReplay {
    private BinomialPowerReplay() {}

    /** The certified value is offset + inversePiSquaredCoefficient / pi^2. */
    public static final class Identity {
        private final BigInteger offset;
        private final BinomialPowerIdentities.Witness witness;

        private Identity(BigInteger offset, BinomialPowerIdentities.Witness witness) {
            this.offset = offset;
            this.witness = witness;
        }

        public BigInteger offset() { return offset; }
        public int inversePiSquaredCoefficient() { return 6 * (witness.power() + 1); }
        public BinomialPowerIdentities.Witness witness() { return witness; }
    }

    public static Optional<Identity> verify(List<BigInteger> denominators, List<BigInteger> numerators,
            BinomialPowerIdentities.Witness witness) {
        var a = List.copyOf(denominators);
        var b = List.copyOf(numerators);
        if (PolynomialContinuedFraction.proveConvergence(a, b).isEmpty()) return Optional.empty();
        int d = witness.factorialPower();
        int s = witness.power();
        if (d >= b.size() || b.subList(0, d).stream().anyMatch(c -> c.signum() != 0)) return Optional.empty();
        var beta = b.subList(d, b.size());
        int degreeN = Math.max(s + witness.differences().size() - 1,
                2 * s + Math.max(d, Math.max(a.size(), beta.size()) - 1));
        int degreeK = Math.max(2 * s, s + witness.differences().getFirst().size() - 1);
        // A polynomial of these separate degrees vanishing on this full rectangular grid is identically zero.
        for (int n = 2; n <= 2 + degreeN; n++) {
            var coeff = new ArrayList<BigInteger>();
            for (int j = 0; j < witness.differences().getFirst().size(); j++) {
                BigInteger value = BigInteger.ZERO;
                for (int i = 0; i < witness.differences().size(); i++) {
                    value = value.add(BinomialPowerIdentities.choose(n - s - 3, i)
                            .multiply(witness.differences().get(i).get(j)));
                }
                coeff.add(value);
            }
            BigInteger factor = BigInteger.valueOf((long) n * (n - 1)).pow(s);
            BigInteger first = factor.multiply(BigInteger.valueOf(n).pow(d));
            BigInteger second = BinomialPowerIdentities.evaluate(a, n - 1).multiply(BigInteger.valueOf(n - 1).pow(s));
            BigInteger third = BinomialPowerIdentities.evaluate(beta, n - 1);
            for (int k = 0; k <= degreeK; k++) {
                BigInteger nk = BigInteger.valueOf(n - k);
                BigInteger lhs = first.subtract(second.multiply(nk.pow(s)))
                        .subtract(third.multiply(nk.multiply(nk.subtract(BigInteger.ONE)).pow(s)));
                BigInteger rhs = nk.pow(s).multiply(newton(coeff, k))
                        .subtract(BigInteger.valueOf(k).pow(s).multiply(newton(coeff, k - 1)));
                if (!lhs.equals(rhs)) return Optional.empty();
            }
        }
        return Optional.of(new Identity(a.getFirst().subtract(BigInteger.TWO), witness));
    }

    private static BigInteger newton(List<BigInteger> coefficients, int argument) {
        BigInteger value = BigInteger.ZERO;
        for (int i = 0; i < coefficients.size(); i++) {
            value = value.add(BinomialPowerIdentities.choose(argument, i).multiply(coefficients.get(i)));
        }
        return value;
    }
}
