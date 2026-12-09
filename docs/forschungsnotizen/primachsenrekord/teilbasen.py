"""Check which prime subbases preserve the maximum exponent-distance score.

Run next to fixed_basis_grid.py. Only Python's standard library is needed.
All score comparisons use outward rational bounds or equal integer directions.
"""
from fractions import Fraction
from functools import cache
from itertools import combinations
from math import gcd

from fixed_basis_grid import log_from_atanh, require

SCALE = 2 ** 96
LOG_TWO = log_from_atanh(Fraction(1, 3), 40)


@cache
def scaled_log(n):
    """Integer endpoints enclosing SCALE * log(n), using 1 <= n/2**k < 2."""
    k = n.bit_length() - 1
    power = 2 ** k
    z = Fraction(n - power, n + power)
    lo, hi = log_from_atanh(z, 40) if z else (0, 0)
    lo = SCALE * (k * LOG_TWO[0] + lo)
    hi = SCALE * (k * LOG_TWO[1] + hi)
    return lo.__floor__(), hi.__ceil__()


def smooth_values(primes, limit):
    rows = []
    for value in range(1, limit + 1):
        residual = value
        exponents = []
        for p in primes:
            exponent = 0
            while residual % p == 0:
                residual //= p
                exponent += 1
            exponents.append(exponent)
        if residual == 1:
            rows.append((value, tuple(exponents)))
    return rows


@cache
def score(a, b):
    value_a, exp_a = a
    value_b, exp_b = b
    delta = tuple(y - x for x, y in zip(exp_a, exp_b))
    divisor = gcd(*delta)
    direction = tuple(d // divisor for d in delta)
    lo_a, hi_a = scaled_log(value_a)
    lo_b, hi_b = scaled_log(value_b)
    lo, hi = lo_b - hi_a, hi_b - lo_a
    require(lo > 0, "positive logarithmic difference not resolved")
    norm2 = sum(d*d for d in delta)
    return direction, Fraction(norm2, hi*hi), Fraction(norm2, lo*lo)


def compare(candidate, incumbent):
    if candidate[0] == incumbent[0]:
        return 0
    if candidate[1] > incumbent[2]:
        return 1
    if incumbent[1] > candidate[2]:
        return -1
    raise ArithmeticError("overlapping score bounds for different directions")


def direct_maxima(rows):
    best = None
    records = {}
    for j, b in enumerate(rows):
        for i in range(j):
            candidate = score(rows[i], b)
            if best is None or compare(candidate, best) > 0:
                best = candidate
        if best is not None:
            records[b[0]] = best
    return records


def verify_case(primes, limit):
    full_rows = smooth_values(primes, limit)
    all_maxima = direct_maxima(full_rows)
    equal = strict = 0
    for size in range(1, len(primes) + 1):
        for subset in combinations(primes, size):
            excluded = tuple(i for i, p in enumerate(primes) if p not in subset)
            # Directly enumerate every pair with both endpoints in the subbasis.
            eligible = [row for row in full_rows if all(row[1][i] == 0 for i in excluded)]
            sub_maxima = direct_maxima(eligible)
            sub_best = None
            for x, full_best in all_maxima.items():
                sub_best = sub_maxima.get(x, sub_best)
                if sub_best is None:
                    continue
                actual = compare(full_best, sub_best)
                predicted_equal = all(full_best[0][i] == 0 for i in excluded)
                require(actual >= 0 and predicted_equal == (actual == 0),
                        f"subbasis mismatch: {primes}, {subset}, {x}")
                if predicted_equal:
                    equal += 1
                else:
                    strict += 1
    return equal, strict


def main():
    cases = [((2, 3, 7, 11), 210, (131, 645)),
             ((2, 5, 13, 17), 160, (98, 297)),
             ((2, 3, 5, 7, 11), 500, (480, 3666))]
    for primes, limit, expected in cases:
        counts = verify_case(primes, limit)
        require(counts == expected, f"unexpected census for {primes}: {counts}")
        print(f"{primes}, X <= {limit}: {sum(counts)}; equal {counts[0]}, strict {counts[1]}")
        score.cache_clear()


if __name__ == "__main__":
    main()
