"""Cross-check the bridge's boundary monomials from source moments and raw binomial sums."""
import sys
from pathlib import Path
from fractions import Fraction as Q
from functools import cache
from math import comb, factorial, prod
sys.path.insert(0,str(Path(__file__).resolve().parent))
import seven_bridge_source_edges as edge
from seven_source_constants import eval_q


@cache
def moment(width,t):
    m=width-1
    return sum(Q((2 if i else 1)*(-1)**i*comb(2*m,m-i),comb(2*m,m)*(t+i)) for i in range(width))


def reflection(width,t):
    return moment(width,t)-moment(width,-t)


def scale(height,width):
    return Q(factorial(height*width)*width**2,factorial(height)*factorial(width)**height)


def source_endpoint(height,width,s):
    A,B,C=edge.pole_coefficients(height,Q(s,width))
    u,v,w=2*width+s,4*width+s,2*width-s
    return A*(moment(width,u)+reflection(width,u))*moment(width,v)+B*moment(width,u)*moment(width,w)+C*moment(width,width)*moment(width,u)


def check(width,parts,axes):
    values=[moment(width,k*width) for k in range(2,7)]+[reflection(width,k*width) for k in range(1,7)]
    predicted=[sum(eval_q(c,width)*prod(v**i for v,i in zip(values,degrees)) for degrees,c in p.to_dict().items()) for p in parts]
    direct=0
    for height,c,j in axes:
        n=width+j;m=n-1
        factor=scale(height,n)*(comb(7*width,width) if height==6 else 1)*c
        value=-source_endpoint(height,n,0)
        for s in range(width,n):
            weight=Q(2*(-1)**s*comb(2*m,m-s),comb(2*m,m))
            value+=weight*source_endpoint(height,n,s)
        direct+=factor*value
    if direct/scale(7,width)!=predicted[0]:
        raise ArithmeticError(f"unreduced boundary mismatch at n={width}")
    for h,poly in zip([1,3],predicted[1:]):
        def coefficient(s):
            total=0
            for height,co,j in axes:
                n=width+j;k=h*n-s
                if k<0 or k>6*n:continue
                g=Q(3*n-k,n)*comb(6*n,k)*(-1)**(s%2)*comb(7*(n if height==7 else width),n if height==7 else width)
                if height==7:g*=Q((n-k)*(5*n-k),(-n-k)*(7*n-k))
                total+=co*g
            return total
        def product_at(s):
            u,v=2*width+s,(4*width+s if h==1 else 2*width-s)
            xu=moment(width,u)/reflection(width,u)
            xz=moment(width,v)/reflection(width,v)
            return (xu+int(h==1))*xz
        def primitive(s):
            return sum(coefficient(i) for i in range(-(6-h)*(width+3),s))
        true=Q(-32,9)*(primitive(width)*product_at(width)-primitive(0)*product_at(0))
        if true/scale(7,width)!=poly:
            raise ArithmeticError(f"Abel boundary mismatch at n={width}, h={h}")


def check_denominators(parts):
    """Certify each (univariate) endpoint coefficient is finite for every n >= 2."""
    from flint import fmpz_poly
    from math import lcm
    factors=set()
    for part in parts:
        for value in part.values():
            for poly,_ in value.denom.factor_list()[1]:
                entries=poly.to_dict()
                common=lcm(*(int(el.denominator) for el in entries.values()))
                dense=[0]*(int(poly.degree())+1)
                for (i,),coef in entries.items():
                    dense[int(i)]=int(common*coef)
                factors.add(tuple(dense))
    for coefficients in factors:
        shifted=fmpz_poly(list(coefficients))(fmpz_poly([2,1])).coeffs()
        if not shifted[0] or not (all(v>=0 for v in shifted) or all(v<=0 for v in shifted)):
            raise ArithmeticError(f"unexcluded boundary pole: {coefficients}")
    return len(factors)


if __name__=="__main__":
    path=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("seven-from-six.tsv")
    d,*p=edge.moving.read_bridge(path)
    parts=edge.components(path)
    print("Denominator factors with a certified constant sign for n >= 2:",check_denominators(parts))
    for n in (10,17,31):
        axes=[(7,int(d(n,0)),0),(7,int(d(n,0)),1)]+[(6,-int(v(n,0)),j) for j,v in enumerate(p)]
        check(n,parts,axes)
    print("All 9 exact normalized boundary comparisons passed; 13 fixed monomials.")
