#!/usr/bin/env python3
"""Generate one explicitly local demonstration row, independently of the continued fraction."""
import csv
from decimal import Decimal, localcontext
from fractions import Fraction
import sys


def atan_reciprocal(q, terms):
    return sum((Fraction((-1) ** k, (2 * k + 1) * q ** (2 * k + 1)) for k in range(terms)), Fraction())


def pi_reference():
    """Round the Machin formula only when both rigorous endpoints round to the same decimal."""
    terms = 48
    middle = 16 * atan_reciprocal(5, terms) - 4 * atan_reciprocal(239, terms)
    power = 2 * terms + 1
    radius = Fraction(16, power * 5 ** power) + Fraction(4, power * 239 ** power)
    with localcontext() as context:
        context.prec = 60
        lower, upper = (Decimal(r.numerator) / Decimal(r.denominator) for r in (middle - radius, middle + radius))
    if lower != upper:
        raise ArithmeticError("Machin interval does not fix a 60-significant-digit reference")
    return str(lower)


if __name__ == "__main__":
    csv.writer(sys.stdout, lineterminator="\n").writerows([
        ("const_id", "name", "value", "precision"),
        ("00000000-0000-0000-0000-000000000001", "LOCAL-DEMO-pi", pi_reference(), 60)])
