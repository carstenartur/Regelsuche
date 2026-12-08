"""Reproduce the three rational upper bounds using only Python's standard library."""

from fractions import Fraction


def overlap_profile(half, denominator):
    """Integer overlaps for signed shifts from 1-n through n-1 (even mirrored grid)."""
    heights = tuple(half) + tuple(reversed(half))
    n = len(heights)
    if not heights or any(type(q) is not int or not 0 <= q <= denominator for q in heights):
        raise ValueError("the witness has an invalid cell height")
    if 2 * sum(heights) != n * denominator:
        raise ValueError("the witness does not have unit mass")

    complement = tuple(denominator - q for q in heights)
    direct = [
        sum(heights[i] * complement[i - k] for i in range(max(k, 0), min(n + k, n)))
        for k in range(1 - n, n)
    ]

    # Kronecker substitution computes every coefficient of H(X) G_rev(X).
    # In base 2**bits each coefficient is below the base, so there is no carry.
    bits = (n * denominator**2).bit_length()
    mask = (1 << bits) - 1
    packed_h = sum(q << (i * bits) for i, q in enumerate(heights))
    packed_g = sum(q << (i * bits) for i, q in enumerate(reversed(complement)))
    product = packed_h * packed_g
    polynomial = [(product >> (i * bits)) & mask for i in range(2 * n - 1)]
    if polynomial != direct:
        raise ArithmeticError("direct overlap and polynomial coefficients differ")
    return direct


WITNESSES = (
    (1300,
     (0, 0, 0, 0, 0, 13, 0, 18, 689, 1020, 1004, 1291, 0, 0, 231, 1172, 803,
      518, 695, 1113, 893, 208, 723, 1087, 674, 1060, 1254, 602, 1173, 1170, 995,
      1247, 1154, 1293),
     Fraction(5472013, 14365000), (-14, 14)),
    (950,
     (0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 28, 0, 700, 685, 558, 933, 899, 540, 3,
      0, 0, 227, 805, 810, 483, 483, 334, 561, 803, 822, 428, 290, 232, 646, 884,
      551, 433, 917, 884, 692, 499, 679, 950, 839, 702, 832, 930, 826, 912, 950),
     Fraction(1718927, 4512500), (-22, 22)),
    (1887,
     (0, 0, 0, 0, 0, 19, 0, 26, 1000, 1481, 1458, 1875, 0, 0, 334, 1701, 1165,
      752, 1009, 1614, 1297, 302, 1049, 1577, 978, 1539, 1820, 874, 1703, 1698,
      1445, 1810, 1676, 1877),
     Fraction(46116883, 121066146), (-18, 18)),
)


if __name__ == "__main__":
    historical = Fraction("0.3809268534330870")
    for d, half, expected, maximizing_lags in WITNESSES:
        n = 2 * len(half)
        overlaps = overlap_profile(half, d)
        peak = max(overlaps)
        lags = tuple(i + 1 - n for i, value in enumerate(overlaps) if value == peak)
        bound = Fraction(2 * peak, n * d**2)
        if bound != expected or lags != maximizing_lags or bound >= historical:
            raise ArithmeticError("certificate mismatch")
        print(f"N={n} D={d} signed_lags={len(overlaps)} max={peak} k={lags} "
              f"bound={bound} decimal={float(bound):.15f}")
