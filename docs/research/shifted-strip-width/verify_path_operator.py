"""Verify a width recurrence against the rank-sign integral and its zigzag moment basis."""
import csv
from functools import reduce
from math import factorial, prod
from pathlib import Path
import argparse
import sys

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here))
from ratpoly import Rat, pol, x
from strip_source_projection import project, multiply
from fence_stokes import shift, direct_integral


def partitions(size, least=1):
    if size == 0:
        yield ()
    for k in range(least, size+1, 2):
        for suffix in partitions(size-k, k):
            yield (k,) + suffix


def source_rows(m, order):
    n = Rat(x)
    q = n-2
    basis = sorted(partitions(m), key=lambda word: (-len(word), word))
    one_step = {k: shift(k, q) for k in range(1, m+1, 2)}
    transition = []
    for word in basis:
        expansion = {(): Rat(1)}
        for k in word:
            expansion = multiply(expansion, one_step[k])
        if not set(expansion) <= set(basis):
            raise ArithmeticError("shift changes the number of edges")
        transition.append([expansion.get(p, Rat()) for p in basis])
    # Relative growth of (m*n)!/[m! ((n-2)!)^m] from one width to the next.
    scale = prod(m*n+j for j in range(1, m+1)) / (n-1)**m
    first = project(m, q)
    if not set(first) <= set(basis):
        raise ArithmeticError("source project returned a different height")
    row = [first.get(part, Rat()) for part in basis]
    result = [row]
    for _ in range(order):
        forward = [Rat(v.p(x+1), v.q(x+1))*scale for v in row]
        row = [sum((v*Tj for v, Tj in zip(forward, column)), Rat()) for column in zip(*transition)]
        result.append(row)
    return basis, result


def invertible_at(rows, width, prime):
    def residue(v):
        return int(v.p(width)) * pow(int(v.q(width)), -1, prime) % prime
    A = [[residue(v) for v in row] for row in rows]
    determinant = 1
    for i in range(len(A)):
        pivot = next((j for j in range(i,len(A)) if A[j][i]), None)
        if pivot is None:
            return 0
        if pivot != i:
            A[i], A[pivot] = A[pivot], A[i]
            determinant = -determinant
        determinant = determinant*A[i][i] % prime
        inv = pow(A[i][i], -1, prime)
        for j in range(i+1, len(A)):
            c = A[j][i]*inv % prime
            A[j] = [(a-c*b) % prime for a,b in zip(A[j], A[i])]
    return determinant


def verify(m, path):
    with path.open(encoding='ascii') as handle:
        records = [row for row in csv.DictReader(handle, delimiter='\t')
                   if 'rows' not in row or int(row['rows']) == m]
    if not records:
        raise ValueError(f'no operator supplied for height {m}')
    order = len(records)-1
    if [int(record['lag']) for record in records] != list(range(order+1)):
        raise ValueError('missing or displaced lag')
    P = [pol([int(e) for e in row['coefficients_constant_first'].split(',')]) for row in records]
    basis, rows = source_rows(m, order)
    if len(basis) != order or reduce(lambda a, b: a.gcd(b), P) != pol(1):
        raise ArithmeticError("inconsistent order or nonprimitive operator")
    def apply_operator(coefficients):
        return [sum((Rat(p) * row[j] for p, row in zip(coefficients, rows)), Rat())
                for j in range(len(basis))]

    residual = apply_operator(P)
    if any(residual):
        raise ArithmeticError(f"nonzero coefficient at {basis[next(i for i, v in enumerate(residual) if v)]}")
    # Deliberately corrupt the published constant term and reapply the same verifier.
    altered = [P[0] + 1, *P[1:]]
    if apply_operator(altered) != rows[0] or not any(rows[0]):
        raise ArithmeticError("the altered operator passed the negative control")
    signed = P[-1](x+1).coeffs()
    if not signed[0] or not (all(t>=0 for t in signed) or all(t<=0 for t in signed)):
        raise ArithmeticError('positive singular leading coefficient not excluded')
    det = invertible_at(rows[:-1], 23, 1_000_000_007)
    if not det:
        raise ArithmeticError('cyclic basis rank deficient')
    # The source reduction uses n>=2. At width 1 the count is 1 by the OEIS convention.
    counts=[1]
    for n in range(2,order+2):
        q = n-2
        integral = sum(c*prod(direct_integral((q,)*k) for k in word)
                       for word,c in project(m,q).items())
        count=integral*factorial(m*n)/(factorial(m)*factorial(q)**m)
        if count.denominator != 1: raise ArithmeticError('nonintegral count')
        counts.append(count.numerator)
    if sum(int(p(1))*a for p,a in zip(P,counts)):
        raise ArithmeticError('the initial window failed')
    print(f'Height {m}: all {order} symbolic coefficients vanish, width 1 holds, altered operator rejected.', flush=True)
    print(f'Cyclic determinant at n=23 modulo 1000000007: {det}.',flush=True)
    print('Initial values:',counts[:-1],flush=True)

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("height", type=int)
    parser.add_argument("table", type=Path, help="TSV file of primitive polynomial coefficients")
    args = parser.parse_args()
    verify(args.height, args.table)
