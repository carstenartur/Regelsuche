#!/usr/bin/env python3
"""Exact finite cross-check of Franel continuants from binomial sums and harmonic numbers."""
import argparse
from fractions import Fraction
from math import comb, factorial


def polynomial(values, n):
    result = 0
    for value in reversed(values):
        result = result * n + value
    return result


def verify(a, b, power, gauge, depth):
    """Evaluate both sides independently of the telescoper or the Java search."""
    harmonic = [Fraction(0)]
    harmonic2 = [Fraction(0)]
    for j in range(1, depth + 1):
        harmonic.append(harmonic[-1] + Fraction(1, j))
        harmonic2.append(harmonic2[-1] + Fraction(1, j * j))
    old_p, old_q, p, q = 1, 0, a[0], 1  # indices -1 and 0
    for n in range(1, depth + 1):
        base, derivative = 0, Fraction(0)
        for k in range(n + 1):
            weight = comb(n, k) ** power
            base += weight
            derivative += weight * (power * (harmonic2[k] + harmonic2[n - k])
                                    + power**2 * (harmonic[k] - harmonic[n - k])**2) / 2
        companion = derivative / (power * (power + 1))
        scale = factorial(n)**gauge
        if q != scale * companion or p != scale * (base + (a[0] - 2) * companion):
            raise ValueError(f"continuants disagree at N={n}")
        old_p, p = p, polynomial(a, n) * p + polynomial(b, n) * old_p
        old_q, q = q, polynomial(a, n) * q + polynomial(b, n) * old_q


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--denominator", required=True, help="ascending integer coefficients, comma-separated")
    parser.add_argument("--numerator", required=True, help="ascending integer coefficients, comma-separated")
    parser.add_argument("--power", required=True, type=int, choices=range(3, 9))
    parser.add_argument("--gauge", required=True, type=int, choices=range(9))
    parser.add_argument("--depth", type=int, default=40, choices=range(1, 257), metavar="1..256")
    args = parser.parse_args()
    try:
        a = list(map(int, args.denominator.split(",")))
        b = list(map(int, args.numerator.split(",")))
        verify(a, b, args.power, args.gauge, args.depth)
    except ValueError as error:
        parser.exit(1, f"{error}\n")
    print(f"Verified {args.depth} numerator/denominator pairs by exact finite sums.")
