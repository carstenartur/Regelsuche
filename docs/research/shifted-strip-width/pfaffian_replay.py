"""Independent six-height replay using Proposition 6.4, DOI 10.5281/zenodo.24724638.

Uses the matching moment formula, independent of the JVM winding determinant.
Small-width proof diagnostics are rational. Distant point checks use NumPy
for exact int64 modular arithmetic; every product is reduced before reuse.
"""
from argparse import ArgumentParser
from fractions import Fraction
from itertools import permutations, product
from math import comb, factorial, prod
from pathlib import Path


def matchings():
    """Ordered list of unordered pairs, with sign from crossing pairs."""
    for order in permutations(range(6)):
        pairs = tuple(zip(order[::2], order[1::2]))
        if any(i > j for i, j in pairs) or sorted(pairs) != list(pairs):
            continue
        crossings = sum(a < x < b < y for a, b in pairs for x, y in pairs)
        masks = [sum(1 << i for i, (a, b) in enumerate(pairs) if a <= cut < b)
                 for cut in range(5)]
        yield (-1) ** crossings, masks


def numerator_coefficients(n):
    return [((-1) ** r) * (1 if r == 0 else 2) * comb(2*n-2, n-1-r) for r in range(n)]


def contributions(n):
    weights = numerator_coefficients(n)
    scale = Fraction(factorial(6*n), factorial(n)**6 * factorial(6) * weights[0]**3)
    table = [[Fraction(k*n, k*n+i) for i in range(3*n)] for k in range(1, 6)]
    result = []
    for sign, masks in matchings():
        whole = Fraction(0)
        for powers in product(range(n), repeat=3):
            term = prod(weights[r] for r in powers)
            for cut, mask in enumerate(masks):
                term *= table[cut][sum(r for j, r in enumerate(powers) if mask & (1 << j))]
            whole += term
        result.append(sign * scale * whole)
    return result


def source_residue(n, prime):
    import numpy as np
    weights = np.array([c % prime for c in numerator_coefficients(n)], dtype=np.int64)
    # The scale is rational, so reduce numerator and denominator in the prime field.
    denominator = factorial(n)**6 * factorial(6) * int(weights[0])**3
    scale = (factorial(6*n) % prime) * pow(denominator, -1, prime) % prime
    axis = np.arange(n, dtype=np.int64)
    axes = [axis[:, None], axis[None, :]]
    moments = [np.array([(k*n * pow(k*n+i, -1, prime)) % prime for i in range(3*n)],
                        dtype=np.int64) for k in range(1, 6)]
    pair_weight = (weights[:, None] * weights[None, :]) % prime
    total = 0
    for sign, masks in matchings():
        # Collect contributions independent of the first power outside its loop.
        base = pair_weight.copy()
        remaining = []
        for cut, mask in enumerate(masks):
            offsets = sum(axis for bit, axis in enumerate(axes, 1) if mask & (1 << bit))
            if mask & 1:
                remaining.append((moments[cut], offsets))
            else:
                base = base * moments[cut][offsets] % prime
        subtotal = 0
        for first in range(n):
            layer = base
            for moment, offsets in remaining:
                layer = layer * moment[first + offsets] % prime
            subtotal += int(weights[first]) * (int(np.sum(layer)) % prime)
        total += sign * subtotal
    return total * scale % prime


def operator():
    rows = Path(__file__).with_name("operators.tsv").read_text().splitlines()[1:]
    return [[int(x) for x in row.split("\t")[2].split(",")] for row in rows if row.startswith("6\t")]


def evaluate(coefficients, n):
    value = 0
    for c in reversed(coefficients):
        value = value*n + c
    return value


def predict(op, n):
    values = [1, 1, 32, 5741]
    for index in range(1, n-3):
        weights = [evaluate(row, index) for row in op]
        new, remainder = divmod(-sum(a*b for a,b in zip(weights, values)), weights[-1])
        if remainder:
            raise ArithmeticError(f"nonintegral recurrence at index {index}")
        values = values[1:] + [new]
    return values[-1]


def check_matching_telescope(op):
    # If each matching separately had a zero-boundary certificate for the recovered
    # operator, every one of these 15 rational residuals would have to vanish.
    n = 2
    weights = [evaluate(row, n) for row in op]
    values = [contributions(n+j) for j in range(5)]
    residuals = [sum(w * block[i] for w, block in zip(weights, values)) for i in range(15)]
    if sum(residuals) or any(v == 0 for v in residuals):
        raise ArithmeticError("unexpected individual or total matching residual")
    print(f"zero individual matching residuals at width 2: {residuals.count(0)}/15; total residual 0")
    for n, row in enumerate(values, 2):
        if sum(row) != [1,32,5741,3142704,3777546912][n-2]:
            raise ArithmeticError(f"incorrect literal count at width {n}")


if __name__ == "__main__":
    cli = ArgumentParser()
    cli.add_argument("width", nargs="*", type=int)
    args = cli.parse_args()
    law = operator()
    check_matching_telescope(law)
    for n in args.width:
        if not 4 <= n <= 512:
            cli.error("select widths 4..512")
        for prime in (998244353, 1004535809):
            actual = source_residue(n, prime)
            if predict(law, n) % prime != actual:
                raise ArithmeticError(f"source mismatch at width {n}, prime {prime}")
            print(f"width={n} prime={prime} matched={actual}", flush=True)
