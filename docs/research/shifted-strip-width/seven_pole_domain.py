"""Certify regularity of lattice sums and resulting fixed Cauchy moments."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_seven_moving as moving
from seven_final_edges import terminal_edges
from seven_terminal_common import read_components
from itertools import combinations
from math import gcd,prod
from flint import fmpz_poly


def no_root_after(poly,start):
    """One sign for all coefficients of poly(start+x), with nonzero constant."""
    shifted=poly.compose(moving.N + start,moving.ZERO)
    values=shifted.to_dict()
    return bool(values.get((0,0),0)) and (all(v>=0 for v in values.values()) or all(v<=0 for v in values.values()))


def split_denominator(q):
    """Match root lists at two widths, then prove the factorization by exact division."""
    def roots(width):
        ar=q.compose(moving.RING.constant(width),moving.S).to_dict()
        degree=int(q.degrees()[1])
        poly=fmpz_poly([ar.get((0,j),0) for j in range(degree+1)])
        if poly.degree()!=degree:raise ArithmeticError("degree drop in probe")
        out=[]
        for f,mul in poly.factor()[1]:
            if f.degree()!=1 or abs(f[1])!=1:
                raise ArithmeticError("nonlinear or nonintegral candidate pole")
            out.append((-int(f[0])//int(f[1]),int(mul)))
        return sorted(out)
    left,right=roots(503),roots(521)
    affine=[]
    if len(left)!=len(right):raise ArithmeticError("pole collision at a probe")
    for (a,e),(b,f) in zip(left,right):
        k,rem=divmod(b-a,18)
        if rem or e!=f:raise ArithmeticError("unaligned probe poles")
        affine.append((k,a-503*k,e))
    candidate=prod(((moving.S-k*moving.N-j)**e for k,j,e in affine),start=moving.ONE)
    pure,remainder=divmod(q,candidate)
    if remainder or pure.degrees()[1]:
        raise ArithmeticError("affine factors failed bivariate replay")
    terms=pure.to_dict()
    univariate=fmpz_poly([terms.get((i,0),0) for i in range(int(pure.degrees()[0])+1)])
    return affine,[f for f,_ in univariate.factor()[1]]


def lattice_regular(factored,start):
    """No denominator root for integer n>=start and 0<=s<=n-1."""
    poles,n_factors=factored
    constant_factors=[]
    for fac in n_factors:
        coeff=fac(fmpz_poly([start,1])).coeffs()
        if not coeff[0] or not (all(v>=0 for v in coeff) or all(v<=0 for v in coeff)):
            raise ArithmeticError(f"unexcluded constant denominator zero after {start}: {fac}")
        constant_factors.append(str(fac).replace("x","n"))
    affine=[]
    for k,j,_ in poles:
        if (k<=0 and start*k+j<0) or (k>=1 and (k-1)*start+j>=0):
            affine.append((k,j))
        else:
            raise ArithmeticError(f"pole at s={k}n+{j} not excluded from the summation domain")
    return constant_factors,affine


def moment_regular(k,j,start):
    """Both signs of a reflected Cauchy argument stay outside [-(n-1),n-1]."""
    if k<0:k,j=-k,-j
    if k<1 or (k-1)*start+j<0:
        raise ArithmeticError(f"potential Cauchy pole for argument {k}n+{j}")


def check_domain(data,start=257,inventory=None):
    n,s=moving.N,moving.S
    if n.degrees()[0]!=1:raise ArithmeticError("this check requires symbolic n")
    b,edges=terminal_edges(data,n,s)
    neutral=data["scalar"]-b
    fields=[*data.values(), b, neutral, *(coef for coef,_ in edges)]
    n_poles=set()
    s_poles=set()
    factors={id(f):split_denominator(f.q) for f in fields}
    for f in fields:
        constants,affines=lattice_regular(factors[id(f)],start)
        n_poles.update(constants)
        s_poles.update(affines)
    for name,height in (("raw_outer",4),("raw_inner",2),("psi",2),("neutral",0)):
        f=neutral if name=="neutral" else data[name]
        poles=[]
        for k,j,mult in factors[id(f)][0]:
            if mult!=1:raise ArithmeticError("a nonsimple Cauchy pole")
            poles.append((k,j))
            moment_regular(-k,-j,start)
            if height:moment_regular(height+k,j,start)
        # For a simple residue the unnormalized denominator is q'(k*n+j).
        # Its only new factors are pairwise differences of the affine poles.
        for (k,j),(v,w) in combinations(poles,2):
            distance=(k-v)*n+(j-w)
            if not no_root_after(distance,start):
                raise ArithmeticError(f"colliding affine Cauchy poles: {(k,j)} and {(v,w)}")
            if k!=v:
                common=gcd(k-v,j-w)*(1 if k>v else -1)
                n_poles.add(str(distance//common))
    for _,args in edges:
        for _,k,j in args:moment_regular(k,j,start)
    if inventory:
        with Path(inventory).open("w",encoding="utf-8") as handle:
            handle.write("family\tpolynomial_or_slope\toffset\n")
            for c in sorted(n_poles):
                handle.write(f"n\t{c}\t\n")
            for k,j in sorted(s_poles):
                handle.write(f"s=kn+j\t{k}\t{j}\n")
    return len(n_poles),len(s_poles)


if __name__=="__main__":
    data=read_components(sys.argv[1])
    print("Univariate and lattice-pole families certified regular for n>=257:",check_domain(data,inventory=sys.argv[2] if len(sys.argv)>2 else None))
