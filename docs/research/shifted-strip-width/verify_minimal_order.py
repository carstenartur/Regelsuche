"""Exact minimality certificate for the six-row width recurrence (Python 3, SymPy)."""

import csv
from functools import reduce
from pathlib import Path

import sympy as sp

N = sp.Symbol("n")
DIRECTORY = Path(__file__).resolve().parent
PRIME = 1_000_000_007


def read_table(filename):
    with (DIRECTORY / filename).open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def polynomial(coefficients):
    values = [int(value) for value in coefficients.split(",")]
    return sp.Poly.from_list(values[::-1], N, domain=sp.QQ)


def value(pair, n):
    numerator, denominator = pair
    return numerator.eval(n) / denominator.eval(n)


def verify_factorization(factors, operator):
    """E f(n) = f(n+1) E. Bound degrees after clearing all shifted denominators."""
    degree_bound = max(p.degree() for p in operator) + sum(
        (len(factors) - index) * max(a.degree(), b.degree())
        for index, (a, b) in enumerate(factors)
    )
    for n in range(1, degree_bound + 2):
        coeffs = [sp.Integer(1)]
        for pair in reversed(factors):
            # Append (E - q) on the right, with q shifted once per power of E.
            result = [sp.Integer(0)] * (len(coeffs) + 1)
            for k, coefficient in enumerate(coeffs):
                result[k] -= coefficient * value(pair, n + k)
                result[k + 1] += coefficient
            coeffs = result
        assert all(operator[-1].eval(n) * c == p.eval(n) for p, c in zip(operator, coeffs))


def orbit_orders(poly):
    """Group irreducibles by integer translation, retaining every multiplicity."""
    orbits = {}
    for factor, exponent in poly.factor_list()[1]:
        factor = factor.monic()
        degree = factor.degree()
        shift = int(sp.floor(factor.nth(degree - 1) / degree))
        representative = factor.shift(-shift)
        orbits.setdefault(representative, {})[shift] = exponent
    return orbits


def universal_denominator(forward, present):
    """Bound pole orders of r for polynomial A*r(n+1) + B*r(n) = C."""
    left, right = orbit_orders(forward), orbit_orders(present)
    denominator = sp.Poly(1, N, domain=sp.QQ)
    for representative in left.keys() & right.keys():
        a, b = left[representative], right[representative]
        for j in range(min(b), max(a)):
            from_left = sum(v for k, v in b.items() if k <= j)
            from_right = sum(v for k, v in a.items() if k > j)
            denominator *= representative.shift(j) ** min(from_left, from_right)
    return denominator.clear_denoms(convert=True)[1]


def determinant_mod(rows):
    determinant = 1
    for j in range(len(rows)):
        pivot = next((k for k in range(j, len(rows)) if rows[k][j]), None)
        if pivot is None:
            return 0
        if pivot != j:
            rows[j], rows[pivot] = rows[pivot], rows[j]
            determinant = -determinant
        determinant = determinant * rows[j][j] % PRIME
        inverse = pow(rows[j][j], -1, PRIME)
        for k in range(j + 1, len(rows)):
            multiplier = rows[k][j] * inverse % PRIME
            rows[k] = [(x - multiplier * y) % PRIME for x, y in zip(rows[k], rows[j])]
    return determinant


def check_obstruction(present_pair, forward_pair, rhs, expected):
    """If the augmented square determinant survives modulo PRIME, no rational r exists."""
    a, b = present_pair
    c, d = forward_pair
    rhs_num, rhs_den = (sp.Poly(part, N, domain=sp.QQ) for part in sp.fraction(sp.cancel(rhs)))
    assert a.degree() == b.degree() and c.degree() == d.degree()
    assert a.LC() * d.LC() != b.LC() * c.LC() and rhs_num.degree() <= rhs_den.degree()
    forward, present, target = c * b * rhs_den, -a * d * rhs_den, b * d * rhs_num
    common = forward.gcd(present).gcd(target)
    forward, present, target = (poly.exquo(common) for poly in (forward, present, target))
    denominator = universal_denominator(forward, present)
    degree = denominator.degree()
    f = forward * denominator
    g = present * denominator.shift(1)
    h = target * denominator * denominator.shift(1)
    rows = []
    for t in range(10, 10 + degree + 2):
        # The augmented row for P(n), in the basis 1, n, ..., n**degree.
        values = [poly.eval(t) for poly in (f, g, h)]
        ft, gt, ht = (int(x.p) * pow(int(x.q), -1, PRIME) % PRIME for x in values)
        rows.append([(ft * pow(t + 1, j, PRIME) + gt * pow(t, j, PRIME)) % PRIME
                     for j in range(degree + 1)] + [ht])
    result = degree, determinant_mod(rows)
    assert result == expected and result[1] != 0
    return result


def main():
    factors = [(polynomial(row["numerator_constant_first"]), polynomial(row["denominator_constant_first"]))
               for row in read_table("factors.tsv")]
    rows = [row for row in read_table("operators.tsv") if row["rows"] == "6"]
    operator = [polynomial(row["coefficients_constant_first"]) for row in rows]
    assert [int(row["lag"]) for row in rows] == list(range(5)) and len(factors) == 4
    assert [p.degree() for p in operator] == [46] * 5 and reduce(sp.Poly.gcd, operator).is_one
    assert all(min(b.shift(1).all_coeffs()) > 0 for _, b in factors)
    assert min(factors[-1][0].shift(1).all_coeffs()) > 0
    verify_factorization(factors, operator)

    layer = [1, 1, 32, 5741]
    for pair in factors[:3]:
        layer = [layer[j+1] - value(pair, j+1) * layer[j] for j in range(len(layer)-1)]
    assert layer == [sp.Rational(841011016, 4297)]
    limits = [a.LC() / b.LC() for a, b in factors]
    assert limits == [sp.Rational(46656, 3125), 64, -1728, 46656]
    q1, q2 = (a.as_expr() / b.as_expr() for a, b in factors[:2])
    n = N
    quintic = 9584*n**5 + 12658*n**4 + 268*n**3 - 5491*n**2 - 2349*n - 270
    split = (5*(n+1)*(3*n+1)*(3*n+2)*(5*n+1)*(5*n+2)*(5*n+3)*(5*n+4)*(8*n-3)
             / (16*(2*n+1)*(6*n-1)*(6*n+1)*quintic))
    shifted_split = split.subs(n, n+1)
    assert sp.cancel(q2 * shifted_split - q1 * split - 1) == 0
    assert sp.isprime(PRIME)
    for i, j, rhs, expected in [(2, 3, 1, (45, 421973555)), (1, 2, 1, (24, 323658825)),
                                 (0, 2, -shifted_split, (24, 188483961))]:
        degree, determinant = check_obstruction(factors[i], factors[j], rhs, expected)
        print(f"q{j+1} E(r) - q{i+1} r: denominator degree {degree}, determinant {determinant}")
    print("Six-row recurrence: minimal order 4 over Q(n), minimal degree at order 4 is 46.")


if __name__ == "__main__":
    main()
