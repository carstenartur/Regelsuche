"""Fixed Cauchy products from the two reflections and the bilateral fold."""
from pathlib import Path
import sys
sys.path.insert(0, str(Path(__file__).resolve().parent))
import verify_seven_moving as moving
from seven_terminal_common import affine, residues


def reflection(q, symmetric, height):
    """sum b_s (q(s) - symmetric(s)) H(height*n+s), for s from 0 to n-1."""
    terms = [((q.at(moving.ZERO) - symmetric.at(moving.ZERO))/2, (("H",height,0),))]
    for k,j,c in residues(q):
        terms.append((c/4, (("H",-k,-j), ("H",height+k,j))))
    return terms


def bilateral(psi):
    """Correction for changing the sum with H(2*n-s) to one with H(2*n+s)."""
    terms = [(psi.at(moving.ZERO), (("H",2,0),)),
             (-psi.at(affine(-2,0))/2, (("R",2,0),))]
    for k,j,c in residues(psi):
        terms.append((c/2, (("R",-k,-j), ("H",2+k,j))))
    return terms


def corrections(data):
    """Coefficients in the moving-sector normalization, before multiplication by -4480*n^4."""
    return (reflection(data["raw_outer"],data["sym_outer"],4)
            + reflection(data["raw_inner"],data["sym_inner"],2)
            + bilateral(data["psi"]))


def check_finite(data, n):
    """Check all three fixed corrections independently against the original finite sums."""
    from math import comb, prod
    from functools import cache
    from flint import fmpq
    if moving.CHECK_WIDTH != n:
        raise ValueError("the coefficient check needs a specialization at the same width")

    @cache
    def b(s):
        return fmpq((-1)**abs(s) * comb(2*n-2,n-1-abs(s)), comb(2*n-2,n-1))

    @cache
    def hr(name,t):
        if name=="R":
            return hr("H",t)-hr("H",-t)
        return sum((1 if j==0 else 2)*b(j)/(t+j) for j in range(n))

    def at(f,s):
        return fmpq(f.p(n,s),f.q(n,s))

    def val(terms):
        return sum(at(c,0)*prod(hr(name,k*n+j) for name,k,j in factors) for c,factors in terms)

    for name,height in (("outer",4),("inner",2)):
        q=data["raw_"+name]
        symmetric=data["sym_"+name]
        literal=sum(b(j)*(at(q,j)-at(symmetric,j))*hr("H",height*n+j) for j in range(n))
        if literal!=val(reflection(q,symmetric,height)):
            raise ArithmeticError(f"unilateral reflection failed for {name} at width {n}")

    psi=data["psi"]
    literal=sum(b(j)*(at(psi,-j)*hr("H",2*n-j) + at(psi,j)*hr("H",2*n+j)
                      - at(psi,-2*n-j)*hr("R",2*n+j)) for j in range(n))
    if literal!=val(bilateral(psi)):
        raise ArithmeticError(f"bilateral reflection failed at width {n}")
