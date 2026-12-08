"""Reconstruct the 32 one-sum terms from the height-seven Pfaffian in Q(x,y,z).

Run this script with Python, SymPy and its optional python-flint acceleration.
Pass --write to regenerate the TSV, then rerun without arguments to verify it.
No recurrence for the counting numbers is used.
"""
import argparse
import csv
import re
from functools import cache
from itertools import combinations
from math import prod
from pathlib import Path

from sympy import Poly, QQ, cancel, factor, fraction, symbols
from sympy.polys.fields import field


def shuffle_kernel():
    """Average over labellings of the three real edges; the fourth label is the singleton."""
    field_xyz, x, y, z = field("x,y,z", QQ)

    @cache
    def prefix(state):
        if not sum(state):
            return field_xyz.one
        weight = sum(state) + sum(variable for variable, status in zip((x, y, z), state) if status == 1)
        total = field_xyz.zero
        for index, status in enumerate(state):
            if status:
                previous = state[:index] + (status - 1,) + state[index + 1:]
                total += (-1)**sum(state[index + 1:]) * prefix(previous)
        return total / weight

    # 7! from the cut numerators, 3! identical real-edge labellings.
    return (840 * prefix((2, 2, 2, 1))).as_expr()


def coefficients(poly):
    return tuple(map(int, reversed(poly.all_coeffs())))


def argument(root, y):
    p = Poly(-root, y)
    if p.degree() > 1 or p.nth(1) not in (-1, 0, 1) or not p.nth(0).is_Integer:
        raise ArithmeticError(f"unexpected affine pole {root}")
    return int(p.nth(0)), int(p.nth(1))


def derive():
    x, y, z = variables = symbols("x y z")
    numerator, denominator = fraction(shuffle_kernel())
    denominators = (prod(t + j for t in variables for j in range(1, 7))
                    * prod(u + v + j for u, v in combinations(variables, 2) for j in (2, 4)))
    if not Poly(denominator - denominators, *variables).is_zero:
        raise ArithmeticError("the kernel has a different denominator")
    if any(not Poly(numerator - numerator.xreplace({u: v, v: u}), *variables).is_zero
           for u, v in ((x, y), (y, z))):
        raise ArithmeticError("the kernel lacks the required symmetric numerator")
    roots = [-i for i in range(1, 7)] + [-y-2, -y-4, -z-2, -z-4]
    p = Poly(numerator, x)
    if p.degree() >= len(roots):
        raise ArithmeticError("the first expansion has a polynomial part")
    other = factor(denominator / prod(x - r for r in roots))
    # Products with x+z poles equal those with x+y poles after summing the
    # identical weights at y and z. This factor of two is at the sum level.
    common = prod(y + j for j in (-4, -3, -2, -1, 1, 2, 3, 4, 5, 6))
    rows = []
    for root in roots[:-2]:
        residue = factor(p.eval(root) / (other * prod(root-r for r in roots if r != root)))
        num_z, den_z = fraction(residue)
        poly_z = Poly(den_z, z)
        z_roots = poly_z.ground_roots()
        if len(z_roots) != poly_z.degree() or Poly(num_z, z).degree() >= poly_z.degree():
            raise ArithmeticError("the second expansion is not proper with distinct simple poles")
        for pole in z_roots:
            weight = 2 if root in (-y-2, -y-4) else 1
            q = Poly(cancel(common * weight * num_z.subs(z, pole) / poly_z.diff().eval(pole)), y)
            if not all(t.is_Integer for t in q.all_coeffs()):
                raise ArithmeticError("a tabulated polynomial would have nonintegral coefficients")
            rows.append((*argument(root, y), *argument(pole, y), coefficients(q)))
    if len(rows) != 32:
        raise ArithmeticError("unexpected number of pole terms")
    return sorted(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    path = Path(__file__).with_name("seven-poles.tsv")
    rows = derive()
    header = ["a", "b", "c", "d", "numerator_constant_first"]
    if args.write:
        with path.open("w", newline="", encoding="utf-8") as handle:
            out = csv.writer(handle, delimiter="\t", lineterminator="\n")
            out.writerow(header)
            out.writerows([a, b, c, d, ",".join(map(str, coeff))] for a, b, c, d, coeff in rows)
    with path.open(encoding="utf-8") as handle:
        reader = csv.reader(handle, delimiter="\t")
        if next(reader) != header:
            raise ArithmeticError("invalid pole-table header")
        actual = [(*map(int, cells[:4]), tuple(map(int, cells[4].split(",")))) for cells in reader]
    if actual != rows:
        raise ArithmeticError("pole table differs from the signed Pfaffian")
    java = path.resolve().parents[3] / (
        "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/SevenRowPoles.java")
    source = java.read_text(encoding="utf-8")
    encoded = [tuple(map(int, row.split(","))) for row in re.findall(r"new Pole\(([ ,0-9-]+)\)", source)]
    shifts = re.search(r"SINGLE_POLES = \{([ ,0-9-]+)\}", source)
    if not shifts or tuple(map(int, shifts[1].split(","))) != (-4, -3, -2, -1, 1, 2, 3, 4, 5, 6):
        raise ArithmeticError("Java denominator differs from the signed Pfaffian")
    if sorted((*row[:4], row[4:]) for row in encoded) != rows:
        raise ArithmeticError("Java pole table differs from the signed Pfaffian")
    print("All 32 pole terms reconstructed over Q(x,y,z) from 630 signed labelled shuffles.")


if __name__ == "__main__":
    main()
