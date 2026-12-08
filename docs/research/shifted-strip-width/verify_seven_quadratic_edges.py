"""Express all fixed endpoint terms from the two quadratic sectors in fixed H,R moments."""
from functools import cache
from math import prod
from fractions import Fraction
from pathlib import Path
import sys
import sympy as sy
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_seven_quadratic as quadratic

x=sy.Symbol('n', positive=True, integer=True)


def inverted_factorial_shift(t,d):
    """t!/(t+d)!, with zeros for a negative final factorial on the integer lattice."""
    if d < 0:
        return prod(t-i for i in range(-d))
    return sy.S.One/sy.prod(t+i for i in range(1,d+1))


class Endpoint:
    """Ratios to V(n,6n,k), at an endpoint k proportional to n."""
    def __init__(self,k):
        self.k=k

    @cache
    def V(self,da,j,i,reflected=False):
        if reflected:
            return (-1)**j*self.V(da,j,j-i)
        return sy.factor((-1)**abs(i) * sy.rf(7*x+1,da+j)/sy.rf(x+1,da)
                         *inverted_factorial_shift(self.k,i)
                         *inverted_factorial_shift(6*x-self.k,j-i))

    def W(self,da,j,i,reflected=False):
        k=6*x-self.k if reflected else self.k
        return (x+da)*self.V(da,j,i,reflected)/(x+da+k+i)

    def W_certificate(self,r,h,reflected=False):
        ans=self.W(1,0,r,reflected)-self.V(0,0,r,reflected)
        ans+=sum((x+1)*self.V(1,j,r,reflected)/(6*x+j+1) for j in range(6))
        return ans+sum(self.W(1,6,r+i,reflected) for i in range(1,h+1))

    def P(self,da,i):
        b=6*(x+da)
        k=self.k+i
        return (3*(b-k)/b-6*k*(b-k)/(b*(b-1)))*self.V(da,6*da,i)

    def D(self,h,r):
        return sy.factor(self.P(1,r+h)-self.P(0,r)
                         -6*self.W_certificate(r,h)-6*self.W_certificate(-r-1,6-h,True))

    def shifted_F(self,h):
        # Reflection inside F_(n+1) uses its own b'=6n+6.
        return sy.factor((3*(x+1)-self.k-h)*self.V(1,6,h)/(x+1)
                         -6*self.W(1,6,h)+6*self.W(1,6,6-h,True))


def moment_increment(t,shift):
    # First move the argument, then the width. This keeps t=n away from an intermediate pole.
    m=x-1
    ratio=1
    delta=0
    for j in range(shift):
        u=t+j
        delta+=ratio*m/(u*(u+1)*(u-m))
        ratio=ratio*(u+m+1)/(u-m)
    return sy.factor(delta-ratio/(x*(2*x-1)))


@cache
def coefficients(h):
    left=Endpoint(h*x)
    right=Endpoint((h-1)*x)
    start=(84 if h==1 else 140)*sy.Rational(16,9)*(left.D(h,0)+left.D(h,-1))
    # B_h(n,n)/(S7 R(3n)R(z)) = -n R_1 * (105 or 315)/8.
    end=-(105 if h==1 else 315)*x/8
    fixed=end*(-sy.Rational(32,9))*right.D(h,0)
    shifted=end*sy.Rational(32,9)*right.shifted_F(h)
    return tuple(map(sy.factor,(start,fixed,shifted,moment_increment(3*x,2),
                                moment_increment((5 if h==1 else 1)*x,4 if h==1 else 2))))


def edge_polynomial():
    """Normalized endpoints in Q(n)[H2,H3,H4,H5,H6,R1,...,R6]."""
    H2,H3,H4,H5,R1=sy.symbols("H2 H3 H4 H5 R1")
    out=0
    for h,right_zero,right_end in ((1,H4,H5),(3,H2,sy.S.One/(x*(2*x-1)))):
        a,b,c,d,e=coefficients(h)
        out+=a*H2*right_zero+R1*(b*H3*right_end+c*(H3+d)*(right_end+e))
    return sy.Poly(out,H2,H3,H4,H5,R1).as_dict()


def no_positive_pole(value):
    coefficients=sy.Poly(sy.denom(value),x).shift(2).all_coeffs()
    quadratic.require(coefficients[-1]!=0 and (all(c>=0 for c in coefficients) or
                      all(c<=0 for c in coefficients)), "positive pole not ruled out")


def main():
    from math import factorial
    for h in (1,3):
        data=coefficients(h)
        for v in data:
            no_positive_pole(v)
        for width in range(2,20):
            def H(k):
                m=width-1;t=k*width
                return quadratic.transformed_moment(width,t)*R(k)
            def R(k):
                m=width-1;t=k*width
                return Fraction(2*(-1)**m*factorial(m)**2*factorial(t-m-1),factorial(t+m))
            start,fixed,shift,d1,d2=[Fraction(v.subs(x,width)) for v in data]
            z=5 if h==1 else 1
            lhs=start*H(2)*H(4 if h==1 else 2)+R(1)*(fixed*H(3)*H(z)+shift*(H(3)+d1)*(H(z)+d2))
            S=Fraction(factorial(7*width)*width**2,factorial(7)*factorial(width)**7)
            g=lambda s:quadratic.G(width,s,h)
            rhs=(quadratic.reduced_weight(width+1,width,h)*quadratic.pair(width+1,width,h)
                 +g(width)*quadratic.pair(width,width,h)-(g(0)+g(1))*quadratic.pair(width,0,h)/2)/S
            quadratic.require(lhs==rhs,f'fixed edge mismatch at {width=},{h=}')
        print(f'h={h}: fixed endpoint coefficients with numerator/denominator degrees',
              [(sy.degree(sy.numer(v),x),sy.degree(sy.denom(v),x)) for v in data])
    monomials=edge_polynomial()
    expected={(0,0,0,0,1),(0,0,0,1,1),(0,1,0,0,1),(0,1,0,1,1),(1,0,1,0,0),(2,0,0,0,0)}
    quadratic.require(monomials.keys()==expected, "unexpected combined boundary support")
    print("Six fixed monomials; both endpoint polynomials matched direct edge contributions at 36 sites.")

if __name__=="__main__":
    main()
