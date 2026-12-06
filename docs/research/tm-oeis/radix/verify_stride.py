"""Independently check the polynomial identity, total divisor and the emitted native transition."""
from math import comb
import re


if not __debug__:
    raise RuntimeError("Certificate verification requires Python assertions to be enabled")


def differences(values):
    return [b-a for a,b in zip(values,values[1:])]


def check_certificate(cert, original):
    stride, w, seeds = cert['stride'], cert['weights'], cert['initial']
    order = len(w)
    # Bind both the nonlinear update and its starting conditions to the pinned original entry.
    assertion = "a(n) = (a(n-2) + a(n-1) * a(n-3)) / a(n-4), a(0) = a(1) = a(2) = a(3) = 1."
    assert any(row.startswith('%N ') and row.endswith(assertion) for row in original.splitlines())
    monomials = [tuple(k) for k in cert['monomials']]
    assert len(set(monomials)) == len(monomials) == len(cert['factors'])
    eq = dict(zip(monomials, cert['factors'], strict=True))
    source = {(0,4):1, (-2,2):-1, (1,3):-1}
    assert set(eq)==set(source) and all(eq[k]==eq[(0,4)]*v for k,v in source.items()) and eq[(0,4)]!=0
    assert seeds[:4]==[1]*4 and len(seeds)==stride*order
    # The shift expressed on (u,Du,...). Prove invariant nonnegativity of its whole matrix.
    last = []
    for j in range(order):
        column = [comb(i,j) if i >= j else 0 for i in range(order)]
        shifted = column[1:] + [sum(x*y for x,y in zip(w,column))]
        while len(shifted)>1: shifted=differences(shifted)
        last.append(shifted[0])
    assert last==cert['lastRow'] and min(last)>=0
    for r in range(stride):
        delta = seeds[r::stride]
        assert delta[0]>0
        while len(delta)>1:
            delta=differences(delta)
            assert delta[0]>=0
    linear_dimension=max(len(seeds),5)
    lifted=1+linear_dimension+linear_dimension*(linear_dimension+1)//2
    end=linear_dimension-1+lifted
    assert cert['dimension']==linear_dimension and cert['checked']==end-4
    sequence=seeds[:]
    for n in range(len(seeds),end):
        sequence.append(sum(c*sequence[n-len(seeds)+j*stride] for j,c in enumerate(w)))
    assert all(sequence[n]*sequence[n-4]==sequence[n-2]+sequence[n-1]*sequence[n-3] for n in range(4,end))
    return dict(linear_dimension=linear_dimension,lifted_dimension=lifted,residual_indices=[4,end-1],
                last_newton_row=last, source_definition=assertion)


def verify_program(program, cert):
    lines=program.strip().splitlines()
    stride=cert['stride'];weights=cert['weights'];order=len(weights)
    assert lines[:4]==['#offset 0','mov $2,$0',f'mod $2,{stride}',f'div $0,{stride}']
    begin=lines.index('lpb $0'); end=lines.index('lpe')
    assert lines[begin+1]=='sub $0,1' and lines[end+1:]==['mov $0,$5']
    # For each residue the entire setup is independent of the quotient.
    for r in range(stride):
        regs={2:r}
        for row in lines[4:begin]:
            op,d,s=parse(row)
            assert d>=1 and s!='$0'
            val=regs.get(int(s[1:]),0) if s.startswith('$') else int(s)
            old=regs.get(d,0)
            regs[d]={'mov':val,'add':old+val,'mul':old*val,'equ':int(old==val)}[op]
        assert [regs.get(5+j,0) for j in range(order)]==cert['initial'][r::stride]
    # Affine forms in the incoming window. Reading any unspecified scratch register fails.
    unit=lambda j:[int(i==j) for i in range(order+1)]
    regs={5+j:unit(j+1) for j in range(order)}
    for row in lines[begin+2:end]:
        op,d,s=parse(row)
        assert d>0 and s!='$0'
        if s.startswith('$'): value=regs[int(s[1:])]
        else: value=[int(s)]+[0]*order
        if op=='mov': regs[d]=value
        elif op in ('add','sub'):
            regs[d]=[x+y if op=='add' else x-y for x,y in zip(regs[d],value)]
        elif op=='mul':
            assert not any(value[1:])
            regs[d]=[x*value[0] for x in regs[d]]
        else: raise ValueError(row)
    assert [regs[5+j] for j in range(order)]==[unit(j+2) for j in range(order-1)]+[[0]+weights]


def parse(row):
    found=re.fullmatch(r'([a-z]+) \$([0-9]+),(\$?[0-9]+|-?[0-9]+)',row)
    if found is None: raise ValueError(row)
    return found[1],int(found[2]),found[3]
