"""Exact terminal coefficients of the complete outer residual over Q(n)."""
from pathlib import Path
from math import prod
import sys
from ratpoly import Rat,pol,x
here=Path(__file__).resolve().parent
doc=here
sys.path.insert(0,str(doc))
from verify_outer_sector import read_operator, source_columns, gosper_image
J=4
def horner(c,z):
    t=0
    for a in reversed(c): t=t*z+a
    return t
def run(start,count):
    return prod((start+i for i in range(count)),start=pol(1))

def make_certificate(op):
    columns=source_columns(x,op)
    rem=[Rat(0) for _ in range(38)]
    for col in columns:
        for i,v in enumerate(col):rem[i]+=v
    Z=[Rat(0)]*36
    for d in range(35,-1,-1):
        image=gosper_image(x,d)
        Z[d]=rem.pop()/image[-1]
        rem=[a-Z[d]*b for a,b in zip(rem,image[:-1])]
    if any(rem):raise ArithmeticError("outer Q(n) polynomial residual")
    return columns,Z

def d_quotients(s):
    # Each value equals L(s) times R_m(t)*(X_(m+j)(t+4j)-X_m(t)),
    # L(s)=(3n+s+1)_12 (4n+s)_17, after exact factor cancellation at all poles.
    t=4*x+s;m=x-1
    d=Rat(0)
    ds=[d]
    for k in range(J):
        tail3=run(t-m+3*k,3*J-3*k)
        p=(-1)**k*run(t+m+1,5*k)
        q=run(m+1,k)**2*(m+k+1)*(2*m+2*k+1)
        d-=Rat(p*tail3*run(t,4*J+1),q)
        for e in range(4):
            h=4*k+e
            tail3=run(t-m+3*k+e,3*J-3*k-e)
            tail4=run(t,h)*run(t+h+2,4*J-1-h)
            p=(-1)**(k+1)*(m+k+1)*run(t+m+1,5*k+e+1)
            q=run(m+1,k+1)**2
            d+=Rat(p*tail3*tail4,q)
        ds.append(d)
    return ds

def fixed_base(k,d):
    M=x+J-1;m=x-1;t=k*x
    if k==1:
        t=M+1
        constant,coefficient=Rat(1,t*(2*M+1)),Rat(0)
        steps=d-J
    else:
        constant,coefficient=Rat(0),Rat(1)
        for j in range(J):
            den=t*t-(m+j+1)**2
            scale=Rat(-(m+j+1)**2,den)
            constant=constant*scale+Rat(m+j+1,(2*(m+j)+1)*den)
            coefficient*=scale
        steps=d
    for i in range(steps):
        scale=Rat(t-M,M+t+1)
        constant=constant*scale+Rat(M,t*(t+1)*(M+t+1))
        coefficient*=scale
        t+=1
    return constant,coefficient

def outer(op):
    cols,Z=make_certificate(op)
    offsets=[(1,[4,5]),(2,range(10)),(3,range(13)),(4,range(17)),(5,range(21))]
    knots=[(k,d) for k,ds in offsets for d in ds]
    poles=[k*x+d for k,d in knots]
    def numerator(s):
        t=4*x+s;m=x-1
        N=sum(horner(col,s)*d for col,d in zip(cols,d_quotients(s)))
        I=m*run(t-m+1,3*J-1)*run(t+2,4*J-1)
        A=(s-x-J+1)*(s+3*x)*(s+2*x)
        return N-horner(Z,s+1)*I*A
    q0=numerator(pol(0))/prod(poles,start=pol(1))
    qlinear=-Z[35]*(x-1)
    M=x+J-1
    out=[Rat(0)]*6
    out[0]=(q0-qlinear*Rat(M,2*M-1))/2
    for i,((k,d),a) in enumerate(zip(knots,poles)):
        q=numerator(-a)/prod((b-a for idx,b in enumerate(poles) if idx!=i),start=pol(1))
        h,c=fixed_base(k,d)
        out[0]+=q*h/2
        out[k]+=q*c/2
    V0=3*x*(x+J)*(x+J+1)*run(5*x,5*J+1)*run(2*x,2*J+2)
    B0=(5*x+5*J)*(x+J+1)*(2*x+2*J+1)
    out[4]-=Z[0]*Rat(B0,V0)
    D=x*(x-1)*prod((6*x+6*i-1 for i in range(J+1)),start=pol(1))*run(x+1,J)**2
    scale=Rat(320*x*(x-1),(6*x-1)*run(x+1,J-1)**2*D)
    return [a*scale for a in out]
