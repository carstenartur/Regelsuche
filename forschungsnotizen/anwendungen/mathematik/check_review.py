#!/usr/bin/env python3
"""Independently reconstruct the rational part of the exponent-31 audit.

Python standard library only. No floating-point operation is used for a check.
The supplied a,b are copied from the fixed_basis_grid.py certificate at
Regelsuche commit 2f50f20afea42e0a8a2f7555d52b9ed18f3cd8df.

Unlike that certificate's atanh series, this check uses -log(1-u). It proves
the epsilon interval, continued-fraction index 351, and a strict 2/3 bound
for the smaller-new-exponent comparison. It does not prove Dusart's theorem
or independently formalize the general mathematical grid argument.
"""

from decimal import Decimal, localcontext
from fractions import Fraction as Q
import json


A = int("1556095533552627246390780335067207532624858656838080892018247476484757633546217236016582305898188818689508280367742001845993424030239264478911416750039480586003340464262294466538")
B = int("222659284728917207555836872298586172476537487047674653720926481551823532984942099300344580227088419773334749862651932293427135056390737286892772995102309860816945901600653842701")
N = 31
SOURCE_COMMIT = "2f50f20afea42e0a8a2f7555d52b9ed18f3cd8df"


def require(condition, message):
    """Keep every check active even under python -O."""
    if not condition:
        raise ValueError(message)


def negative_log_one_minus_bounds(u, terms):
    """Bound -log(1-u) by a positive Taylor sum and a geometric tail.

    For 0 < u < 1, after terms 1,...,L the remaining sum is positive and
    at most u**(L+1)/((L+1)*(1-u)). All quantities here are rational.
    """
    require(0 < u < 1 and terms > 0, "invalid logarithm-series parameters")
    power, partial = u, Q(0)
    for k in range(1, terms + 1):
        partial += power / k
        power *= u
    tail = power / ((terms + 1) * (1 - u))
    return partial, partial + tail


def continued_fraction_interval(low, high, target, maximum_terms=1000):
    """Find convergents shared by every real in the strict input interval."""
    require(0 < low < high, "invalid continued-fraction interval")
    num_prev2, num_prev1, den_prev2, den_prev1 = 0, 1, 1, 0
    matches = []
    for index in range(maximum_terms):
        coefficient = low.numerator // low.denominator
        if coefficient != high.numerator // high.denominator:
            return index, matches
        numerator = coefficient * num_prev1 + num_prev2
        denominator = coefficient * den_prev1 + den_prev2
        if (numerator, denominator) == target:
            matches.append(index)
        num_prev2, num_prev1 = num_prev1, numerator
        den_prev2, den_prev1 = den_prev1, denominator
        require(low > coefficient, "interval touches an exact integer endpoint")
        low, high = 1 / (high - coefficient), 1 / (low - coefficient)
    raise ValueError("continued-fraction audit needs a larger iteration limit")


def audit():
    log2_low, log2_high = negative_log_one_minus_bounds(Q(1, 2), 1300)
    gap_low, gap_high = negative_log_one_minus_bounds(Q(1, 128), 190)
    # log_2(127) = 7 - log(128/127)/log(2).
    alpha_low = 7 - gap_high / log2_low
    alpha_high = 7 - gap_low / log2_high
    error_low, error_high = B * alpha_low - A, B * alpha_high - A
    require(error_low * error_high > 0, "signed approximation error unresolved")
    epsilon_low, epsilon_high = Q(1, 2952 * B), Q(1, 2950 * B)
    require(epsilon_low < min(abs(error_low), abs(error_high)),
            "epsilon lower bound failed")
    require(max(abs(error_low), abs(error_high)) < epsilon_high,
            "epsilon upper bound failed")

    common_terms, matches = continued_fraction_interval(alpha_low, alpha_high, (A, B))
    require(matches == [351], "certificate is not the convergent at index 351")

    i_bound = N * (7 * B + 2)
    j_bound = Q(i_bound, 6)
    norm_bound = i_bound + j_bound + N
    gap_bound = Q(1, N * B) - j_bound * epsilon_high / B - N * Q(1, B * B)
    require(gap_bound > 0, "smaller-exponent separation is nonpositive")
    comparison_ratio = (norm_bound / gap_bound) / (A / epsilon_high)
    require(comparison_ratio < Q(2, 3), "strict 2/3 separation margin failed")

    # Decimal conversion is diagnostic output only, after the exact comparisons.
    with localcontext() as context:
        context.prec = 22
        ratio_decimal = str(Decimal(comparison_ratio.numerator)
                            / Decimal(comparison_ratio.denominator))
    return {
        "status": "PASS",
        "source_commit": SOURCE_COMMIT,
        "arithmetic": "fractions.Fraction; exact comparisons",
        "logarithm_series": "-log(1-u), geometric remainder bound",
        "log2_terms": 1300,
        "log128_over_127_terms": 190,
        "epsilon_interval": "1/(2952*b) < |b*log_2(127)-a| < 1/(2950*b)",
        "continued_fraction_index": matches[0],
        "index_convention": "integer part at index 0",
        "certified_common_continued_fraction_terms": common_terms,
        "denominator_digits": len(str(B)),
        "new_exponent_under_review": N,
        "smaller_exponent_comparison_exact_bound": "(N_bound/D)/(a/epsilon_plus) < 2/3",
        "comparison_ratio_decimal_for_orientation": ratio_decimal,
        "scope": "Arithmetic subcheck; prime-interval theorem and general grid proof remain external/written steps."
    }


if __name__ == "__main__":
    print(json.dumps(audit(), ensure_ascii=False, indent=2))
