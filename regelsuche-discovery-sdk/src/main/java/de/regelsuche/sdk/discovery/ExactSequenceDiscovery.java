package de.regelsuche.sdk.discovery;

import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.sequence.AlgebraicModularSeries;
import de.regelsuche.math.algorithms.sequence.JointPolynomialSequenceRelations;
import java.math.BigInteger;
import java.util.List;

/** Opt-in exact constraints and modular algebraic series, with fitting and validation kept explicit. */
public final class ExactSequenceDiscovery {
    private ExactSequenceDiscovery() {}

    /** Finite fitting agreement plus independent reserved-term predictions; not an all-index proof. */
    public static JointPolynomialSequenceRelations.Discovery discoverRelations(int firstIndex,
            List<BigInteger> fitting, List<BigInteger> reserved, int forecastCount,
            JointPolynomialSequenceRelations.Limits limits) {
        return de.regelsuche.discovery.scientific.ExactSequenceDiscovery.discoverRelations(
                firstIndex, fitting, reserved, forecastCount, limits);
    }

    /** Exact modular evaluation conditional on the supplied polynomial and nonsingular initial branch. */
    public static AlgebraicModularSeries.Construction constructAlgebraicSeries(Polynomial polynomial,
            BigInteger initial, int prime, int exponent, AlgebraicModularSeries.Limits limits) {
        return AlgebraicModularSeries.construct(polynomial, initial, prime, exponent, limits);
    }

    public static de.regelsuche.discovery.scientific.ExactSequenceDiscovery.AlgebraicResult validateAlgebraicSeries(
            Polynomial polynomial, BigInteger initial, int prime, int exponent, List<BigInteger> independentPrefix,
            AlgebraicModularSeries.Limits constructionLimits, long validationWork) {
        return de.regelsuche.discovery.scientific.ExactSequenceDiscovery.validateAlgebraicSeries(polynomial,
                initial, prime, exponent, independentPrefix, constructionLimits, validationWork);
    }
}
