"""Combine the moving certificates with all fixed Pfaffian residues and endpoints."""
from pathlib import Path
import sys
from functools import cache
from fractions import Fraction as Rational
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_seven_moving as moving
import seven_source_constants as fixed
import seven_bridge_source_edges as first_edges
from seven_final_edges import terminal_edges
from seven_fold_corrections import corrections
from seven_terminal_common import residues
from flint import fmpz_poly

def compose(data, source, *, reverse_inner_origin=False):
    sys.path.insert(0,str(source))
    from ratpoly import Rat
    n=moving.CHECK_WIDTH
    def from_field(a):
        if n:
            val=fixed.eval_q(a,n)
            return Rat(val)
        def poly(p):
            flat=[Rational(0)]*(max((i for (i,),_ in p.to_dict().items()),default=0)+1)
            for (i,),c in p.to_dict().items():
                flat[i]=Rational(int(c.numerator),int(c.denominator))
            from math import lcm
            den=lcm(*(c.denominator for c in flat))
            return Rat([int(c*den) for c in flat],den)
        return poly(a.numer)/poly(a.denom)
    def from_moving(a):
        def poly(p):
            d=p.to_dict()
            if any(j for (i,j) in d):
                raise ArithmeticError("free summation index in terminal coefficient")
            return fmpz_poly([d.get((i,0),0) for i in range(max((i for i,j in d), default=0)+1)])
        return Rat(poly(a.p),poly(a.q))
    @cache
    def expand(factors):
        v=fixed.M.one
        for sym,k,j in factors:
            v*=fixed.moment(k,j)[sym=="R"]
        return {key:from_field(c) for key,c in v.to_dict().items()}
    result={}
    def add(key,c):
        value=result.get(key,Rat())+c
        if value:
            result[key]=value
        elif key in result:
            del result[key]
    def include(factors,c):
        for key,a in expand(factors).items():
            add(key, a*c)
    for static in (fixed.coefficients(source),first_edges.coefficients(source/"seven-from-six.tsv")):
        for index,c in static.items():
            add(index,from_field(c))
    print("Fixed Pfaffian terms and source edges collected.",flush=True)
    b,edge=terminal_edges(data,moving.N,moving.S)
    if reverse_inner_origin:
        # Reverse just the lower end of the last inner Abel summation.
        origin = (("H", 2, 0),)
        matching = [c for c, factors in edge if factors == origin]
        if len(matching) != 1 or not matching[0]:
            raise ArithmeticError("expected exactly one nonzero inner lower endpoint")
        edge = [(-c if factors == origin else c, factors) for c, factors in edge]
    f=data["scalar"]-b
    neutral=[(f.at(moving.ZERO)/2,())]+[(c/2,(("H",-k,-j),)) for k,j,c in residues(f)]
    norm=from_moving(moving.Fraction(-4480*moving.N**4))
    blocks=[("End points",edge),("Reflections",corrections(data)),("Neutral",neutral)]
    for name,block in blocks:
        for c,factors in block:
            include(factors,from_moving(c)*norm)
        print(name,len(block),"terms;",len(result),"remaining monomials.",flush=True)
    return result

def verify(source):
    if moving.CHECK_WIDTH:
        raise ValueError("the all-width proof requires a symbolic width")
    from seven_moving_normalization import verify as check_normalization
    from seven_pole_domain import check_domain
    from verify_seven_fixed_domains import verify as check_fixed_domains
    from verify_seven_source_inputs import verify as check_source_weights
    from verify_seven_specializations import (
        Inventory, certificate_audit, negative_controls, precursor_audit,
    )

    check_source_weights(source)
    check_normalization(source)
    negative_controls(moving)
    inventory = Inventory(moving)
    precursor_audit(inventory, source, moving, fixed)
    check_fixed_domains(source)
    data = moving.certify(source / "seven-from-six.tsv")
    certificate_audit(inventory, data, moving)
    print(f"{len(inventory.rows)} intermediate denominator families checked.", flush=True)
    print("Regular fixed and lattice denominator families:", check_domain(data), flush=True)
    result = compose(data, source)
    if result:
        raise ArithmeticError(f"nonzero terminal polynomial with {len(result)} monomials")
    print("All coefficients of the complete source bridge vanish over Q(n).", flush=True)

    changed = compose(data, source, reverse_inner_origin=True)
    h2 = next(iter(fixed.gens[0].to_dict()))
    if set(changed) != {h2}:
        raise ArithmeticError("expected the reversed endpoint to leave a nonzero H(2n) term")
    print("Reversing the inner lower endpoint produces a nonzero H(2n) coefficient.", flush=True)


if __name__ == "__main__":
    verify(Path(__file__).resolve().parent)
