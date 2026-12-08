"""Partial fractions at affine simple poles, with exact flint arithmetic."""
import json
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_seven_moving as moving

def affine(k,j=0):
    return k*moving.N+j

def affine_evaluator(poly):
    """Compile by powers of s, then evaluate on s=k*n+j by univariate Horner steps."""
    from flint import fmpz_poly
    entries=poly.to_dict()
    rows=[[0]*(int(poly.degrees()[0])+1) for _ in range(int(poly.degrees()[1])+1)]
    for (i,j),value in entries.items():
        rows[j][i]=value
    coefficients=[fmpz_poly(row) for row in rows]
    def at(k,j):
        argument=fmpz_poly([k*moving.CHECK_WIDTH+j] if moving.CHECK_WIDTH else [j,k])
        out=coefficients[-1]
        for c in reversed(coefficients[:-1]):
            out=out*argument+c
        return out
    return at


def residues(f):
    """Return each (k,j,coefficient) for the term coefficient/(s-k*n-j)."""
    if not f:
        return []
    if f.p.degrees()[1]>=f.q.degrees()[1]:
        raise ArithmeticError(f"nonzero polynomial part in rational function {f.degrees()}")
    if not f.q.degrees()[1]:
        return []
    numerator=affine_evaluator(f.p)
    derivative=affine_evaluator(f.q.derivative(1))
    def lift(poly):
        return moving.RING.from_dict({(i,0):v for i,v in enumerate(poly.coeffs()) if v})
    result=[]
    for slope,poles in moving.pole_orbits(f.q).items():
        for offset,mult in poles:
            if mult!=1:
                raise ArithmeticError(f"repeated pole at {slope}*n+{offset}, multiplicity {mult}")
            top=numerator(slope,offset)
            bottom=derivative(slope,offset)
            common=top.gcd(bottom)
            result.append((slope,offset,moving.Fraction(lift(top//common),lift(bottom//common))))
    if len(result)!=int(f.q.degrees()[1]):
        raise ArithmeticError("partial fractions missed poles")
    return result

def read_components(path):
    def decode(terms):
        return moving.RING.from_dict({(i,j):int(v) for i,j,v in terms})
    with open(path) as inp:
        return {key:moving.Fraction(decode(p),decode(q)) for key,(p,q) in json.load(inp).items()}
