"""Recover the four moving weights of both source heights as identities over Q(y)."""
from collections import defaultdict
from math import prod
from pathlib import Path
import sys

from sympy import QQ
from sympy.polys.fields import field

sys.path.insert(0, str(Path(__file__).resolve().parent))
from seven_bridge_source_edges import pole_coefficients
from seven_source_constants import read_tables

FIELD, Y = field("y", QQ)


def product_key(first, second):
    return tuple(sorted((first, second)))


def weight_residual(height, rows):
    """Compare coefficients treating every moment argument as an independent variable."""
    nodes = (-3, -1, 1, 3, 5) if height == 6 else (-4, -3, -2, -1, 1, 2, 3, 4, 5, 6)
    denominator = prod(Y + node for node in nodes)
    coefficients = defaultdict(lambda: FIELD.zero)
    for a, b, c, d, values in rows:
        if b or d:
            polynomial = sum(value * Y**power for power, value in enumerate(values))
            coefficients[product_key((a, b), (c, d))] += polynomial / denominator

    outer, inner, c1 = pole_coefficients(height, Y)
    c2 = (1680 * Y * (Y + 2) / ((Y - 4) * (Y - 1) * (Y + 3) * (Y + 6))
          if height == 7 else FIELD.zero)
    u, v, w = (2, 1), (4, 1), (2, -1)
    # H(u)+R(u) = 2*H(u)-H(-u).
    for weight, first, second in (
        (2 * outer, u, v), (-outer, (-2, -1), v), (inner, u, w),
        (c1, (1, 0), u), (c2, (2, 0), u),
    ):
        coefficients[product_key(first, second)] -= weight
    return {key: value for key, value in coefficients.items() if value}


def verify(source):
    seven, six = read_tables(source)
    for height, rows in ((6, six), (7, seven)):
        if weight_residual(height, rows):
            raise ArithmeticError(f"source and moving weights differ at height {height}")
        changed = list(rows)
        index = next(i for i, (_, b, _, d, _) in enumerate(rows) if b or d)
        a, b, c, d, values = rows[index]
        changed[index] = (a, b, c, d, (values[0] + 1, *values[1:]))
        if not weight_residual(height, changed):
            raise ArithmeticError(f"source mutation went undetected at height {height}")
    print("Both sets of moving Pfaffian weights agree over Q(y); both source mutations detected.")


if __name__ == "__main__":
    verify(Path(__file__).resolve().parent)
