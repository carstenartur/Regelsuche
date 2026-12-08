"""Verify finite-field determinants of the rational width-shift coordinates of A_m.

Run beside strip_source_projection.py and fence_stokes.py with Python-FLINT.
Each nonzero determinant at one regular point proves invertibility over Q(n).
"""
import argparse
import csv
from fractions import Fraction
from math import prod
from pathlib import Path
import sys

from flint import fmpz, nmod, nmod_mat

DIRECTORY = Path(__file__).resolve().parent
sys.path.insert(0, str(DIRECTORY))
from strip_source_projection import project, multiply
from fence_stokes import shift


def odd_partitions(size, least=1):
    if size == 0:
        yield ()
    for k in range(least, size + 1, 2):
        for suffix in odd_partitions(size - k, k):
            yield (k,) + suffix


def product_shift(basis, q):
    """Expand every shifted basis product at one ordinary point."""
    powers = {(): {(): q ** 0}}
    atoms = {k: shift(k, q) for k in sorted({k for word in basis for k in word})}

    def transition(word):
        if word not in powers:
            powers[word] = multiply(atoms[word[0]], transition(word[1:]))
        return powers[word]

    return nmod_mat([[int(transition(word).get(p, 0)) for p in basis] for word in basis], int(q.modulus()))


def witness(m, n, prime):
    if m < 1 or n < 2 or not fmpz(prime).is_prime():
        raise ValueError('expected positive height, width >= 2 and a prime')
    basis = sorted(odd_partitions(m), key=lambda word: (-len(word), word))
    order = len(basis)
    current = None
    rows = []
    scale = nmod(1, prime)
    for lag in range(order):
        q = nmod(n + lag - 2, prime)
        coefficients = project(m, q)
        if not set(coefficients) <= set(basis):
            raise ArithmeticError('source projection changes the height')
        vector = nmod_mat([[int(scale * coefficients.get(word, 0)) for word in basis]], prime)
        if current is not None:
            vector = vector * current
        rows.append(vector.entries())
        if lag + 1 < order:
            change = product_shift(basis, q)
            current = change if current is None else change * current
            # One shift of (m*n)!/[m! ((n-2)!)^m].
            scale *= prod(m*(n + lag) + i for i in range(1, m + 1)) / (q + 1)**m
    determinant = int(nmod_mat(rows, prime).det())
    roots = {prod(Fraction((-1)**((k-1)//2), k**k) for k in word) for word in basis}
    return order, len(roots), determinant


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('heights', type=int, nargs='*', help='restrict replay to the given heights')
    args = cli.parse_args()
    with (DIRECTORY / 'cyclic-width-witnesses.tsv').open(encoding='ascii', newline='') as stream:
        known = [{k: int(v) for k,v in row.items()} for row in csv.DictReader(stream, delimiter='\t')]
    heights = set(args.heights)
    if heights - {r['height'] for r in known}:
        cli.error('the table has no witness for at least one requested height')
    if not heights:
        heights = {r['height'] for r in known}
    for r in known:
        if r['height'] not in heights:
            continue
        result = witness(r['height'], r['width'], r['prime'])
        expected = r['order'], r['distinct_rates'], r['determinant']
        if not result[2] or result != expected:
            raise ArithmeticError(f'unreproduced cyclicity witness at {r}')
        print(f"height={r['height']} width={r['width']} p={r['prime']} order={result[0]} det={result[2]}", flush=True)


if __name__ == '__main__':
    main()
