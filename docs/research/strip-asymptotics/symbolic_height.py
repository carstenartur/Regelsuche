"""Derive rational asymptotic coefficients with the height left symbolic.

The partition formula applies for m >= degree. At smaller integer heights only
partitions of length <= m enter. Verify those cases against the full chamber
moment formula before extending the first five results to every height m >= 2.
"""
import argparse
import importlib.util
from functools import cache
from itertools import combinations, product
from math import factorial
from pathlib import Path

import sympy as sp

m, n = sp.symbols("m n")


def partitions(total, maximum):
    if total == 0:
        yield ()
    for first in range(min(total, maximum), 0, -1):
        for rest in partitions(total - first, first):
            yield (first,) + rest


def polynomial_binomial(value, degree):
    if degree < 0:
        return sp.Integer(0)
    return sp.rf(value - degree + 1, degree) / factorial(degree)


@cache
def chamber_ratio(partition):
    """J_{b+partition}/J_b with the products over unshifted indices telescoped."""
    length = len(partition)
    unchanged = m - length
    limit = n - 1
    value = sp.Integer(1)
    for position, shift in enumerate(partition, 1):
        index = m - position
        value *= (limit - index) / (limit - index - shift)
        value *= sp.rf(index + 1, shift) / sp.rf(index - unchanged + 1, shift)
        value *= (sp.rf(2 * limit - index - shift + 1, shift)
                  / sp.rf(2 * limit - index - unchanged - shift + 1, shift))
    for i, j in combinations(range(length), 2):
        a, b = m - i - 1, m - j - 1
        value *= (a + partition[i] - b - partition[j]) / (a - b)
        value *= (2 * limit - a - b) / (2 * limit - a - b - partition[i] - partition[j])
    return sp.factor(value)


def normalized_moment(partition):
    length = len(partition)
    value = sp.Integer(0)
    for sub in product(*(range(shift + 1) for shift in partition)):
        if any(left < right for left, right in zip(sub, sub[1:])):
            continue
        minor = sp.Matrix(length, length, lambda i, j: polynomial_binomial(
            m - j - 1 + partition[j], i - j + partition[j] - sub[i])).det()
        sign = (-1) ** (sum(partition) - sum(sub))
        value += sign * sp.factor(minor) * chamber_ratio(tuple(shift for shift in sub if shift))
    return sp.factor(value)


def partition_contribution(partition):
    weights = sp.prod(
        (n - 1 - (m - i) - j) / (m - i + j)
        for i, shift in enumerate(partition, 1) for j in range(1, shift + 1))
    return sp.factor((-1) ** sum(partition) * weights * normalized_moment(partition)**2)


def expansion_at_infinity(rational, depth):
    numerator, denominator = (sp.Poly(p, n) for p in sp.fraction(rational))
    degree = denominator.degree()
    terms = []
    for k in range(depth + 1):
        value = numerator.nth(degree - k) if degree >= k else 0
        for j in range(1, min(degree, k) + 1):
            value -= denominator.nth(degree - j) * terms[k - j]
        terms.append(sp.factor(value / denominator.LC()))
    return terms


@cache
def log_base_term(degree):
    i, j, h = sp.symbols("i j h", integer=True)
    single = sp.summation((i + 1)**degree, (i, 0, m - 1))
    binomial = sp.summation(sp.summation(h**degree, (h, 2, i + 1)), (i, 0, m - 1))
    pairs = sp.summation(sp.summation(((2 + i + j) / 2)**degree, (i, 0, j - 1)), (j, 0, m - 1))
    stirling = sp.bernoulli(degree + 1) * (m**(-degree) - m) / (degree * (degree + 1))
    return sp.factor((-m - binomial + 2 * single + 2 * pairs) / degree + stirling)


def coefficients(depth):
    base = [sp.Integer(1)]
    for k in range(1, depth + 1):
        base.append(sp.factor(sum(d * log_base_term(d) * base[k-d] for d in range(1, k+1)) / k))
    corrections = [sp.Integer(1)] + [sp.Integer(0)] * depth
    for size in range(1, depth + 1):
        for partition in partitions(size, size):
            terms = expansion_at_infinity(partition_contribution(partition), depth)
            if any(terms[:size]):
                raise ArithmeticError(f"unexpected early coefficient for partition {partition}")
            for j in range(size, depth + 1):
                corrections[j] += terms[j]
    return [sp.factor(sum(corrections[i] * base[k-i] for i in range(k+1))) for k in range(depth+1)]


def check_small_heights(terms):
    filepath = Path(__file__).with_name("verify_strip_asymptotics.py")
    spec = importlib.util.spec_from_file_location("strip_moments", filepath)
    source = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(source)
    depth = len(terms) - 1
    for height in range(2, max(7, depth) + 1):
        actual = source.source(height, depth)
        for order, term in enumerate(terms):
            if term.subs(m, height) != actual[order]:
                raise ArithmeticError(f"height {height}, order {order}: chamber coefficient disagrees")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--degree", type=int, default=5)
    options = cli.parse_args()
    if options.degree < 0:
        cli.error("degree must be nonnegative")
    answer = coefficients(options.degree)
    check_small_heights(answer)
    for order, term in enumerate(answer):
        print(f"c_{order}(m) = {term}")
