package de.regelsuche.sdk.discovery.reference;

import de.regelsuche.math.algorithms.sequence.PolynomialRecurrences.Model;
import de.regelsuche.math.algorithms.sequence.RationalRecurrences;
import de.regelsuche.math.algorithms.sequence.PolynomialRecurrenceReference;
import java.math.BigInteger;
import java.net.URI;
import java.util.List;
import java.util.Optional;

/**
 * Local references for three polynomial families in NIST DLMF, version 1.2.8.
 * Each row represents the primitive operator on terms a(n), a(n+1), a(n+2) for n >= 0.
 * A match identifies this polynomial operator. Initial conditions identify its solution.
 */
public enum DlmfRecurrenceReference {
    /** T_0 = 1, T_1 = x. */
    CHEBYSHEV_T("T_n", "18.5.E1", 1, List.of(
            new Term(0, 0, 0, 1), new Term(1, 0, 1, -2), new Term(2, 0, 0, 1))),

    /** Q_n = 2^n P_n, Q_0 = 1, Q_1 = 2x. The DLMF table gives the unscaled P_n. */
    LEGENDRE_SCALED("2^n P_n", "18.5.E5", 2, List.of(
            new Term(0, 0, 0, 4), new Term(0, 1, 0, 4),
            new Term(1, 0, 1, -6), new Term(1, 1, 1, -4),
            new Term(2, 0, 0, 2), new Term(2, 1, 0, 1))),

    /** Physicists' Hermite polynomials, H_0 = 1, H_1 = 2x. */
    HERMITE_H("H_n", "18.5.E13", 2, List.of(
            new Term(0, 0, 0, 2), new Term(0, 1, 0, 2),
            new Term(1, 0, 1, -2), new Term(2, 0, 0, 1)));

    /** DLMF release for the cited rows and equations, published 2026-09-15. */
    public static final String VERSION = "1.2.8";
    /** General three-term recurrence. The table supplies the family-specific factors. */
    public static final URI RECURRENCE = URI.create("https://dlmf.nist.gov/18.9.E1");
    public static final URI RECURRENCE_TABLE = URI.create("https://dlmf.nist.gov/18.9.T1");

    /** multiplier * n^indexPower * x^parameterPower times a(n+lag). */
    public record Term(int lag, int indexPower, int parameterPower, int multiplier) {}

    private final PolynomialRecurrenceReference operator;
    private final String family;
    private final URI valueDefinition;
    private final List<Term> terms;

    DlmfRecurrenceReference(String family, String valueEquation, int secondMultiplier, List<Term> terms) {
        operator = new PolynomialRecurrenceReference(BigInteger.ONE, BigInteger.valueOf(secondMultiplier),
                terms.stream().map(t -> new PolynomialRecurrenceReference.Term(
                        t.lag(), t.indexPower(), t.parameterPower(), t.multiplier())).toList());
        this.family = family;
        this.valueDefinition = URI.create("https://dlmf.nist.gov/" + valueEquation);
        this.terms = List.copyOf(terms);
    }

    public String family() { return family; }
    public URI valueDefinition() { return valueDefinition; }
    public List<Term> terms() { return terms; }

    /** Evaluate from published initial conditions and check every available observation at the requested site. */
    public Optional<BigInteger> valueAt(int index, RationalRecurrences.Sample site, int maximumSteps, int maximumBits) {
        return operator.valueAt(index, site, maximumSteps, maximumBits);
    }

    PolynomialRecurrenceReference operator() { return operator; }

    /**
     * Tests coefficient equality over Z[n,x] in the SDK's primitive, sign-normalized convention.
     * Includes zero coefficients and extra monomials admitted by the candidate's bounds.
     */
    public boolean matches(Model model) {
        return operator.matches(model);
    }
}
