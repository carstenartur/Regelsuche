"""Identify all twelve mixed rational coefficients directly from the two Pfaffian tables."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_seven_moving as moving
from seven_source_constants import read_tables

n,s=moving.N,moving.S
F=moving.Fraction


def powers(poly,y):
    result=F(0)
    for c in reversed(poly):result=result*y+c
    return result


def source_rows(rows,height,width):
    """Terms multiplying (H_u+R_u)H_v, H_u H_w, H_1 H_u, H_2 H_u."""
    y=F(s,width)
    nodes=(-3,-1,1,3,5) if height==6 else (-4,-3,-2,-1,1,2,3,4,5,6)
    den=F(1)
    for j in nodes:den*=y+j
    top=F(0);reflected=F(0);inside=F(0);linear=[F(0),F(0)]
    for a,b,c,d,p in rows:
        term=powers(p,y)/den
        if b and d:
            if (a,b,c,d)==(2,1,2,-1):inside+=term
            elif (a,b,c,d) in ((2,1,4,1),(4,1,2,1)):top+=term
            elif (a,b,c,d)==(4,1,-2,-1):reflected+=term
            else:raise ArithmeticError("unexpected mixed Pfaffian term")
        elif b or d:
            fixed, variable= ((a,(c,d)) if not b else (c,(a,b)))
            if variable!=(2,1) or fixed not in (1,2):raise ArithmeticError("unexpected linear Pfaffian term")
            linear[fixed-1]+=term
    # H(-u)=H(u)-R(u). Both coefficients of the outer product agree.
    if top+2*reflected:raise ArithmeticError("the coefficient of R(u)*H(v) differs from H(u)*H(v)")
    return top+reflected,inside,*linear


def transport(height,sign,j):
    """H' = ratio H + delta; R' = ratio R, independent of the normalized X shifts."""
    m=n-1;t=height*n+sign*s
    ratio=F(1);delta=F(0)
    for _ in range(j):
        rate=F(-(m+1)**2,t*t-(m+1)**2)
        ratio*=rate;delta=rate*delta+F(m+1,(2*m+1)*(t*t-(m+1)**2))
        m+=1
        for _ in range(height):
            rate=F(t-m,t+m+1)
            ratio*=rate;delta=rate*delta+F(m,t*(t+1)*(t+m+1))
            t+=1
    return ratio,delta


def verify(source_dir):
    seven,six=read_tables(source_dir)
    denominator,*p=moving.read_bridge(source_dir/'seven-from-six.tsv')
    terms=[(7,denominator,0),(7,denominator,1)]+[(6,-v,j) for j,v in enumerate(p)]
    raw={(h,j):source_rows(seven if h==7 else six,h,n+j) for h,_,j in terms}
    L1=(n-s)*(n+s)*(3*n+s)*(5*n+s)
    L3=(n-s)*(n+s)*(3*n-s)*(3*n+s)
    r=moving.rising
    def normalization(h,j):
        scale=F(r(h*n+1,h*j)*(n+j)**2, r(n+1,j)**h * n**2)
        bratio=F(r(n,j)**2,r(n+s,j)*r(n-s,j))
        return scale*bratio*F(-1 if h==7 else -7,2240*n**4)

    for h,L,index,right,sign in ((1,L1,0,4,1),(3,L3,1,2,-1)):
        actual,_=moving.mixed(terms,h)
        for (height,c,j),(jprime,g) in zip(terms,actual):
            A=raw[height,j][index]
            ru,_=transport(2,1,j);rz,_=transport(right,sign,j)
            target=normalization(height,j)*L*c*A*ru*rz
            if jprime!=j or target-g:
                raise ArithmeticError(f"mixed-source multiplier differs at {(height,j,h)}")

    du,rho=moving.moment_steps(2,1)
    for h,sign in ((2,1),(4,1),(2,-1)):
        ds,rs=moving.moment_steps(h,sign)
        for j in range(4):
            rate,delta=transport(h,sign,j)
            if rate-rs[j] or delta-rate*ds[j]:
                raise ArithmeticError(f"affine moment transport differs at {(h,sign,j)}")

    linear,scalar=moving.constant_to_moving(terms,du,rho)
    for height,c,j in terms:
        _,_,c1,c2=raw[height,j]
        rat=normalization(height,j)*c
        w=n+j
        ru,eta_u=transport(2,1,j);_,eta_f=transport(2,0,j)
        h1=F(1,w*(2*w-1))
        linear-=rat*(c1*h1+c2*eta_f)*ru
        scalar-=rat*c1*h1*eta_u
    if linear or scalar:raise ArithmeticError("constant-to-moving coefficients differ from raw tables")


if __name__=="__main__":
    path=Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).resolve().parent
    verify(path)
    print("All 12 mixed Pfaffian source multipliers, all X shifts, and the C1/C2 linear terms agree in Q(n,s).")
