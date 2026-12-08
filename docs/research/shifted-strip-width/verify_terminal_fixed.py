"""Transport the exact fixed part to width n and apply the complete operator in Q(n)."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
from fixed_source import ROWS, coefficient_rows
from ratpoly import Rat,pol,x
from outer_generic import doc,here,run,horner,outer,read_operator
zero=(0,)*9

def plus(a,b):
    c=a.copy()
    for k,v in b.items():
        w=c.get(k,Rat(0))+v
        if w:c[k]=w
        else:c.pop(k,None)
    return c

def times(a,b):
    c={}
    for am,av in a.items():
        for bm,bv in b.items():
            k=tuple(x+y for x,y in zip(am,bm))
            c[k]=c.get(k,Rat(0))+av*bv
    return {k:q for k,q in c.items() if q}

def var(i):
    k=list(zero);k[i]=1
    return tuple(k)

def values(j):
    n=x;m=x-1
    basis={}
    for k in range(1,6):
        t=k*n
        if k==1:
            t=n+j
            c0=Rat(1,t*(2*t-1)); hc=Rat(0)
            rc=Rat((-1)**j*run(n,j)**2,run(2*n,2*j))
        else:
            c0=Rat(0);hc=rc=Rat(1)
            for a in range(j):
                z=t*t-(m+a+1)**2
                a0=Rat(-(m+a+1)**2,z)
                c0=c0*a0+Rat(m+a+1,(2*m+2*a+1)*z);hc*=a0;rc*=a0
            for _ in range(k*j):
                a0=Rat(t-m-j,t+m+j+1)
                c0=c0*a0+Rat(m+j,t*(t+1)*(t+m+j+1));hc*=a0;rc*=a0;t+=1
        if k>=2:basis[k-2]={zero:c0,var(k-2):hc}
        basis[k+3]={var(k+3):rc}
    return basis

def static(operator,rows):
    fixed={}
    for j,p in enumerate(operator):
        b=values(j)
        scale=Rat(run(6*x+1,6*j)*(x+j)**2,x*x*run(x+1,j)**6)*horner(p,x)
        for exp,num,den in rows:
            term={zero:Rat(horner(num,x+j),horner(den,x+j))*scale}
            for i,e in enumerate(exp):
                for a in range(e):term=times(term,b[i])
            fixed=plus(fixed,term)
    return fixed

def check_source_split(rows):
    from fractions import Fraction as Q
    from math import comb, factorial, prod
    from verify_outer_boundary import H, R, direct_outer
    from verify_inner_sector import rational_coefficient

    numerator, denominator = rational_coefficient()
    for n in (5,17):
        m=n-1
        scale=Q(factorial(6*n)*n*n,720*factorial(n)**6)
        basis=tuple(H(m,k*n) for k in range(2,6))+tuple(R(m,k*n) for k in range(1,6))
        fixed=sum(Q(horner(top,n),horner(bottom,n))*prod(v**e for v,e in zip(basis,exp))
                  for exp,top,bottom in rows)
        inner=source=Q(0)
        for s in range(n):
            weight=Q((-1)**s*comb(2*m,m-s),comb(2*m,m))
            phi=Q(sum(c*n**i*s**j for i,j,c in numerator),prod(a*n+b*s+c for a,b,c in denominator))
            inner+=2*weight*phi*H(m,2*n+s)/(n+s)
            y=Q(s,n)
            common=prod(y+h for h in (-3,-1,1,3,5))
            source+=(2-int(s==0))*weight*sum(horner(co,y)*H(m,a*n+b*s)*H(m,c*n+d*s)/common
                                              for a,b,c,d,*co in ROWS)
        if source!=fixed+inner+direct_outer(n)/scale:
            raise AssertionError(f"source split or boundary disagrees at n={n}")


def static_outer(operator):
    rows=coefficient_rows()
    check_source_split(rows)
    fixed=static(operator,rows)
    coefficients=outer(operator)
    return plus(fixed,{zero:coefficients[0], **{var(i):c for i,c in enumerate(coefficients[2:])}})


if __name__=="__main__":
    operator=read_operator(doc/"operators.tsv")
    residual=static_outer(operator)
    print(f"Constructed {len(residual)} nonzero fixed and outer residual coefficients in Q(n).")
