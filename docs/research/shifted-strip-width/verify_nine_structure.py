"""Prove minimal order and polynomial degree for actual nine-row tableau numbers."""
from fractions import Fraction
from functools import reduce
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import chamber_ore_operator as chambers
import verify_seven_structure as algebra
from verify_eight_structure import obstruction_table
from verify_strip_projection import tableau_count


# (lower layer, comparison layer, universal denominator degree, remainder degree).
# None is an exact rational solution and requires testing the next comparison layer.
OBSTRUCTIONS = [(7, 8, 444, 1288), (6, 7, 351, 1012),
                (5, 6, 258, None), (5, 7, 330, 915),
                (4, 5, 169, None), (4, 6, 237, 657),
                (3, 4, 107, None), (3, 5, 163, 443),
                (2, 3, 55, None), (2, 4, 89, None), (2, 5, 148, 381),
                (1, 2, 14, 40)]


def as_poly(p):
    return algebra.sp.Poly.from_list(list(map(int, reversed(p.coeffs()))), algebra.N, domain=algebra.sp.QQ)


def verify():
    operator, factors = chambers.make(9)
    rows = algebra.table(HERE, 'nine-operator.tsv')
    algebra.require([int(row['lag']) for row in rows] == list(range(9)), 'operator shifts')
    for p, row in zip(operator, rows, strict=True):
        algebra.require(p.degree() == 305 and list(p.coeffs()) ==
                        list(map(int, row['coefficients_constant_first'].split(','))), 'primitive operator differs')
    algebra.require(reduce(lambda a, b: a.gcd(b), operator) == 1, 'nontrivial common factor')
    layer = list(map(Fraction, (tableau_count(9, n) for n in range(1, 9))))
    for q in factors[:-1]:
        layer = [layer[j+1] - Fraction(int(q.p(j+1)), int(q.q(j+1))) * layer[j]
                 for j in range(len(layer)-1)]
    algebra.require(len(layer) == 1 and layer[0] != 0, 'zero terminal layer')
    pairs = [(as_poly(q.p), as_poly(q.q)) for q in factors]
    algebra.require(all(algebra.constant_sign_on_positive_integers(p) for pair in pairs for p in pair),
                    'possible zero or pole on positive widths')
    algebra.require(algebra.constant_sign_on_positive_integers(as_poly(operator[-1])),
                    'possible zero of leading coefficient')
    algebra.require(obstruction_table(pairs) == OBSTRUCTIONS, 'rational obstruction table differs')
    print(f'Terminal layer at n=1: {layer[0]}')
    print('Seven exact obstructions prove minimal order 8; the primitive polynomial degree is 305.')


if __name__ == '__main__':
    verify()
