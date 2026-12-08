"""Exact univariate rational functions backed by FLINT."""
from flint import fmpz_poly, fmpz

def pol(v):
    return v if isinstance(v,fmpz_poly) else fmpz_poly(v if isinstance(v,list) else [v])

x=pol([0,1])
one=pol(1)
zero=pol(0)

class Rat:
    __slots__=('p','q')
    def __init__(self,p=0,q=1):
        if isinstance(p,Rat) and q==1: self.p,self.q=p.p,p.q;return
        if hasattr(p,'numerator') and not isinstance(p,(int,fmpz_poly,fmpz)):
            p,q=p.numerator,pol(q)*p.denominator
        p,q=pol(p),pol(q)
        if q.is_zero():raise ZeroDivisionError
        if p.is_zero():self.p,self.q=zero,one;return
        g=p.gcd(q)
        if q.leading_coefficient()<0: g=-g
        self.p,self.q=p//g,q//g
    def __add__(self,other):
        o=other if isinstance(other,Rat) else Rat(other)
        return Rat(self.p*o.q+o.p*self.q,self.q*o.q)
    __radd__=__add__
    def __sub__(self,o):return self+-Rat(o)
    def __rsub__(self,o):return -self+o
    def __neg__(self):return Rat(-self.p,self.q)
    def __mul__(self,other):
        o=other if isinstance(other,Rat) else Rat(other)
        return Rat(self.p*o.p,self.q*o.q)
    __rmul__=__mul__
    def __truediv__(self,o):
        o=Rat(o);return Rat(self.p*o.q,self.q*o.p)
    def __rtruediv__(self,o):return Rat(o)/self
    def __pow__(self,e):
        if e<0:return Rat(self.q**(-e),self.p**(-e))
        return Rat(self.p**e,self.q**e)
    def __eq__(self,o):
        o=Rat(o);return self.p==o.p and self.q==o.q
    def __bool__(self):return not self.p.is_zero()
    def __call__(self,v):return self.p(v)/self.q(v)
    def __repr__(self):return f"Rat({self.p}, {self.q})"
