"""Linear independence over Q(q) of the odd fence products at a fixed weight."""
from collections import defaultdict
from functools import cache
from fractions import Fraction
from math import prod
from pathlib import Path
import sys
from sympy import QQ
from sympy.polys.fields import field

sys.path.insert(0, str(Path(__file__).resolve().parent))
from fence_stokes import shift

FIELD, Q = field("q", QQ)


def partitions(weight, start=1):
    if weight == 0:
        yield ()
    for part in range(start, weight + 1, 2):
        for rest in partitions(weight - part, part):
            yield (part, *rest)


@cache
def atom(k):
    return shift(k, Q)


@cache
def row(parts):
    """Expand one shifted product as a linear combination of unshifted products."""
    if not parts:
        return {(): FIELD.one}
    result = defaultdict(lambda: FIELD.zero)
    for indices, left in row(parts[1:]).items():
        for group, right in atom(parts[0]).items():
            result[tuple(sorted(indices + group))] += left * right
    return {key: value for key, value in result.items() if value}


def limiting_ratio(coefficient):
    if coefficient.numer.degree() != coefficient.denom.degree():
        raise ArithmeticError("the characteristic ratio is not finite and nonzero")
    return coefficient.numer.LC / coefficient.denom.LC


def roots(poly):
    values = []
    for factor, multiplicity in poly.factor_list()[1]:
        if factor.degree() != 1:
            raise ArithmeticError(f"unverified nonlinear factor {factor}")
        values.extend([-factor.get((0,), 0) / factor[(1,)]] * multiplicity)
    return values


def diagonal_factor(k):
    sign = (-1)**((k-1)//2)
    return sign * (Q+1)**(k-1) / (k**k * prod(Q+1+FIELD(Fraction(t,k)) for t in range(1,k)))


def diagonal(parts):
    return prod((diagonal_factor(k) for k in parts), start=FIELD.one)


def orbit_order(coefficient, k):
    representative = QQ(-1, k)
    def count(poly):
        return sum((x - representative).denominator == 1 for x in roots(poly))
    return count(coefficient.numer) - count(coefficient.denom)


def check_colliding_rates():
    # 3^18 = 9^9. Equal limits still have distinct divisors on the -1/9 orbit.
    ratio = diagonal((3,)*6) / diagonal((1,)*9 + (9,))
    if limiting_ratio(ratio) != 1 or orbit_order(ratio, 9) != 1:
        raise ArithmeticError("failed to distinguish equal limiting rates at weight 18")


def no_rational_solution(a, b, target):
    """Certify that a(q)t(q+1)+b(q)t(q)=target(q) has no rational solution."""
    den = a.denom.lcm(b.denom).lcm(target.denom)
    f, g, rhs = [value.numer * den.exquo(value.denom) for value in (a, b, target)]
    common = f.gcd(g).gcd(rhs)
    f, g, rhs = [poly.exquo(common) for poly in (f, g, rhs)]
    # The leftmost and rightmost poles in any shift-orbit for t force
    # roots of f and g, respectively, separated by a positive integer.
    left, right = roots(f), roots(g)
    if not all(-2 < root <= -1 for root in left + right):
        raise ArithmeticError("a zero of a cleared multiplier is outside the Stokes band")
    if any(v > u and (v-u).denominator == 1 for u in left for v in right):
        raise ArithmeticError("a pole orbit may occur in a rational solution")
    if not rhs or f.degree() != g.degree() or not (f.LC + g.LC) or rhs.degree() >= f.degree():
        raise ArithmeticError("a polynomial solution has not been ruled out")
    return f.degree(), rhs.degree()


def prove(height):
    basis = sorted(partitions(height), key=lambda parts: (-len(parts), parts))
    factors = [row(parts)[parts] for parts in basis]
    if any(a != diagonal(parts) for a, parts in zip(factors, basis)):
        raise ArithmeticError("diagonal does not have the stated product formula")
    rates = [limiting_ratio(value) for value in factors]
    for i, parts in enumerate(basis):
        for j in range(i):
            if rates[i] == rates[j]:
                k = max(k for k in set(parts + basis[j]) if parts.count(k) != basis[j].count(k))
                if orbit_order(factors[i] / factors[j], k) == 0:
                    raise ArithmeticError("a coincident limiting rate was not distinguished")
    proofs = []
    for i, parts in enumerate(basis):
        coefficients = row(parts)
        if any(group not in basis[:i+1] for group in coefficients):
            raise ArithmeticError("the Stokes matrix is not triangular")
        if i == 0:
            continue
        j = max(t for t in range(i) if coefficients.get(basis[t]))
        degrees = no_rational_solution(factors[j], -factors[i], coefficients[basis[j]])
        proofs.append((i, j, *degrees))
    return basis, proofs


if __name__ == "__main__":
    check_colliding_rates()
    print("Equal limiting rates at weight 18 are distinguished on the -1/9 shift orbit.")
    for height in list(map(int, sys.argv[1:])) or [8, 9]:
        basis, proofs = prove(height)
        print(f"Weight {height}: all {len(basis)} actual moment products are independent over Q(q).")
        print("  (new basis index, obstruction index, multiplier degree, right-hand-side degree)")
        for proof in proofs:
            print(" ", proof)
