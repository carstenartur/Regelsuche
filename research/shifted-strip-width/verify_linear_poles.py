"""Prove all 15 Java residues from the signed-shuffle recurrence in Q(x,y,z)."""
from collections import Counter
from functools import cache
from itertools import combinations
from math import prod
from pathlib import Path
import re
import sys
from sympy import Poly, S, cancel, factor, factorial, fraction, symbols

x, y, z = variables = symbols("x y z")
den_weight = (y - 3) * (y - 1) * (y + 1) * (y + 3) * (y + 5)


@cache
def prefix(state):
    if not sum(state):
        return S.One
    level = sum(state)
    denominator = level + sum(var for var, v in zip(variables, state) if v == 1)
    parents = []
    for j, count in enumerate(state):
        if count:
            pred = state[:j] + (count - 1,) + state[j+1:]
            parents.append((-1)**sum(state[j+1:]) * prefix(pred))
    return factor(sum(parents) / denominator)


def linear_residues(expr, var):
    num, den = fraction(factor(expr))
    p = Poly(den, var)
    roots = p.ground_roots()
    if not (Poly(num, var).degree() < p.degree() == len(roots)
            and all(multiplicity == 1 for multiplicity in roots.values())):
        raise ValueError("expected a proper rational function with simple rational poles")
    derivative = den.diff(var)
    return {root: factor(num.subs(var, root)/derivative.subs(var, root)) for root in roots}


def pole_argument(root):
    poly = Poly(-root, y)
    if poly.degree() > 1:
        raise ValueError("unrecognized pole")
    return int(poly.nth(0)), int(poly.nth(1))


def derived():
    kernel = factor(factorial(6)*prefix((2,2,2))/factorial(3))
    num, den = fraction(kernel)
    expected_den = (prod((v+1)*(v+3)*(v+5) for v in variables)
                    * prod((u+v+2)*(u+v+4) for u,v in combinations(variables, 2)))
    if not cancel(den / expected_den).is_Rational:
        raise AssertionError("kernel denominator differs from the claimed pole product")
    # Exact symmetry justifies combining the two families with x+y and x+z poles.
    if Poly(num-num.xreplace({y:z, z:y}), x, y, z) or Poly(den-den.xreplace({y:z, z:y}), x, y, z):
        raise AssertionError("labeled-edge symmetry failed")
    poles_x = linear_residues(kernel, x)
    assert set(poles_x) == {-1,-3,-5,-y-2,-y-4,-z-2,-z-4}
    rows = []
    for root_x in (-1, -3, -5, -y-2, -y-4):
        a,b = pole_argument(root_x)
        mult = 2 if b else 1
        for root_z, value in linear_residues(poles_x[root_x], z).items():
            poly = Poly(cancel(den_weight * value * mult), y)
            coeffs = list(reversed(poly.all_coeffs()))
            if any(v.q != 1 for v in coeffs):
                raise ArithmeticError("integral coefficient expected")
            rows.append((a,b,*pole_argument(root_z),*map(int,coeffs)))
    return rows


def check_source_poles(path):
    rows = [tuple(map(int,m.split(","))) for m in
            re.findall(r"new Pole\(([ ,0-9-]+)\)", path.read_text(encoding="utf-8"))]
    if len(rows) != 15 or Counter(rows) != Counter(derived()):
        raise AssertionError("Java pole table differs from exact source residues")
    print("Proved 15 Java partial-fraction rows from the 90 signed, labeled shuffles.")


if __name__ == "__main__":
    source = (Path(sys.argv[1]) if len(sys.argv) > 1 else
              Path(__file__).resolve().parents[3] / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java")
    check_source_poles(source)
