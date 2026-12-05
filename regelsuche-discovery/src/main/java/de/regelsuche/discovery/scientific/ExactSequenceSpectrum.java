package de.regelsuche.discovery.scientific;

import de.regelsuche.discovery.domain.LinearRecurrenceSequenceDomain;
import de.regelsuche.discovery.domain.LinearRecurrenceSequenceDomain.RecurrenceModel;
import de.regelsuche.math.algorithms.polynomial.NativeUnivariateFactorizationEngine;
import de.regelsuche.polynomial.ExactRationalField;
import de.regelsuche.polynomial.FactorizationRequest;
import de.regelsuche.polynomial.FactorizationVerifier;
import de.regelsuche.polynomial.Monomial;
import de.regelsuche.polynomial.PolynomialRing;
import de.regelsuche.polynomial.PolynomialVariable;
import de.regelsuche.polynomial.SparsePolynomial;
import de.regelsuche.scalar.ExactRational;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

/**
 * A homogeneous, constant-coefficient recurrence inferred on an exact, equally spaced integer prefix
 * and the rational factorization evidence for its characteristic polynomial. A nonzero root r of
 * multiplicity m admits terms {@code n^j r^n} for {@code 0 <= j < m}. A zero root can encode an initial transient.
 * These statements concern the inferred recurrence; the prefix alone does not specify its continuation.
 */
public final class ExactSequenceSpectrum {
    private static final PolynomialRing<ExactRational> RING = new PolynomialRing<>(ExactRationalField.INSTANCE,
            List.of(new PolynomialVariable("z")), PolynomialRing.MonomialOrder.LEXICOGRAPHIC);
    private static final FactorizationRequest.StructuralLimits LIMITS =
            new FactorizationRequest.StructuralLimits(1, 8, 9, 4096);

    private final RecurrenceModel recurrence;
    private final SparsePolynomial<ExactRational> characteristic;
    private final FactorizationVerifier.Report<ExactRational> factorization;

    private ExactSequenceSpectrum(RecurrenceModel recurrence) {
        this.recurrence = recurrence;
        var terms = new HashMap<Monomial, ExactRational>();
        terms.put(Monomial.of(recurrence.order()), ExactRational.ONE);
        for (int lag = 1; lag <= recurrence.order(); lag++) {
            var coefficient = recurrence.coefficients().get(lag - 1);
            terms.put(Monomial.of(recurrence.order() - lag),
                    new ExactRational(coefficient.numerator().negate(), coefficient.denominator()));
        }
        characteristic = new SparsePolynomial<>(RING, terms);
        var request = FactorizationRequest.independentComplete(characteristic, LIMITS, 4096, 1_000_000);
        factorization = FactorizationVerifier.execute(NativeUnivariateFactorizationEngine.boundedRationals(), request);
    }

    /** Infer the lowest uniquely supported order, from one through eight at the caller's bound. */
    public static Optional<ExactSequenceSpectrum> infer(List<Long> observations, int maximumOrder) {
        return LinearRecurrenceSequenceDomain.inferUniqueRecurrence(observations, maximumOrder)
                .map(ExactSequenceSpectrum::new);
    }

    /** The lowest uniquely fitted order within the supplied bound. */
    public RecurrenceModel recurrence() { return recurrence; }

    /** Monic z^d - a1 z^(d-1) - ... - ad, with a1 multiplying the most recent term. */
    public SparsePolynomial<ExactRational> characteristic() { return characteristic; }

    /** The checked product, factor multiplicities, claim strength or bounded failure from the native engine. */
    public FactorizationVerifier.Report<ExactRational> factorization() { return factorization; }
}
