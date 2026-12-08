"""Fully symbolic terminal reduction over Q(n) using fast integer-polynomial arithmetic."""
from collections import Counter,defaultdict
from math import comb,prod,factorial
from functools import cache
import sympy as sy
from ratpoly import Rat,pol,x,one,zero
from verify_inner_sector import rational_coefficient

J=4

def regular(poly):
    """Exclude every real zero at or above the common specialization threshold."""
    shifted=poly(x+100)
    coefficients=shifted.coeffs()
    if not coefficients or not coefficients[0] or not (
            all(a>=0 for a in coefficients) or all(a<=0 for a in coefficients)):
        raise AssertionError("unverified denominator on widths >=100")
    return poly


def add(a,b):
    out=a.copy()+[zero]*max(0,len(b)-len(a))
    for i,v in enumerate(b):out[i]+=v
    return out

def times(a,b):
    out=[zero]*(len(a)+len(b)-1)
    for i,u in enumerate(a):
        for j,v in enumerate(b):
            if v and u:out[i+j]+=u*v
    return out

def linear(a,const,slope=1):
    out=[zero]*(len(a)+1)
    for i,v in enumerate(a):
        out[i]+=const*v
        out[i+1]+=v*slope
    return out

def val(a,z):
    v=zero
    for k in reversed(a):v=v*z+k
    return v

def value_pair(k):
    a,b=k;return a*x+b

def pows(n,k):return prod((n+i for i in range(k)),start=one)

def tocols(terms):
    out=[zero]*(1+max(j for i,j,c in terms))
    for i,j,c in terms:
        out[j]+=int(c)*x**i
    return out

@cache
def xsteps():
    n,s=sy.symbols('n s')
    m=n-1;t=2*n+s;rho=1;dx=0;result=[[zero]]
    E=prod(n+s+i for i in range(1,J+1))*prod(2*n+s+i for i in range(2*J+1))
    den=prod((n+i)**(2 if i+1<J else 1)*(2*n+2*i-1) for i in range(J))
    for j in range(J):
        dx=sy.cancel(dx-1/((m+1)*(2*m+1)*rho))
        rho=sy.cancel(-rho*(m+1)**2/(t*t-(m+1)**2));m+=1
        for k in range(2):
            dx=sy.cancel(dx+m/(t*(t+1)*(t-m)*rho))
            rho=sy.cancel(rho*(t-m)/(t+m+1));t+=1
        ab=sy.Poly(sy.cancel(dx*den*E),n,s)
        if any(not c.is_Integer for c in ab.coeffs()):
            raise ArithmeticError("nonintegral cleared argument-transport polynomial")
        result.append(tocols([(a,b,int(c)) for (a,b),c in ab.terms()]))
    return result,pol(list(map(int,reversed(sy.Poly(den,n).all_coeffs()))))

def certificate(rows):
    f,fac=rational_coefficient(); ps=tocols(f)
    masks=defaultdict(set)
    for j in range(J+1):
        for a,b,c in fac:
            if b:masks[a].add(a*j+c)
    iv={a:(min(v),max(v)) for a,v in masks.items()}
    D=prod((x+k)**4*(2*(x+k)-1)*(6*(x+k)-1) for k in range(J+1))
    A0=[(-1,-J+1)]+[(a,lo) for a,(lo,hi) in iv.items()]
    B0=[(3,3*J-1)]+[(a,hi) for a,(lo,hi) in iv.items()]
    A=[one];B=[one]
    for k in A0:A=linear(A,value_pair(k))
    for k in B0:B=linear(B,value_pair(k))
    cols=[];R=[]
    for j,row in enumerate(rows):
        nj=x+j
        top=(-1)**j*x**2*pows(6*x+1,6*j)
        bottom=nj**2*pows(x+1,j)**2*prod(a*nj+c for a,b,c in fac if not b)
        if D%bottom:raise ValueError("D")
        mul=top*(D//bottom)*pol(row)
        P=[v(nj) for v in ps]
        mask={(a,a*j+c) for a,b,c in fac if b}
        for a,(lo,hi) in iv.items():
            for c in range(lo,hi+1):
                if (a,c) not in mask:P=linear(P,a*x+c)
        for k in range(J-j):P=linear(P,nj+k,-1)
        for k in range(3*(J-j)):P=linear(P,3*nj+k)
        P=[v*mul for v in P];cols.append(P); R=add(R,P)
    length=len(R)-len(A)+1
    DZ=prod((d-4*x-94 for d in range(length+1)),start=one)
    Z=[zero]*(length+1);acc=one
    for d in range(length,-1,-1):
        image=times(A,[pol(comb(d,k)) for k in range(d+1)])
        for k,v in enumerate(B):image[d+k]-=v
        if image.pop()!=0:raise ValueError('image')
        pivot=image[-1]
        if pivot!=d-4*x-94:raise ValueError('unexpected pivot')
        lead=R.pop();acc*=pivot;Z[d]=lead*(DZ//acc)
        R=[a*pivot-b*lead for a,b in zip(R,image[:-1],strict=True)]
    if any(R):raise AssertionError('inner Gosper polynomial residual')
    common=DZ
    for k in Z:common=common.gcd(k)
    DZ=DZ//common;Z=[v//common for v in Z]
    print('symbolic Gosper proved',len(Z),'coeffs max',max(v.degree() for v in Z),'D',DZ.degree(),flush=True)
    regular(D); regular(DZ)
    return Z,DZ,cols,D,A0,B0,iv

def transport(nshift,k,d):
    """For H_(n-1+nshift)(kn+d) return const,H_k coeff,R_k coef of R."""
    m=x-1
    if k==1:
        t=x+nshift;off=nshift
        const=Rat(1,t*(2*t-1)); h=Rat(0);r=Rat((-1)**nshift*pows(x,nshift)**2,pows(2*x,2*nshift))
        m+=nshift
    else:
        t=k*x;off=0
        const=Rat(0);h=r=Rat(1)
        for j in range(nshift):
            den=t*t-(m+1)**2
            a=Rat(-(m+1)**2,den)
            const=const*a+Rat(m+1,(2*m+1)*den)
            h=h*a;r=r*a;m+=1
    while off<d:
        a=Rat(t-m,t+m+1)
        const=const*a+Rat(m,t*(t+1)*(t+m+1)); h=h*a;r=r*a;t+=1;off+=1
    while off>d:
        a=Rat(t+m,t-m-1)
        const=const*a-Rat(m,(t-1)*t*(t-m-1));h=h*a;r=r*a;t-=1;off-=1
    return const,h,r

def inner(rows):
    Z,DZ,cols,D,A0,B0,iv=certificate(rows)
    dx,dd=xsteps()
    N=[]
    for j,P in enumerate(cols):N=add(N,times(P,dx[j]))
    N=[v*DZ for v in N]
    shift=[sum((Z[k]*comb(k,i) for k in range(i,len(Z))),start=zero) for i in range(len(Z))]
    E=[(1,i) for i in range(1,J+1)]+[(2,i) for i in range(2*J+1)]
    other=E.copy()
    for k in [(2,0),(2,1),(1,1)]:other.remove(k)
    for k in A0+other:shift=linear(shift,value_pair(k))
    N=add(N,[-(x-1)*dd*v for v in shift])
    nden=regular(D*DZ*dd)
    den=[(1,0)]+[(-1,-i) for i in range(J)]+[(3,i) for i in range(3*J)]
    den += [(a,c) for a,(lo,hi) in iv.items() for c in range(lo,hi+1)]
    den+=E
    while N and not N[-1]:N.pop()
    print('terminal rational degree s',len(N)-1,'vs',len(den),'n',max(p.degree() for p in N),flush=True)
    if len(N)>len(den):raise ArithmeticError('polynomial part')
    counts=Counter(den)
    # Cancel denominator factors one by one, including every repeated pole.
    rem=[]
    for k,e in counts.items():
        c=value_pair(k)
        for j in range(e):
            q=[zero]*(len(N)-1); a=N[-1]
            for i in range(len(N)-2,-1,-1):
                q[i]=a;a=N[i]-c*a
            if a:
                rem.extend([k]*(e-j))
                break
            N=q
    if len(set(rem))!=len(rem):raise ArithmeticError("repeated terminal inner pole")
    print('remaining simple poles',len(rem),flush=True)
    ret=defaultdict(Rat);mc=cache(transport)
    for key in rem:
        k,d=key
        c=regular(value_pair(key))
        differences=[regular(value_pair(other)-c) for other in rem if other!=key]
        v=Rat(val(N,-c),nden*prod(differences,start=one))
        sk=k if k>0 else -k
        const,h,r=mc(0,sk,d if k>0 else -d)
        ret['1']+=v*(const+Rat(1,c))
        if sk>=2:ret['h'+str(sk)]+=v*h
        if k<0:ret['r'+str(sk)]-=v*r
    # Both regular boundary values and the finite extra indices of shifted sums.
    def baseedge(s0,top=False):
        ns=s0*x
        denex=[(a,c) for a,(lo,hi) in iv.items() for c in range(lo,hi+1)]
        b=B0.copy()
        if top: b.remove((-1,0));denex.remove((-1,0))
        rat=Rat(prod((ns+value_pair(k) for k in b),start=one)*val(Z,ns),
                D*DZ*prod((ns+value_pair(k) for k in denex),start=one))
        return rat
    ret['h2']-=baseedge(0)*Rat(2,x*pows(x,J)*pows(3*x,3*J))
    ret['r1h3']-=baseedge(1,True)*Rat(1,2*x*factorial(J-1)*pows(4*x,3*J))
    f,fac=rational_coefficient()
    ps=tocols(f)
    for j,row in enumerate(rows):
        nj=x+j
        sratio=Rat(pows(6*x+1,6*j)*nj**2,x**2*pows(x+1,j)**6)
        for d in range(j):
            ss=x+d
            b=Rat((-1)**(d+1)*pows(x,j)**2,factorial(j-1-d)*pows(2*x,j+d))
            fsharp=Rat(val([z(nj) for z in ps],ss),
                       (nj+ss)*prod(a*nj+k*ss+c for a,k,c in fac))
            mult=b*sratio*fsharp*Rat(pol(row))
            const,h,r=mc(j,3,2*j+d)
            ret['r1']+=mult*const;ret['r1h3']+=mult*h
    for v in ret.values(): regular(v.q)
    return {k:v for k,v in ret.items() if v}
