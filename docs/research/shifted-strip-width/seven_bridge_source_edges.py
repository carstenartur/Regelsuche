"""Fixed edges of the two mixed products and C1 for the full seven-to-six identity.

Return coefficients in the common fixed H,R basis, after division by S_7(n).
All univariate coefficients are rational functions of the indeterminate n.
"""
from functools import cache
from math import factorial
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_seven_moving as moving
import seven_source_constants as fixed

x, M, qn = fixed.x, fixed.M, fixed.qn
ground = M.ground_new


def univariate(value):
    """Convert a specialized FLINT rational function to the fixed-moment field."""
    def convert(poly):
        entries = poly.to_dict()
        if any(j for _,j in entries):
            raise ArithmeticError("free summation index at the boundary")
        return qn.ring.from_dict({(int(i),):int(v) for (i,_),v in entries.items()})
    return qn(convert(value.p))/qn(convert(value.q))


@cache
def shifted_moment(k,j,offset):
    """H and R at width n+j and argument k(n+j)+offset."""
    h,r=fixed.transport(k,j)
    m=x+j-1
    t=k*(x+j)
    for _ in range(max(offset,0)):
        rate=(t-m)/(t+m+1)
        h=ground(rate)*h+ground(m/(t*(t+1)*(t+m+1)))
        r=ground(rate)*r
        t+=1
    for _ in range(max(-offset,0)):
        rate=(t+m)/(t-m-1)
        h=ground(rate)*h-ground(m/((t-1)*t*(t-m-1)))
        r=ground(rate)*r
        t-=1
    return h,r


def pole_coefficients(height,y):
    if height==7:
        a=2240*y*(y+2)*(y+4)/((y-2)*(y-1)*(y+1)*(y+3)*(y+5)*(y+6))
        b=-2240*y*(y-2)*(y+2)/((y-4)*(y-3)*(y-1)*(y+1)*(y+3)*(y+4))
        c=-420*y*(y+1)**2*(y+2)/((y-3)*(y-2)*(y-1)*(y+3)*(y+4)*(y+5))
    else:
        a=320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
        b=-320*y/((y-3)*(y-1)*(y+1)*(y+3))
        c=180*(y+1)**3/((y-3)*(y-1)*(y+1)*(y+3)*(y+5))
    return a,b,c


def original(height,j,i):
    """Endpoint of the unreduced A, B and C1 source at s=0 or s=n+i."""
    width=x+j
    h1=shifted_moment(1,j,0)[0]
    if i is None:
        y=qn.zero
        hu,ru=shifted_moment(2,j,0)
        hv=shifted_moment(4,j,0)[0]
        hw=hu
    else:
        y=(x+i)/width
        hu,ru=shifted_moment(3,j,i-j)
        hv=shifted_moment(5,j,i-j)[0]
        hw=shifted_moment(1,j,j-i)[0]
    a,b,c=pole_coefficients(height,y)
    return ground(a)*(hu+ru)*hv+ground(b)*hu*hw+ground(c)*h1*hu


def direct_edges(axes):
    """The origin has half weight, additional upper terms have full weight."""
    r1=fixed.moment(1)[1]
    result=M.zero
    for height,multiplier,j in axes:
        width=x+j
        scale=fixed.rising(height*x+1,height*j)*width**2/(x**2*fixed.rising(x+1,j)**height)
        scale*=1 if height==7 else 7
        contribution=-original(height,j,None)
        for i in range(j):
            weight=(-1)**(i+1)*fixed.rising(x,j)**2/(fixed.rising(2*x,j+i)*factorial(j-i-1))
            contribution+=ground(weight)*r1*original(height,j,i)
        result+=ground(multiplier*scale)*contribution
    return result


def summation_edges(terms,h):
    """Evaluate G(n)Q(n)-G(0)Q(0) from the first Abel step."""
    weights,gplus=moving.mixed(terms,h)
    primitive=gplus-sum((v for _,v in weights),moving.Fraction(0))
    left=univariate(primitive.at(moving.ZERO))
    right=univariate(primitive.at(moving.N))
    hu,ru=fixed.moment(2)
    hz=fixed.moment(4 if h==1 else 2)[0]
    hu1,ru1=fixed.moment(3)
    hz1=fixed.moment(5 if h==1 else 1)[0]
    r1=fixed.moment(1)[1]
    if h==1:
        hu+=ru
        hu1+=ru1
    left_value=ground((84 if h==1 else 140)*left)*hu*hz
    right_value=ground(-(105 if h==1 else 315)*x*right/8)*r1*hu1*hz1
    return ground(qn(-32)/9)*(right_value-left_value)


def components(bridge_path):
    d,*p=moving.read_bridge(Path(bridge_path))
    axes=[(7,d,0),(7,d,1)]+[(6,-v,j) for j,v in enumerate(p)]
    bare=[(h,univariate(moving.Fraction(c)),j) for h,c,j in axes]
    return (direct_edges(bare),summation_edges(axes,1),summation_edges(axes,3))


def coefficients(bridge_path):
    """Return all fixed A,B,C1 edges as exponent tuple -> rational function of n."""
    return sum(components(bridge_path),M.zero).to_dict()


if __name__=="__main__":
    path=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("seven-from-six.tsv")
    parts=components(path)
    print("Fixed endpoint monomials before collection:",[len(v) for v in parts])
    print("Combined fixed A, B and C1 boundary monomials:",len(sum(parts,M.zero)))
