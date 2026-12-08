"""Audit the domains of the intermediate seven-to-six certificates over Z[n,s]."""
import argparse
import csv
import sys
from functools import reduce
from math import gcd, lcm, prod
from pathlib import Path

from flint import fmpz_poly

START = 16
PROBE = 1009


def constant_sign(poly):
    shifted = list(poly(fmpz_poly([START, 1])))
    return shifted and shifted[0] and (min(shifted) >= 0 or max(shifted) <= 0)


def factor_denominator(q, moving):
    """Use n=1009 to propose linear factors, then divide the symbolic denominator."""
    n, s = moving.N, moving.S
    spec = q.compose(moving.RING.constant(PROBE), s)
    terms = spec.to_dict()
    coeff = [terms.get((0, i), 0) for i in range(int(q.degrees()[1]) + 1)]
    univariate = fmpz_poly(coeff)
    if univariate.degree() != q.degrees()[1]:
        raise ArithmeticError('degree dropped at probe width')
    poles = []
    for factor, multiplicity in univariate.factor()[1]:
        if factor.degree() != 1 or abs(factor[1]) != 1:
            raise ArithmeticError(f'unhandled specialized denominator factor {factor}')
        root = -int(factor[0]) // int(factor[1])
        k = (root + PROBE // 2) // PROBE
        j = root - k * PROBE
        poles.append((k, j, int(multiplicity)))
    affine_product = prod(((s-k*n-j)**m for k, j, m in poles), start=moving.ONE)
    pure, remainder = divmod(q, affine_product)
    if remainder or pure.degrees()[1]:
        raise ArithmeticError('proposed affine factors failed exact bivariate division')
    terms = pure.to_dict()
    pure = fmpz_poly([terms.get((i, 0), 0) for i in range(int(pure.degrees()[0])+1)])
    pure_factors = []
    for factor, m in pure.factor()[1]:
        if not constant_sign(factor):
            raise ArithmeticError(f'potential specialization pole for n >= {START}: {factor}')
        pure_factors.append((tuple(map(int, factor)), int(m)))
    return sorted(poles), sorted(pure_factors)


def excludes_zero(slope, offset):
    return (slope >= 0 and slope*START + offset > 0) or (slope <= 0 and slope*START + offset < 0)


def outside(k, j):
    """Exclude k*n+j from the integer interval [0,n-1] for every n >= START."""
    return (k <= 0 and k*START+j < 0) or (k >= 1 and (k-1)*START+j >= 0)


def regular_argument(k, j):
    """H(t), H(-t) and the unit transports at positive |t| are defined."""
    if k < 0:
        k, j = -k, -j
    if not 1 <= k <= 6 or (k-1)*START + min(j, 0) < 0:
        raise ArithmeticError(f'unsafe fixed moment transport to {k}*n+{j}')


def to_integer_poly(poly, moving):
    coeff = poly.to_dict()
    scale = lcm(*(c.denominator for c in coeff.values()))
    integer = {ij:int(c*scale) for ij,c in coeff.items()}
    divisor = reduce(gcd, integer.values(), 0)
    return moving.RING.from_dict({ij:c//divisor for ij,c in integer.items()})


class Inventory:
    def __init__(self, moving):
        self.moving = moving
        self.rows = []
        self.cache = {}

    def audit(self, name, denominator, arguments=((0,0,1),), residue_height=None):
        key = tuple(denominator.to_dict().items())
        if key not in self.cache:
            self.cache[key] = factor_denominator(denominator, self.moving)
        poles, pure = self.cache[key]
        for a,b,eps in arguments:
            for k,j,_ in poles:
                ok = outside(eps*(k-a), eps*(j-b)) if eps else excludes_zero(k-a, j-b)
                if not ok:
                    raise ArithmeticError(f'{name}: pole {k}n+{j} at argument {a}n+{b}+{eps}s')
        if residue_height is not None:
            for i,(k,j,m) in enumerate(poles):
                if m != 1:
                    raise ArithmeticError(f'{name}: multiple partial-fraction pole')
                for h,v,_ in poles[:i]:
                    if not excludes_zero(k-h,j-v):
                        raise ArithmeticError(f'{name}: two poles can coincide')
                regular_argument(-k,-j)
                if residue_height:
                    regular_argument(residue_height+k,j)
        self.rows.append((name, ' '.join(f'{a},{b},{e}' for a,b,e in arguments),
                          ' '.join(f'{k},{j},{m}' for k,j,m in poles),
                          ' '.join(','.join(map(str,c))+':'+str(m) for c,m in pure)))


def precursor_audit(inventory, source, moving, fixed):
    d,*p = moving.read_bridge(source/'seven-from-six.tsv')
    terms = [(7,d,0),(7,d,1)] + [(6,-p[j],j) for j in range(4)]
    for h in (1,3):
        weights, gplus = moving.mixed(terms,h)
        for i,(_,g) in enumerate(weights):
            inventory.audit(f'mixed.{h}.source{i}',g.q)
        primitive = gplus-sum((g for _,g in weights),moving.Fraction())
        inventory.audit(f'mixed.{h}.G',primitive.q,((0,0,1),(1,0,0)))
        inventory.audit(f'mixed.{h}.Gplus',gplus.q)
    for h,sign in ((2,1),(2,-1),(4,1)):
        shifts,ratios = moving.moment_steps(h,sign)
        for j,(shift,ratio) in enumerate(zip(shifts,ratios)):
            inventory.audit(f'moment.{h}.{sign}.{j}.shift',shift.q)
            inventory.audit(f'moment.{h}.{sign}.{j}.ratio',ratio.q)
            inventory.audit(f'moment.{h}.{sign}.{j}.inverse_ratio',ratio.p)
    du,rho = moving.moment_steps(2,1)
    for tag,q in zip(('C1.moving','C1.scalar'),moving.constant_to_moving(terms,du,rho)):
        inventory.audit(tag,q.q)
    g,gp,qf,q0,qu,rho,eta,c2 = fixed.c2_data()
    for name,f in (('G',g),('Gplus',gp),('H2',qf),('constant',q0),('moving',qu)):
        inventory.audit('C2.'+name,to_integer_poly(f.denom,moving),
                        residue_height=0 if name in ('H2','constant') else None)
    # The upper row is evaluated at y=n for source width n+1, the bottom at s=0.
    for name,f in (('upper',c2(fixed.n+1,fixed.n)),('rho2',rho(2*fixed.n)),
                   ('eta2',eta(2*fixed.n)),('rho3',rho(3*fixed.n)),('eta3',eta(3*fixed.n))):
        inventory.audit('C2.'+name,to_integer_poly(f.denom,moving))


def certificate_audit(inventory, data, moving):
    if not data['raw_inner'].q.degrees()[0]:
        raise ArithmeticError('need symbolic components in n and s')
    n,s=moving.N,moving.S
    for name,h in (('raw_outer',4),('raw_inner',2)):
        inventory.audit(name,data[name].q,((0,0,1),(-h,0,-1)),residue_height=h)
    inventory.audit('psi',data['psi'].q,((0,0,1),(0,0,-1),(-2,0,-1),(-2,0,0)),residue_height=2)
    for name in ('sym_outer','sym_inner','anti_outer','anti_inner','hyper','anti_hyper','scalar'):
        inventory.audit(name,data[name].q)
    neutral=data['scalar']
    for h,name in ((2,'inner'),(4,'outer')):
        t=h*n+s
        ratio=moving.Fraction((s-n+1)*(t-n+1),(s+n)*(t+n))
        step=moving.Fraction(n-1,t*(t+1)*(t-n+1))
        b=ratio*data['anti_'+name].at(s+1)*step
        inventory.audit('last.Abel.B'+str(h),b.q)
        neutral-=b
    inventory.audit('neutral',neutral.q,residue_height=0)


def negative_controls(moving):
    n,s=moving.N,moving.S
    examples=(
        ('width pole',(n-258)*(s+n),((0,0,1),),None),
        ('reflected lattice pole',s+2*n+1,((-2,0,-1),),None),
        ('colliding partial fractions',(s-2*n-500)*(s-3*n-242),((0,0,1),),0),
        ('singular Cauchy argument',s+n-1,((0,0,1),),0),
    )
    for name,q,domain,residue_height in examples:
        try:
            Inventory(moving).audit(name,q,domain,residue_height)
        except ArithmeticError:
            continue
        raise ArithmeticError(f'{name} unexpectedly passed the negative control')


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    peer=Path(__file__).resolve().parent
    parser.add_argument('source',type=Path,nargs='?',default=peer)
    parser.add_argument('--module-dir',type=Path,default=peer)
    parser.add_argument('--components',type=Path)
    parser.add_argument('--precursors-only',action='store_true')
    parser.add_argument('--inventory',type=Path)
    args=parser.parse_args()
    sys.path.insert(0,str(args.module_dir.resolve()))
    import verify_seven_moving as moving
    import seven_source_constants as fixed
    from seven_terminal_common import read_components
    if moving.CHECK_WIDTH:
        raise ValueError('the proof requires an indeterminate n')
    negative_controls(moving)
    inv=Inventory(moving)
    precursor_audit(inv,args.source,moving,fixed)
    print('Intermediate mixed products, moment shifts and C2 domains certified.',flush=True)
    if not args.precursors_only:
        data=read_components(args.components) if args.components else moving.certify(args.source/'seven-from-six.tsv')
        certificate_audit(inv,data,moving)
    if args.inventory:
        with args.inventory.open('w',newline='',encoding='utf-8') as out:
            writer=csv.writer(out,delimiter='\t',lineterminator='\n')
            writer.writerow(('expression','argument_n_constant_s','affine_poles_k_j_multiplicity','pure_factors_constant_first_and_multiplicity'))
            writer.writerows(tuple(value or "-" for value in row) for row in inv.rows)
    print(f'{len(inv.rows)} denominator families certified on their actual domains for every n >= {START}.')


if __name__=='__main__':
    main()
