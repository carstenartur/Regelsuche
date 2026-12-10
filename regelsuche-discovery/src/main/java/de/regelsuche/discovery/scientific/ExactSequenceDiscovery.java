package de.regelsuche.discovery.scientific;

import de.regelsuche.math.algorithms.equivalence.Polynomial;
import de.regelsuche.math.algorithms.sequence.AlgebraicModularSeries;
import de.regelsuche.math.algorithms.sequence.JointPolynomialSequenceRelations;
import java.math.BigInteger;
import java.util.List;
import java.util.Optional;

/** Explicit experimental sequence paths; existing default generator portfolios are unchanged. */
public final class ExactSequenceDiscovery {
    private ExactSequenceDiscovery() {}

    public static JointPolynomialSequenceRelations.Discovery discoverRelations(int firstIndex,
            List<BigInteger> fitting, List<BigInteger> reserved, int forecastCount,
            JointPolynomialSequenceRelations.Limits limits) {
        return JointPolynomialSequenceRelations.discover(firstIndex, fitting, reserved, forecastCount, limits);
    }

    /** A mathematical construction for the supplied branch and a separate finite-data check of its source. */
    public record AlgebraicResult(AlgebraicModularSeries.Construction construction,
                                   Optional<AlgebraicModularSeries.Validation> validation) {}

    public static AlgebraicResult validateAlgebraicSeries(Polynomial polynomial, BigInteger initial, int prime,
            int exponent, List<BigInteger> independentPrefix, AlgebraicModularSeries.Limits constructionLimits,
            long validationWork) {
        if (independentPrefix.isEmpty() || independentPrefix.size() > 65_536 || validationWork < 1) {
            throw new IllegalArgumentException("1..65536 independent observations and a positive validation budget required");
        }
        independentPrefix = List.copyOf(independentPrefix);
        var built = AlgebraicModularSeries.construct(polynomial, initial, prime, exponent, constructionLimits);
        var observations = independentPrefix;
        return new AlgebraicResult(built,
                built.automaton().map(automaton -> automaton.validatePrefix(observations, validationWork)));
    }
}
