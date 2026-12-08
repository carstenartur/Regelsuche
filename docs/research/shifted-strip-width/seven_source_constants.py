"""Fixed parts of the seven-to-six identity, in the moment basis at the reference width."""
import csv
from fractions import Fraction
from functools import cache
from math import comb, factorial, prod
from pathlib import Path
import re
from sympy import QQ
from sympy.polys.fields import field
from sympy.polys.rings import ring

qns, n, s = field("n,s", QQ)
qn, x = field("n", QQ)
M, *gens = ring("H2,H3,H4,H5,H6,R1,R2,R3,R4,R5,R6", qn)
path = Path(__file__).resolve().parent


def rising(a, degree):
    return prod(a+i for i in range(degree))


def substitute(a, b):
    # Evaluate s at an affine expression in n while keeping n symbolic.
    a = qns(a)
    def replace(p):
        return sum((x**i * (b**j if j else 1) * qn(c) for (i,j), c in p.to_dict().items()), qn.zero)
    return replace(a.numer) / replace(a.denom)


def shift_s(a, offset):
    aa, bb = a.numer.compose(s.numer, s.numer + offset), a.denom.compose(s.numer, s.numer + offset)
    return qns(aa) / qns(bb)


def lc_s(a, degree):
    return sum((n**i * qns(c) for (i,j),c in a.numer.to_dict().items() if j == degree), qns.zero) / qns(a.denom)


def c2_data():
    a=(s-n-1)*(s-4*n-4)*(s+6*n)
    b=(s+3*n+3)*(s-4*n)*(s+6*n+6)
    cap=prod(s-4*n-i for i in range(5))*prod(s+6*n+i for i in range(7))
    den=(n+1)**2*rising(3*n,3)
    num=n**2*rising(7*n+1,7)
    p0=(s+n)*s*(s+2*n)*(n+1-s)*rising(3*n+s+1,3)*cap/((s-4*n)*(s+6*n))
    p1=(s+n+1)*s*(s+2*n+2)*cap/((s-4*n-4)*(s+6*n+6))
    residual=p0+p1*num/den
    z=qns.zero
    for degree in reversed(range(16)):
        image=a*(s+1)**degree-b*s**degree
        coeff=lc_s(residual,degree+2)/(degree-4*n-14)
        residual-=coeff*image
        z+=coeff*s**degree
    if residual:
        raise ArithmeticError("nonzero fixed moment telescoper residual")
    g=1680*n**2*b*z/((s-n)*(s+3*n)*(s+n)*(n+1-s)*rising(3*n+s+1,3)*cap)
    u=2*n+s
    gp=shift_s(g,1)*(-(n-1-s)*(u-(n-1)))/((n+s)*(u+n))

    def rho(t):
        return -n**2*(t-n+1)/rising(t+n,3)
    def eta(t):
        val=n/((2*n-1)*(t**2-n**2))
        for i in (0,1):
            t0=t+i
            val=(t0-n)/(t0+n+1)*val + n/(t0*(t0+1)*(t0+n+1))
        return val
    def c2(h,y):
        return 1680*h*h*y*(y+2*h)/((y-4*h)*(y-h)*(y+3*h)*(y+6*h))
    q1=rising(7*n+1,7)*c2(n+1,s)/((n+1)**5*(n**2-s**2))
    qf=q1*rho(2*n)*eta(u) -gp*(n-1)/(u*(u+1)*(u-n+1))
    q0=q1*eta(2*n)*eta(u)
    qu=q1*eta(2*n)*rho(u)
    return g,gp,qf,q0,qu,rho,eta,c2


@cache
def moment(k,j=0):
    """H_m(kn+j),R_m(kn+j) at representative n large enough for each shift."""
    if k < 0:
        h,r=moment(-k,-j)
        return h-r, -r
    if not 1<=k<=6 or (k==1 and j<0):
        raise ValueError(f"unhandled moment argument {k}n+{j}")
    rational=M.ground_new
    h=rational(1/(x*(2*x-1))) if k==1 else gens[k-2]
    r=gens[4+k]
    t=k*x
    for _ in range(max(j,0)):
        rate=(t-x+1)/(t+x)
        h=rational(rate)*h+rational((x-1)/(t*(t+1)*(t+x)))
        r=rational(rate)*r
        t+=1
    for _ in range(max(-j,0)):
        rate=(t+x-1)/(t-x)
        h=rational(rate)*h-rational((x-1)/((t-1)*t*(t-x)))
        r=rational(rate)*r
        t-=1
    return h,r


def half_sum(q):
    """Sum 2*b_s*q(s), s=0..n-1 as q(0) plus simple-pole fixed H moments."""
    if q.numer.degree(1)>=q.denom.degree(1):
        raise ArithmeticError("rational sum has a polynomial part")
    factors=q.denom.factor_list()[1]
    result=M.ground_new(substitute(q,qn.zero))
    seen=set()
    for poly, mult in factors:
        if not poly.degree(1):continue
        dic=poly.to_dict()
        if mult!=1 or set(dic)-{(1,0),(0,1),(0,0)}:
            raise ArithmeticError(f"non-simple affine pole {poly}, {mult}")
        scale=dic[0,1]
        k=dic.get((1,0),0)/scale
        j=dic.get((0,0),0)/scale
        if int(k)!=k or int(j)!=j:
            raise ArithmeticError("nonintegral moment argument")
        k,j=int(k),int(j)
        if (k,j) in seen:raise ArithmeticError("duplicate pole")
        seen.add((k,j))
        res=qns(q.numer)/qns(q.denom.diff(1))
        result+=M.ground_new(substitute(res,-k*x-j))*moment(k,j)[0]
    return result,seen


def fixed_part():
    g,gp,qf,q0,qu,rho,eta,c2=c2_data()
    c0,poles0=half_sum(q0); cf,polesf=half_sum(qf)
    if (len(poles0),len(polesf))!=(11,21):
        raise ArithmeticError("unexpected fixed-sector partial fractions")
    h2,_=moment(2);h3,_=moment(3);_,r1=moment(1)
    static=c0+cf*h2
    static-=M.ground_new(2*substitute(g,qn.zero))*h2*h2
    static+=M.ground_new((2*x-1)*(4*x-1)/(2*x)*substitute(gp,x-1))*r1*h2*h3
    # Extra upper term of width n+1 sits at s=n; 2*b(n,n)=-n*R_(n-1)(n)/2.
    scale_7=rising(7*n+1,7)/(n**2*(n+1)**5)
    upper=M.ground_new(substitute(-n*scale_7*c2(n+1,n)/2,qn.zero))*r1
    upper*=M.ground_new(substitute(rho(2*n),qn.zero))*h2+M.ground_new(substitute(eta(2*n),qn.zero))
    upper*=M.ground_new(substitute(rho(3*n),qn.zero))*h3+M.ground_new(substitute(eta(3*n),qn.zero))
    return static+upper,qu


def eval_q(c,v):
    # Fractions are easier to compare to the direct definition than binary approximations.
    def ev(p):
        return sum(Fraction(int(a.numerator),int(a.denominator))*v**i for (i,),a in p.to_dict().items())
    return ev(c.numer)/ev(c.denom)


def direct_check(residual,qu,width):
    N=width;m=N-1
    def hf(h,t):
        vals=[Fraction((2 if i else 1)*(-1)**i*comb(2*(h-1),h-1-i),comb(2*(h-1),h-1)) for i in range(h)]
        return sum(w/(t+i) for i,w in enumerate(vals))
    def rf(t):return hf(N,t)-hf(N,-t)
    values=[hf(N,k*N) for k in range(2,7)]+[rf(k*N) for k in range(1,7)]
    predicted=sum(eval_q(c,N)*prod(v**j for v,j in zip(values,degrees)) for degrees,c in residual.to_dict().items())
    def c2(y):return 1680*y*(y+2)/((y-4)*(y-1)*(y+3)*(y+6))
    def weight(h,k):return Fraction((1 if k==0 else 2)*(-1)**k*comb(2*h-2,h-1-k),comb(2*h-2,h-1))
    def scale(h):return Fraction(factorial(7*h)*h*h,factorial(7)*factorial(h)**7)
    def original(h):
        return sum(weight(h,k)*c2(Fraction(k,h))*hf(h,2*h)*hf(h,2*h+k) for k in range(h))
    prediction=predicted+sum(weight(N,i)*eval_q(substitute(qu,qn(i)),N)*hf(N,2*N+i) for i in range(N))
    expected=original(N)+scale(N+1)/scale(N)*original(N+1)
    if prediction!=expected:raise ArithmeticError(f"closed C2 contribution differs at n={N}")



def fixed_table(rows, height, shift):
    """Normalized genuinely static contribution, transported from n+shift to n."""
    nodes=(-3,-1,1,3,5) if height==6 else (-4,-3,-2,-1,1,2,3,4,5,6)
    result=M.zero
    for a,b,c,d,poly in rows:
        if b or d:continue
        terms=M.zero
        for h in nodes:
            value=sum(v*(-h)**i for i,v in enumerate(poly))
            den=prod(k-h for k in nodes if k!=h)
            terms+=M.ground_new((x+shift)*value/den)*transport(h,shift)[0]
        result+=terms*transport(a,shift)[0]*transport(c,shift)[0]
    return result


@cache
def transport(k, j):
    if k<0:
        h,r=transport(-k,j)
        return h-r,-r
    H,R=moment(k)
    scalar=M.ground_new
    if k==1:
        return scalar(1/((x+j)*(2*x+2*j-1))),scalar((-1)**j*rising(x,j)**2/rising(2*x,2*j))*R
    t=k*x
    m=x-1
    for _ in range(j):
        rate=-(m+1)**2/(t*t-(m+1)**2)
        H=scalar(rate)*H+scalar((m+1)/((2*m+1)*(t*t-(m+1)**2)))
        R=scalar(rate)*R;m+=1
        for _ in range(k):
            rate=(t-m)/(t+m+1)
            H=scalar(rate)*H+scalar(m/(t*(t+1)*(t+m+1)))
            R=scalar(rate)*R;t+=1
    return H,R


def read_tables(source_dir):
    with (source_dir/'seven-poles.tsv').open(encoding="utf-8") as inp:
        rows7=[(*map(int,(r["a"],r["b"],r["c"],r["d"])),tuple(map(int,r["numerator_constant_first"].split(",")))) for r in csv.DictReader(inp,delimiter="\t")]
    six_java=source_dir.parents[2]/"regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/sequence/LinearShiftedStripMoments.java"
    rows6=[]
    for f in re.findall(r"new Pole\(([ ,0-9-]+)\)",six_java.read_text(encoding="utf-8")):
        a,b,c,d,*co=map(int,f.split(","))
        rows6.append((a,b,c,d,co))
    if (len(rows7),len(rows6))!=(32,15):
        raise ArithmeticError("expected 32 and 15 Pfaffian residues")
    return rows7,rows6



def fixed_table_check(tables, width):
    """Check transport and integration against literal sums at every shifted width of the bridge."""
    def direct_h(h,t):
        return sum(Fraction((1 if i==0 else 2)*(-1)**i*comb(2*h-2,h-1-i),
                            comb(2*h-2,h-1)*(t+i)) for i in range(h))
    n0=width
    vals=[direct_h(n0,k*n0) for k in range(2,7)]
    vals += [direct_h(n0,k*n0)-direct_h(n0,-k*n0) for k in range(1,7)]
    for height, rows, shifts, nodes in ((7,tables[0],range(2),(-4,-3,-2,-1,1,2,3,4,5,6)),
                                      (6,tables[1],range(4),(-3,-1,1,3,5))):
        for j in shifts:
            h=n0+j
            rec=fixed_table(rows,height,j)
            computed=sum(eval_q(c,n0)*prod(v**i for v,i in zip(vals,powrs)) for powrs,c in rec.to_dict().items())
            direct=Fraction(0)
            for k in range(h):
                y=Fraction(k,h)
                c=Fraction((1 if k==0 else 2)*(-1)**k*comb(2*h-2,h-1-k),comb(2*h-2,h-1))
                denom=prod(y+z for z in nodes)
                for a,b,u,v,poly in rows:
                    if b or v:continue
                    direct+=c*sum(z*y**idx for idx,z in enumerate(poly))/denom*direct_h(h,a*h)*direct_h(h,u*h)
            if computed!=direct:
                raise ArithmeticError(f"static source terms differ at height {height}, width {h}")


def bridge_polynomials(source_dir):
    with (source_dir/'seven-from-six.tsv').open(encoding="utf-8") as handle:
        return [sum((int(c)*x**j for j,c in enumerate(row["coefficients_constant_first"].split(","))), qn.zero)
                for row in csv.DictReader(handle, delimiter="\t")]


def bridge_static(source_dir):
    rows7,rows6=read_tables(source_dir)
    D,*P=bridge_polynomials(source_dir)
    def scale(h,j):
        return rising(h*x+1,h*j)*(x+j)**2/(x*x*rising(x+1,j)**h)
    stat=M.ground_new(D)*fixed_table(rows7,7,0)
    stat+=M.ground_new(D*scale(7,1))*fixed_table(rows7,7,1)
    for j,c in enumerate(P):
        stat-=M.ground_new(7*c*scale(6,j))*fixed_table(rows6,6,j)
    return stat

def coefficients(source_dir):
    """Fixed table rows and the C2 endpoints, normalized to D*A7 - binom(7n,n)*sum(Pj*A6), divided by S7."""
    closed, _ = fixed_part()
    d = bridge_polynomials(source_dir)[0]
    return (bridge_static(source_dir) + M.ground_new(d)*closed).to_dict()


if __name__=="__main__":
    part,qu=fixed_part()
    for v in (13,24,31):direct_check(part,qu,v)
    import sys
    if len(sys.argv)>1 or (path/'seven-from-six.tsv').exists():
        source_dir=Path(sys.argv[1]) if len(sys.argv)>1 else path
        fixed_table_check(read_tables(source_dir),13)
        static=bridge_static(source_dir)
        print("Static Pfaffian rows from both heights transported into",len(static),"fixed monomials of the bridge.")
    print("C2 contribution at the two widths reduced to",len(part),"fixed moment monomials and one known H(2n+s) coefficient.")
