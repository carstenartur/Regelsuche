"""Exact certificates for the formal order-five candidate and its six-row representation.

Run next to operators.tsv, seven-operator.tsv, seven-factors.tsv and seven-from-six.tsv.
The checks need only SymPy. Installing python-flint speeds up polynomial arithmetic.
"""
import csv
from functools import reduce
from math import comb
from pathlib import Path
import sys

import sympy as sp

N = sp.Symbol("n")
DIRECTORY = Path(__file__).resolve().parent
ZERO = sp.Poly(0, N, domain=sp.QQ)
ONE = sp.Poly(1, N, domain=sp.QQ)
X = sp.Poly(N, N, domain=sp.QQ)


def require(condition, message):
    if not condition:
        raise ArithmeticError(message)


def table(directory, name):
    with (directory / name).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def polynomial(text):
    return sp.Poly.from_list(list(map(int, text.split(",")))[::-1], N, domain=sp.QQ)


def ratio(num, den=ONE):
    require(not den.is_zero, "zero polynomial denominator")
    common = num.gcd(den)
    return num.exquo(common), den.exquo(common)


def times(left, right):
    return ratio(left[0] * right[0], left[1] * right[1])


def minus(left, right):
    a, b = left
    c, d = right
    return ratio(a*d - b*c, b*d)


def forward(pair, steps=1):
    return tuple(poly.shift(steps) for poly in pair)


def at(pair, index):
    return pair[0].eval(index) / pair[1].eval(index)


def constant_sign_on_positive_integers(poly):
    coeffs = poly.shift(1).all_coeffs()
    return all(c > 0 for c in coeffs) or all(c < 0 for c in coeffs)


def ore_product(factors):
    """Expand left multiplication by E-q, shifting each coefficient of the operand."""
    coeffs = [(ONE, ONE)]
    for q in factors:
        higher = [(ZERO, ONE)] + [forward(u) for u in coeffs]
        lower = [times(q, u) for u in coeffs] + [(ZERO, ONE)]
        coeffs = [minus(a, b) for a, b in zip(higher, lower)]
    return coeffs


def normalizes_to(operator, product):
    return all(a * operator[-1] == b * coefficient
               for coefficient, (a, b) in zip(operator, product, strict=True))


def orbit_orders(poly):
    """Irreducible factors on the same integral-shift orbit get a common monic key."""
    result = {}
    for factor, exponent in poly.factor_list()[1]:
        factor = factor.monic()
        degree = factor.degree()
        step = int(sp.floor(factor.nth(degree - 1) / degree))
        key = factor.shift(-step)
        result.setdefault(key, {})[step] = exponent
    return result


def universal_denominator(f, g):
    """Bound the poles of h in f E(h) + g h = polynomial."""
    left, right = orbit_orders(f), orbit_orders(g)
    den = ONE
    for key in left.keys() & right.keys():
        a, b = left[key], right[key]
        for j in range(min(b), max(a)):
            from_left = sum(v for k, v in b.items() if k <= j)
            from_right = sum(v for k, v in a.items() if k > j)
            den *= key.shift(j) ** min(from_left, from_right)
    return den


def rational_solution(present, following, target):
    """Solve following E(h) - present h = target for every rational h."""
    a, b = present
    c, d = following
    u, v = target
    require(all(t.degree() == z.degree() for t, z in (present, following)), "factor degree")
    require(a.LC()*d.LC() != b.LC()*c.LC() and not u.is_zero, "indicial degeneracy")
    f, g, rhs = c*b*v, -a*d*v, b*d*u
    common = f.gcd(g).gcd(rhs)
    f, g, rhs = (t.exquo(common) for t in (f, g, rhs))
    den = universal_denominator(f, g)
    max_degree = den.degree() + u.degree() - v.degree()
    F, G = f*den, g*den.shift(1)
    remainder = rhs*den*den.shift(1)
    require(F.degree() == G.degree() == (F+G).degree(), "degree of homogeneous images")
    numerator = ZERO
    for j in range(max_degree, -1, -1):
        col = F*(X+ONE)**j + G*X**j
        if remainder.degree() > col.degree():
            break
        if remainder.degree() == col.degree():
            leading = remainder.LC() / col.LC()
            numerator += leading * X**j
            remainder -= leading * col
    solution = None if not remainder.is_zero else ratio(numerator, den)
    if solution is not None:
        lhs = minus(times(following, forward(solution)), times(present, solution))
        require(minus(lhs, target)[0].is_zero, "rational particular solution")
    return solution, den.degree(), remainder.degree()


def independence(factors, initial):
    layer = list(map(sp.Integer, initial))
    for factor in factors[:-1]:
        layer = [layer[j+1] - at(factor, j+1) * layer[j] for j in range(len(layer)-1)]
    require(layer == [sp.Rational(46348318629045288445, 81809712748)], "terminal layer")
    for lo, hi, degree, rest in [(3,4,112,331), (2,3,76,221), (0,1,10,28)]:
        solution, observed, residual = rational_solution(factors[lo], factors[hi], (ONE, ONE))
        require((solution, observed, residual) == (None, degree, rest), "adjacent obstruction")
    particular, _, _ = rational_solution(factors[1], factors[2], (ONE, ONE))
    require(particular is not None and [t.degree() for t in particular] == [37,37], "split layer")
    u, v = forward(particular)
    require(rational_solution(factors[1], factors[3], (-u, v)) == (None,67,185),
            "second obstruction in split layer")


def reduced_residual(bridge, six, factors):
    """Apply four first-order factors to binomial(7n,n) sum_j Pj/D * a6(n+j)."""
    weights = [ratio(t, bridge[0]) for t in bridge[1:]]
    def rising(k):
        return reduce(lambda a, b: a*b, (k*X+i for i in range(1, k+1)), ONE)
    growth = ratio(rising(7), rising(6)*rising(1))
    for q in factors[1:]:
        shifted = [(ZERO, ONE)] + [times(growth, forward(w)) for w in weights]
        # Replace the fourth shift via the known six-row recurrence.
        end = shifted.pop()
        shifted = [minus(w, times(end, (s, six[-1]))) for w, s in zip(shifted, six)]
        weights = [minus(w, times(q, old)) for w, old in zip(shifted, weights)]
    return [num for num, _ in weights]


def run(directory):
    base = table(directory, "operators.tsv")
    six = [polynomial(row["coefficients_constant_first"]) for row in base if row["rows"] == "6"]
    seven = [polynomial(row["coefficients_constant_first"]) for row in table(directory, "seven-operator.tsv")]
    factors = [(polynomial(r["numerator_constant_first"]),polynomial(r["denominator_constant_first"]))
               for r in table(directory, "seven-factors.tsv")]
    entries = table(directory, "seven-from-six.tsv")
    require([row["coefficient"] for row in entries] == ["D","P0","P1","P2","P3"], "bridge row order")
    bridge = [polynomial(r["coefficients_constant_first"]) for r in entries]
    initial = [1,1,64,33461,69705920]
    require(len(six) == 5 and len(seven) == 6 and len(factors) == 5, "operator order")
    require([p.degree() for p in seven] == [94]*6 and reduce(sp.Poly.gcd, seven).is_one, "primitive operator")
    require(all(constant_sign_on_positive_integers(p) for p in [six[-1], seven[-1], bridge[0]]),
            "leading coefficient or bridge denominator")
    require(all(constant_sign_on_positive_integers(p) for pair in factors for p in pair), "factor root or pole")
    require(factors[0][0] == -factors[0][1], "first factor")
    require([(a.degree(), b.degree()) for a, b in factors] == [(d,d) for d in (0,19,53,93,127)],
            "factor degrees")
    limits = [a.LC() / b.LC() for a, b in factors]
    require(limits == [-1,sp.Rational(823543,3125),sp.Rational(823543,729),
                       -sp.Rational(823543,27),823543], "factor limits")
    product = ore_product(factors)
    require(normalizes_to(seven, product), "Ore factorization")
    independence(factors, initial)
    require(all(p.degree() == 43 for p in bridge), "bridge degrees")
    require(all(p.is_zero for p in reduced_residual(bridge,six,factors)), "bridge residual")
    counts = list(map(sp.Integer, [1,1,32,5741]))
    for j in range(1,4):
        counts.append(-sum(p.eval(j)*a for p,a in zip(six[:-1],counts[j-1:j+3]))/six[-1].eval(j))
    for j in range(1,5):
        proposed = comb(7*j,j)*sum(t.eval(j)*a for t,a in zip(bridge[1:],counts[j-1:j+3]))/bridge[0].eval(j)
        require(proposed == initial[j-1]+initial[j], "bridge initial value")
    require(not normalizes_to([seven[0]+ONE]+seven[1:],product), "operator mutation survived")
    changed = bridge.copy()
    changed[1] += ONE
    require(any(not p.is_zero for p in reduced_residual(changed,six,factors)), "bridge mutation survived")
    print("Five Ore factors; formal candidate minimal order 5, degree 94 at order 5.")
    print("Four exact bridge residuals vanish, four initial values match; both mutations detected.")


if __name__ == "__main__":
    run(Path(sys.argv[1]) if len(sys.argv)>1 else DIRECTORY)
