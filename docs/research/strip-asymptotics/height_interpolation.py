"""Reconstruct a fixed-order strip coefficient over Q[m] with a proved degree bound."""
import argparse
import csv
import importlib.util
from fractions import Fraction as Q
from functools import cache
from itertools import combinations, product
from math import comb, factorial, prod
from pathlib import Path


def load_source():
    path = Path(__file__).with_name("verify_strip_asymptotics.py")
    spec = importlib.util.spec_from_file_location("strip_moments", path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


source = load_source()


@cache
def partitions(size, maximum):
    if size == 0:
        return ((),)
    return tuple((first,) + rest for first in range(min(size, maximum), 0, -1)
                 for rest in partitions(size - first, first))


def contents(shape):
    return [j - i for i, size in enumerate(shape, 1) for j in range(1, size + 1)]


def linear(series, constant, slope):
    return [constant * a + (slope * series[i - 1] if i else 0) for i, a in enumerate(series)]


def chamber(m, shape, depth):
    """Expand J_{b+shape}/J_b by telescoping the unchanged indices."""
    a = [m - i for i in range(1, len(shape) + 1)]
    unchanged = m - len(shape)
    value = [Q(1)] + [Q(0)] * depth
    scale = Q(1)
    for k, shift in zip(a, shape):
        value = linear(value, 1, -1 - k)
        value = source.divide_linear(value, 1, 1 + k + shift)
        for t in range(1, shift + 1):
            scale *= Q(k + t, k - unchanged + t)
            value = linear(value, 2, -2 - k - shift + t)
            value = source.divide_linear(value, 2, 2 + k + unchanged + shift - t)
    for i, j in combinations(range(len(shape)), 2):
        scale *= Q(a[i] + shape[i] - a[j] - shape[j], a[i] - a[j])
        value = linear(value, 2, -2 - a[i] - a[j])
        value = source.divide_linear(value, 2, 2 + a[i] + a[j] + shape[i] + shape[j])
    return [scale * x for x in value]


def compressed_coefficient(m, depth):
    """Evaluate the chamber formula at one height using minors of size at most depth."""
    shapes = [shape for size in range(depth + 1) for shape in partitions(size, size)
              if len(shape) <= m]
    chambers = {shape: chamber(m, shape, depth) for shape in shapes}
    terms = [Q(1)] + [Q(0)] * depth
    for shape in shapes[1:]:
        r = sum(shape)
        moment = [Q(0)] * (depth + 1)
        upper = tuple(reversed([m - i + v for i, v in enumerate(shape, 1)]))
        for sub in product(*(range(v + 1) for v in shape)):
            if any(a < b for a, b in zip(sub, sub[1:])):
                continue
            lower = tuple(reversed([m - i + v for i, v in enumerate(sub, 1)]))
            weight = (-1) ** (r - sum(sub)) * source.binomial_minor(lower, upper)
            for i, x in enumerate(chambers[tuple(v for v in sub if v)]):
                moment[i] += weight * x
        if any(moment[:r]):
            raise ArithmeticError("unexpected early moment coefficient")
        correction = source.multiply(moment[r:], moment[r:], depth - r)
        scale = Q((-1)**r, prod(m + c for c in contents(shape)))
        for c in contents(shape):
            correction = linear(correction, 1, -1 - m - c)
        for j, x in enumerate(correction, r):
            terms[j] += scale * x

    # Logarithm of the normalized, empty-partition contribution without Stirling.
    log = [Q(0)]
    for j in range(1, depth + 1):
        double = sum((m - h + 1) * h**j for h in range(2, m + 1))
        singles = sum(h**j for h in range(1, m + 1))
        pairs = Q(sum((2 + a + b)**j for a, b in combinations(range(m), 2)), 2**j)
        log.append(Q(-m - double + 2 * singles + 2 * pairs, j))
    base = [Q(1)]
    for j in range(1, depth + 1):
        base.append(sum(k * log[k] * base[j - k] for k in range(1, j + 1)) / j)
    all_terms = source.multiply(source.multiply(terms, base, depth),
                                source.stirling_ratio(m, depth), depth)
    return all_terms[depth]


def interpolate(values, start):
    """Consecutive nodes, ascending power coefficients in the height."""
    coeffs = [Q(0)] * len(values)
    basis = [Q(1)]
    row = list(values)
    for k in range(len(values)):
        for i, b in enumerate(basis):
            coeffs[i] += row[0] * b
        basis = [v / (k + 1) for v in linear(basis + [0], -start - k, 1)]
        row = [v - u for u, v in zip(row, row[1:])]
    return coeffs


def horner(coeffs, m):
    total = Q(0)
    for coef in reversed(coeffs):
        total = m * total + coef
    return total


def stirling_coefficients(d):
    """Stirling series for one factorial from its Bernoulli logarithm."""
    bernoulli = [Q(1)]
    for k in range(1, d + 2):
        bernoulli.append(-sum(comb(k + 1, i) * b for i, b in enumerate(bernoulli)) / (k + 1))
    result = [Q(1)]
    for k in range(1, d + 1):
        result.append(sum(bernoulli[j + 1] * result[k - j] / (j + 1)
                          for j in range(1, k + 1)) / k)
    return result


def reconstruct(d):
    # The minor/content cancellation proves that m^d c_d is polynomial of degree 4d.
    # Start at height 2 so that full and shortened partition families both enter.
    start = 2
    npoints = 4 * d + 1
    values = [m**d * compressed_coefficient(m, d) for m in range(start, start + npoints)]
    numerator = interpolate(values, start)
    for m in range(start + npoints, start + npoints + 2):
        if horner(numerator, m) != m**d * compressed_coefficient(m, d):
            raise ArithmeticError(f"held-out height {m} fails")
    top = Q(1, 12**d * factorial(d))
    if numerator[-3:] != [top * Q(d * (3 * d - 7), 2), 0, top]:
        raise ArithmeticError(f"height profile failed at depth {d}")
    stirling = stirling_coefficients(d)
    if numerator[:3] != [stirling[d], 0, -stirling[d - 1] / 6] or horner(numerator, 1):
        raise ArithmeticError("low-degree coefficient or height-one anchor failed")
    for m in range(2, max(4, d + 2)):
        if horner(numerator, m) != m**d * source.source(m, d)[d]:
            raise ArithmeticError(f"full chamber comparison fails at height {m}")
    table = Path(__file__).with_name("hoehenpolynome.tsv")
    with table.open(encoding="utf-8", newline="") as stream:
        known = {int(row["depth"]): row["height_polynomial_coefficients_constant_first"]
                 for row in csv.DictReader(stream, delimiter="\t")}
    if d in known and numerator != [Q(c) for c in known[d].split(",")]:
        raise ArithmeticError(f"published polynomial disagrees at depth {d}")
    print(f"d={d}: {npoints} exact interpolation nodes, two holdouts, "
          f"full chambers at heights 2..{max(4, d + 2) - 1}; highest and lowest three powers verified.")
    print("m^d c_d(m), ascending coefficients:")
    print(",".join(str(c) for c in numerator))


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--degree", type=int, default=6)
    d = cli.parse_args().degree
    if not 1 <= d:
        cli.error("degree must be positive")
    reconstruct(d)
