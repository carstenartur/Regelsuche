"""Exact width shifts for alternating path integrals with endpoints fixed at 0 and 1."""
from collections import defaultdict
from fractions import Fraction
from functools import cache
from math import comb, factorial, prod


def shift(length, q, *, choose_last=False):
    """Expand J_length(q+1) in products of J_odd(q). Keys retain every part 1.

    q may be a nonnegative integer, a Fraction or a rational-function-field
    generator. Choosing either end first implements the same Stokes relation.
    """
    if length <= 0 or length % 2 == 0:
        raise ValueError("the shifting basis uses positive odd lengths")
    if isinstance(q, int):
        q = Fraction(q)
    one = (q + 1)**0
    zero = 0 * one

    @cache
    def reduce(excess):
        k = len(excess)
        if k == 1 or (k % 2 and not any(excess)):
            return {(k,): one}
        result = defaultdict(lambda: zero)
        if k % 2:
            choices = [i for i, exponent in enumerate(excess) if exponent]
            j = choices[-1] if choose_last else choices[0]
            before = list(excess)
            before[j] -= 1
            factor = (-1)**j * (q + excess[j])
            for key, value in reduce(tuple(before)).items():
                result[key] += factor * value
            cuts = [i for i in range(1, k) if (i <= j and i % 2) or (i > j and i % 2 == 0)]
        else:
            cuts = range(1, k, 2)
        for i in cuts:
            for a, va in reduce(excess[:i]).items():
                for b, vb in reduce(excess[i:]).items():
                    result[tuple(sorted(a + b))] += va * vb
        denominator = k * q + sum(excess) + k - 1
        return {key: value / denominator for key, value in result.items() if value}

    return reduce((1,) * length)


@cache
def direct_integral(exponents):
    """Exact independent polynomial integration for nonnegative integer edge exponents."""
    if not exponents:
        raise ValueError("expected at least one edge")
    coefficients = [Fraction(0)] * exponents[0] + [Fraction(1)]
    for exponent in exponents[1:]:
        # In the next vertex's orientation a previous density f(t) appears as f(1-t).
        reflected = [sum(a * (-1)**j * comb(i,j) for i,a in enumerate(coefficients) if i >= j)
                     for j in range(len(coefficients))]
        coefficients = [Fraction(0)] * (exponent + 1) + [
            a * Fraction(factorial(i)*factorial(exponent), factorial(i+exponent+1))
            for i,a in enumerate(reflected)]
    return sum(coefficients)


def check():
    for k in (1, 3, 5, 7, 9):
        for q in range(5):
            direct = direct_integral((q+1,) * k)
            terms = shift(k, q)
            if terms != shift(k, q, choose_last=True):
                raise ArithmeticError("the opposite integration order gives other coefficients")
            if any(sum(parts) != k or any(t % 2 == 0 for t in parts) for parts in terms):
                raise ArithmeticError("invalid index in shifted moment basis")
            value = sum(weight * prod(direct_integral((q,)*part) for part in parts)
                        for parts,weight in terms.items())
            if value != direct:
                raise ArithmeticError(f"Stokes reduction disagrees with direct integration for k={k}, q={q}")
    print("25 exact width shifts agree with direct polynomial integration, including exponent zero.")


if __name__ == "__main__":
    check()
