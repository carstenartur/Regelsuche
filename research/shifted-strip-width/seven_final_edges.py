"""Last Abel summation of the two H terms and the terminal reflected R term."""


def terminal_edges(data,n,s):
    """Return B_2+B_4 and boundary terms measured in (-32/9)*K.

    Each term is (rational coefficient, tuple of ('H'/'R',k,j)); k*n+j
    is the moment argument, all moments at reference width m=n-1.
    The inputs are the dictionary returned by the moving certificate and its
    ring generators n,s. A constant n allows exact specialized checks.
    """
    rat=type(data["sym_outer"])
    m=n-1
    zero=0*n
    b_last=rat(2*n-1,2)
    scalar=rat(0)
    terms=[]
    for h,sector in ((2,"inner"),(4,"outer")):
        t=h*n+s
        q,A=data["sym_"+sector],data["anti_"+sector]
        # Multiply by the ratio of b_s R(t) before evaluation. The apparent
        # poles of A(s+1) at the upper and lower boundaries can cancel.
        ratio=rat((s-n+1)*(t-n+1),(s+n)*(t+n))
        inc=rat(m,t*(t+1)*(t-m))
        B=ratio*A.at(s+1)*inc
        scalar+=B
        terms.extend([
            (b_last*(q+A).at(m),(("R",1,0),("H",h+1,-1))),
            (b_last*B.at(m),(("R",1,0),)),
            (-A.at(zero),(("H",h,0),)),
        ])
    q,A=data["hyper"],data["anti_hyper"]
    terms.extend([
        (b_last*(q+A).at(m),(("R",1,0),("R",3,-1))),
        (-A.at(zero),(("R",2,0),)),
    ])
    return scalar,terms
