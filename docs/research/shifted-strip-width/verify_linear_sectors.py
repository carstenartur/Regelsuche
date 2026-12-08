"""Exact binomial/factorial identities for the two moving-product source sectors."""
import csv
from math import prod
from pathlib import Path
from runpy import run_path
import sys

from sympy import Rational, cancel, combsimp, factorial, factor, symbols


def require_zero(expr, label):
    if factor(cancel(expr)) != 0:
        raise AssertionError(label)


def check(factors):
    n, s, k, N = symbols("n s k N", integer=True)
    m = n-1
    y = s/n

    def C(top, bottom):
        return factorial(top)/(factorial(bottom)*factorial(top-bottom))

    # The common sign (-1)^s is omitted, and the weight is doubled also at s=0.
    scale = factorial(6*n)*n**2/(720*factorial(n)**6)
    weight = 2*C(2*m,m-s)/C(2*m,m)
    def R(t):
        return 2*factorial(m)**2*factorial(t-m-1)/factorial(t+m)
    u,v,w = 2*n+s,4*n+s,2*n-s
    qa = 320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
    qb = -320*y/((y-3)*(y-1)*(y+1)*(y+3))
    # Obtain the same mixed coefficients directly from the signed shuffles; reflection
    # replaces H(-u) by H(u)-R(u) in the mixed term with first argument 4n+s.
    poles = run_path(str(Path(__file__).with_name("verify_linear_poles.py")))
    common_den = (y-3)*(y-1)*(y+1)*(y+3)*(y+5)
    rows = {tuple(row[:4]): sum(c*y**j for j,c in enumerate(row[4:]))/common_den
            for row in poles["derived"]()}
    require_zero(qa - rows[2,1,4,1] - rows[4,1,-2,-1] - rows[4,1,2,1],
                 "reflected mixed coefficient at 4n+s")
    require_zero(qb - rows[2,1,2,-1], "mixed coefficient at 2n-s")
    for h, t, coefficient in [(n,v,qa),(3*n,w,qb)]:
        product = scale*weight*coefficient*R(u)*R(t)
        expected = -Rational(32,9)/n*(3*n-h+s)*C(6*n,h-s)
        require_zero(combsimp(product/expected)-1, "moving sector factorial cancellation")

    def A(k):
        return (N-k)*(N-1-2*k)/(2*(N-1))
    require_zero(A(k)+k/(N-k+1)*A(k-1)-(N/2-k), "discrete antidifference")
    # G_h(n)-G_h(0)-g_h(0)/2. Keep the distinct binomials and signs formal.
    # With h=n initial C(6n,n), terminal C(6n,0)=1.
    D, E, odd = symbols("D E odd")
    at = lambda j: A(j).subs(N,6*n)
    first = Rational(32,9)/n*(odd*at(0)-D*at(n)) + Rational(16,9)/n*2*n*D
    require_zero(first + Rational(16,9)*((8*n-3)/(6*n-1)*D-6*odd), "first boundary")
    # With h=3n initial D=C(6n,3n), terminal E=C(6n,2n).
    second = Rational(32,9)/n*(odd*E*at(2*n)-D*at(3*n))
    require_zero(second - Rational(32,9)*(3*D/(2*(6*n-1))+
                odd*2*(2*n-1)*E/(6*n-1)), "second boundary")
    # Compute the n->n+1 ratio in elementary products; compare the actual recovered factor.
    ratio = prod(6*n+j for j in range(1,7))/((n+1)*prod(5*n+j for j in range(1,6)))
    ratio *= (8*n+5)*(6*n-1)/((6*n+5)*(8*n-3))
    with factors.open() as rows:
        first = next(csv.DictReader(rows,delimiter="\t"))
    readpoly = lambda column: sum(int(v)*n**i for i,v in enumerate(first[column].split(",")))
    require_zero(ratio - readpoly("numerator_constant_first")/readpoly("denominator_constant_first"),
                 "right factor ratio")
    print("Proved both moving-product reductions, both end evaluations and exact right-factor identity.")


if __name__ == "__main__":
    check(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("factors.tsv"))
