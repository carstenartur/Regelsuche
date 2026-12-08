"""Reconstruct the rational antidifferences of the seven-to-six moving source terms.

Run with Python and python-flint. The only input is the published bridge table.
Each successful antidifference is checked as an identity of bivariate functions.
"""
import csv
import os
import json
from math import prod
from pathlib import Path

from flint import fmpz_mpoly_ctx

RING = fmpz_mpoly_ctx.get(("n", "s"), ordering="lex")
N, S = RING.gens()
CHECK_WIDTH = int(os.environ.get("CHECK_WIDTH", "0"))
if CHECK_WIDTH:
    N = RING.constant(CHECK_WIDTH)
ONE = RING.constant(1)
ZERO = RING.constant(0)


def polynomial(value):
    return value if isinstance(value, type(ONE)) else RING.constant(value)


class Fraction:
    """Reduced quotient of two integer polynomials in n and s."""
    def __init__(self, numerator=0, denominator=1):
        if isinstance(numerator, Fraction) and denominator == 1:
            self.p, self.q = numerator.p, numerator.q
            return
        p, q = polynomial(numerator), polynomial(denominator)
        if not q:
            raise ZeroDivisionError("zero polynomial denominator")
        if not p:
            self.p, self.q = ZERO, ONE
            return
        common = p.gcd(q)
        if q.leading_coefficient() < 0:
            common = -common
        self.p, self.q = p // common, q // common

    def __add__(self, other):
        other = Fraction(other)
        return Fraction(self.p * other.q + self.q * other.p, self.q * other.q)

    __radd__ = __add__

    def __neg__(self):
        return Fraction(-self.p, self.q)

    def __sub__(self, other):
        return self + -Fraction(other)

    def __rsub__(self, other):
        return Fraction(other) + -self

    def __mul__(self, other):
        other = Fraction(other)
        return Fraction(self.p * other.p, self.q * other.q)

    __rmul__ = __mul__

    def __truediv__(self, other):
        other = Fraction(other)
        return Fraction(self.p * other.q, self.q * other.p)

    def __rtruediv__(self, other):
        return Fraction(other) / self

    def __bool__(self):
        return bool(self.p)

    def at(self, argument):
        return Fraction(self.p.compose(N, argument), self.q.compose(N, argument))

    def degrees(self):
        return self.p.degrees(), self.q.degrees()


def shift(poly, amount):
    return poly.compose(N, S + amount)


def coefficient(poly, degree):
    return RING.from_dict({(i, 0): a for (i, j), a in poly.to_dict().items() if j == degree})


def rising(poly, length):
    return prod((poly + i for i in range(length)), start=ONE)


def pole_decomposition(denominator):
    """Recognize affine factors from one specialization, then prove exact division."""
    from flint import fmpz_poly
    if denominator.degrees()[1]==0:
        return {},denominator
    width=CHECK_WIDTH or 1009
    specialized=denominator.compose(RING.constant(width),S)
    if not specialized or specialized.degrees()[1]!=denominator.degrees()[1]:
        raise ArithmeticError("pole specialization dropped degree")
    coefficients=specialized.to_dict()
    univariate=fmpz_poly([coefficients.get((0,j),0) for j in range(int(specialized.degrees()[1])+1)])
    primitive=univariate//univariate.content()
    roots=primitive.roots()
    if sum(int(mult) for _,mult in roots)!=denominator.degrees()[1]:
        raise ArithmeticError("specialized denominator has nonlinear or nonintegral poles")
    candidates={}
    factors=[]
    for root,multiplicity in roots:
        value=int(root)
        slope=(value+width//2)//width
        offset=value-slope*width
        candidates.setdefault(slope,[]).append((offset,int(multiplicity)))
        factors.append((S-slope*N-offset)**int(multiplicity))
    # The specialization only proposes these factors. This division certifies
    # every factor and multiplicity over the original coefficient ring.
    while len(factors)>1:
        factors=[factors[i]*factors[i+1] if i+1<len(factors) else factors[i]
                 for i in range(0,len(factors),2)]
    quotient,remainder=divmod(denominator,factors[0])
    if remainder or quotient.degrees()[1]:
        raise ArithmeticError("affine factors failed exact reconstruction")
    return candidates,quotient


def pole_orbits(denominator):
    return pole_decomposition(denominator)[0]


def antidifference(rhs, a, b):
    """Find Y with (a(s)/b(s+1))*Y(s+1)-Y(s)=rhs. Verify by substitution."""
    cover, moved = ONE, ONE
    upper, lower = a, b
    for slope, poles in pole_orbits(rhs.q).items():
        for level in range(1, max(mult for _, mult in poles) + 1):
            offsets = [offset for offset, mult in poles if mult >= level]
            first, last = min(offsets), max(offsets)
            cover *= prod((S-slope*N-i for i in range(first, last+1)), start=ONE)
            upper *= S-slope*N-last
            lower *= S-slope*N-first
    # Move common factors at positive shifts into the polynomial RHS.
    # This bounded search proposes a solution. The identity check below decides.
    for i in range(1, 65):
        common = upper.gcd(shift(lower, i))
        if common.degrees()[1]:
            upper //= common
            lower //= shift(common, -i)
            moved *= prod((shift(common, -j) for j in range(1, i)), start=ONE)
    reduced = rhs * cover * moved
    if reduced.q.degrees()[1] != 0 or upper.degrees()[1] != lower.degrees()[1]:
        raise ArithmeticError("polynomial reduction failed")
    remainder, denominator, solution = reduced.p, reduced.q, ZERO
    order = int(upper.degrees()[1])
    for d in range(int(remainder.degrees()[1])-order+1, -1, -1):
        image = upper*(S+1)**d - lower*S**d
        degree = d+order-1
        if image.degrees()[1] != degree:
            raise ArithmeticError("unexpected Gosper pivot degree")
        pivot = coefficient(image, degree)
        leading = coefficient(remainder, degree)
        remainder = remainder*pivot - leading*image
        solution = solution*pivot + leading*S**d
        denominator *= pivot
        common = denominator.gcd(solution).gcd(remainder)
        solution, remainder, denominator = (x // common for x in (solution, remainder, denominator))
    if remainder:
        raise ArithmeticError("nonzero Gosper remainder")
    answer = Fraction(lower*solution, cover*moved*denominator)
    if Fraction(a, shift(b, 1))*answer.at(S+1) - answer - rhs:
        raise ArithmeticError("substitution into the original equation failed")
    return answer


def read_bridge(path):
    with path.open(encoding="utf-8") as handle:
        rows = list(csv.DictReader(handle, delimiter="\t"))
    if [row["coefficient"] for row in rows] != ["D", "P0", "P1", "P2", "P3"]:
        raise ValueError("need the denominator and the four six-row shift coefficients")
    return [sum((int(c)*N**i for i, c in enumerate(row["coefficients_constant_first"].split(","))),
                start=ZERO) for row in rows]


def moment_steps(height, sign):
    """R_m(t)*(X_(m+j)(t+height*j)-X_m(t)) and the corresponding R ratio."""
    t, m = height*N + sign*S, N-1
    difference, ratio = Fraction(0), Fraction(1)
    differences, ratios = [difference], [ratio]
    for _ in range(3):
        difference -= 1 / (ratio*(m+1)*(2*m+1))
        ratio *= Fraction(-(m+1)**2, t*t-(m+1)**2)
        m += 1
        for _ in range(height):
            difference += Fraction(m, t*(t+1)*(t-m)) / ratio
            ratio *= Fraction(t-m, t+m+1)
            t += 1
        differences.append(difference)
        ratios.append(ratio)
    return differences, ratios


def mixed(terms, h):
    """Coefficients of the common X(u)X(v) or X(u)X(w) product and its primitive."""
    coefficients = []
    for height, multiplier, j in terms:
        n = N+j
        if height == 7:
            scale = Fraction(rising(7*N+1, 7*j), rising(N+1, j))
        else:
            scale = Fraction(rising(6*N+1, 6*j))
        scale /= rising(h*N+1-S, h*j)*rising((6-h)*N+1+S, (6-h)*j)
        g = scale*multiplier*Fraction((3-h)*n+S, n)
        if height == 7:
            k = h*n-S
            g *= Fraction((n-k)*(5*n-k), (-n-k)*(7*n-k))
        coefficients.append((j, g))
    a, b = S-h*N, S+(6-h)*N
    g = sum((v for _, v in coefficients), Fraction(0))
    primitive = antidifference(g, a, b)
    return coefficients, primitive.at(S+1)*Fraction(a, shift(b, 1))


def constant_to_moving(terms, du, ratio):
    """Direct H(n)H(u) and the residual of H(2n)H(u) after the width shift."""
    total = Fraction(0)
    scalar = Fraction(0)
    for h, multiplier, j in terms:
        n = N+j
        scale = Fraction(rising(h*N+1, h*j)*n*n, rising(N+1, j)**h*N*N)
        weights = Fraction(rising(N, j)**2, rising(N+S, j)*rising(N-S, j))
        base = Fraction(-1 if h == 7 else -7, 2240*N**4)*multiplier*scale*weights*ratio[j]
        if h == 7:
            c1 = Fraction(-420*S*(S+n)**2*(S+2*n)*n**2,
                          prod((S+o*n for o in (-3,-2,-1,3,4,5)), start=ONE))
        else:
            c1 = Fraction(180*(S+n)**3*n**2, prod((S+o*n for o in (-3,-1,1,3,5)), start=ONE))
        c1part = base*c1*Fraction(1, n*(2*n-1))
        total += c1part
        scalar += c1part*du[j]
        if h == 7 and j == 1:
            c2 = Fraction(1680*S*(S+2*n)*n**2, prod((S+o*n for o in (-4,-1,3,6)), start=ONE))
            total += base*c2*ratio[1].at(ZERO)*du[1].at(ZERO)
    return total, scalar


def certify(path):
    d, *p = read_bridge(path)
    terms = [(7, d, 0), (7, d, 1)] + [(6, -v, j) for j, v in enumerate(p)]
    du, rho = moment_steps(2, 1)
    dv, _ = moment_steps(4, 1)
    dw, _ = moment_steps(2, -1)
    u, v, w, m = 2*N+S, 4*N+S, 2*N-S, N-1
    up = lambda t: Fraction(m, t*(t+1)*(t-m))
    down = lambda t: Fraction(-m, (t-1)*t*(t+m))
    outer, gplus = mixed(terms, 1)
    inner, hplus = mixed(terms, 3)
    print("Both mixed-product coefficient identities passed.", flush=True)

    def contribution(weights, increments):
        return sum((g*increments[j] for j, g in weights), Fraction(0))

    # The denominator converting weights to b_s H(4n+s) is reflection-invariant.
    outer_linear = contribution(outer, du) - gplus*up(u)
    outer_sym = (outer_linear + outer_linear.at(-4*N-S))/2
    outercert = cert = antidifference(outer_sym, (S-N)*(S+3*N), (S+5*N)*(S+N))
    print("Outer moving-moment antidifference proved:", cert.degrees(), flush=True)

    outer_scale = (N+S)*(N-S)*(3*N+S)*(5*N+S)
    inner_scale = (N+S)*(N-S)*(3*N-S)*(3*N+S)
    positive = (contribution(outer, dv) - gplus*up(v))/outer_scale
    positive += (contribution(inner, dw) - hplus*down(w))/inner_scale
    fixed, scalar = constant_to_moving(terms, du, rho)
    positive += fixed
    negative = (contribution(inner, du) - hplus*up(u))/inner_scale
    folded = positive - negative.at(-S)
    inner_sym = (folded + folded.at(-2*N-S))/2
    innercert = cert = antidifference((N+S)*inner_sym, S-N+1, S+3*N-1)
    print("Inner moving-moment antidifference proved:", cert.degrees(), flush=True)
    hyper = (contribution(outer, dv) - gplus*up(v))/outer_scale + negative.at(2*N+S)
    hypercert = antidifference((N+S)*hyper, S-N+1, S+3*N-1)
    print("Scalar bilateral-kernel antidifference proved:", hypercert.degrees(), flush=True)
    # Scalar contributions from the two transported moment products and their first parts.
    scalar += (sum((g*du[j]*dv[j] for j,g in outer), Fraction()) - gplus*up(u)*up(v))/outer_scale
    scalar += (sum((g*du[j]*dw[j] for j,g in inner), Fraction()) - hplus*up(u)*down(w))/inner_scale
    return dict(raw_outer=outer_linear/outer_scale, sym_outer=outer_sym/outer_scale,
                anti_outer=outercert/outer_scale, raw_inner=folded, sym_inner=inner_sym,
                anti_inner=innercert/(N+S), psi=negative.at(-S),
                hyper=hyper, anti_hyper=hypercert/(N+S), scalar=scalar)


if __name__ == "__main__":
    import sys
    result = certify(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("seven-from-six.tsv"))
    if len(sys.argv)>2:
        def encode(poly):
            return [[int(i),int(j),str(c)] for (i,j),c in poly.to_dict().items()]
        with open(sys.argv[2],"w") as out:
            json.dump({key:[encode(v.p),encode(v.q)] for key,v in result.items()},out)
