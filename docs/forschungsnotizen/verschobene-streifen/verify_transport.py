"""Verify short-time empty-to-empty TASEP probabilities with a tagged exit count.

On N=n-1 initially empty sites, take m exits and finish empty. For positive
rational bond rates r_0,...,r_N, the first nonzero Taylor coefficient is
A_m(n) (r_0 ... r_N)**m / (mn)!. All calculations use exact rational numbers.
Run with Python 3.9 or later; no additional packages are needed.
"""

from collections import defaultdict
from fractions import Fraction
from functools import cache
from math import factorial, prod


def strip_count(rows, width):
    """Count linear extensions by adding eligible cells of the shifted strip."""
    @cache
    def extensions(filled):
        if filled[-1] == width:
            return 1
        total = 0
        for i, length in enumerate(filled):
            if length == width:
                continue
            # The rightmost required cell of the preceding row is one column ahead.
            if i and filled[i - 1] < min(length + 2, width):
                continue
            new = filled[:i] + (length + 1,) + filled[i + 1:]
            total += extensions(new)
        return total

    return extensions((0,) * rows)


def allowed_jumps(mask, rates):
    """(New occupation, exit increment, rate) for each enabled open-chain bond."""
    if not mask & 1:
        yield mask | 1, 0, rates[0]
    for bond in range(1, len(rates) - 1):
        left = 1 << (bond - 1)
        right = left << 1
        if mask & left and not mask & right:
            yield mask ^ left ^ right, 0, rates[bond]
    last = 1 << (len(rates) - 2)
    if mask & last:
        yield mask ^ last, 1, rates[-1]


def generator_derivatives(rates, exits):
    """Return successive Q^d matrix entries up to d = (N+1)m + 1."""
    if len(rates) < 2 or any(rate <= 0 for rate in rates) or exits < 1:
        raise ValueError("use at least one site, positive rates and a positive exit count")
    moves = [tuple(allowed_jumps(mask, rates)) for mask in range(1 << (len(rates) - 1))]
    derivatives = []
    vector = {(0, 0): 1}
    for degree in range(len(rates) * exits + 2):
        derivatives.append(vector.get((0, exits), 0))
        if degree == len(rates) * exits + 1:
            break
        next_vector = defaultdict(int)
        for (mask, count), value in vector.items():
            for new_mask, inc, rate in moves[mask]:
                weight = value * rate
                # Exits beyond the target cannot return; retain their escape rate.
                next_vector[mask, count] -= weight
                if count + inc <= exits:
                    next_vector[new_mask, count + inc] += weight
        vector = next_vector
    return derivatives


def check(rows, rates):
    width = len(rates)
    jumps = rows * width
    tableaux = strip_count(rows, width)
    derivatives = generator_derivatives(rates, rows)
    expected = tableaux * prod(rates) ** rows
    assert not any(derivatives[:jumps])
    assert derivatives[jumps] == expected
    assert derivatives[jumps + 1] < 0
    leading = Fraction(expected, factorial(jumps))
    following = Fraction(derivatives[jumps + 1], factorial(jumps + 1))
    return tableaux, leading, following


if __name__ == "__main__":
    for width in (2, 3, 4):
        rates = tuple(Fraction(a, b) for a, b in ((2, 3), (3, 5), (5, 7), (7, 11))[:width])
        for rows in (1, 2, 3, 8):
            count, leading, following = check(rows, rates)
            print(f"N={width - 1}, m={rows}, A={count}, lead={leading}, next={following}")
        if width >= 3:
            swapped = (rates[1], rates[0], *rates[2:])
            other_count, other_leading, other_following = check(8, swapped)
            assert (other_count, other_leading) == (count, leading)
            assert other_following != following
    assert strip_count(8, 3) == 128
    assert strip_count(8, 4) == 195025
