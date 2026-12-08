"""End-to-end six-row source annihilation in Q(n) plus all exceptional small widths."""
from collections import Counter
from fractions import Fraction as Q
from math import comb, factorial, prod
from pathlib import Path
import sys

# Isolated Python execution still needs the sibling proof modules.
sys.path.insert(0, str(Path(__file__).resolve().parent))
from sympy import cancel, symbols
from fixed_source import ROWS
from inner_generic import inner
from ratpoly import Rat
from verify_fold import symbolic
from verify_linear_poles import derived
from verify_linear_sectors import check
from verify_outer_sector import read_operator
from verify_terminal_fixed import static_outer

NONSINGULAR_FROM = 100


def check_source_split():
    rows = derived()
    if Counter(ROWS) != Counter(rows):
        raise AssertionError("Java poles differ from the signed matching source")
    y=symbols("y")
    den=prod(y+h for h in (-3,-1,1,3,5))
    parts={tuple(row[:4]): sum(c*y**j for j,c in enumerate(row[4:]))/den
           for row in rows if row[1] or row[3]}
    linear=parts.pop((1,0,2,1))+parts.pop((2,1,1,0))
    mixed=parts.pop((2,1,4,1))+parts.pop((4,1,2,1))
    reflected=parts.pop((4,1,-2,-1))
    opposite=parts.pop((2,1,2,-1))
    A=320*(y+2)/((y-1)*(y+1)*(y+3)*(y+5))
    B=-320*y/((y-3)*(y-1)*(y+1)*(y+3))
    if (parts or cancel(linear-180*(y+1)**3/den) or cancel(mixed+reflected-A)
            or cancel(reflected+A) or cancel(opposite-B)):
        raise AssertionError("reflected source split")


def exact_small_count(n):
    # OEIS boundary convention; the source theorem starts at width two.
    if n==1: return 1
    m=n-1
    weights=[Q((2 if r else 1)*(-1)**r*comb(2*m,m-r),comb(2*m,m)) for r in range(n)]
    moments={n:Q(1,n*(2*n-1)), -n:sum(c/(-n+r) for r,c in enumerate(weights))}
    for t in range(n,5*n):
        moments[t+1]=((t-m)*moments[t]+Q(m,t*(t+1)))/(m+t+1)
    for t in range(-n-1,-3*n-1,-1):
        moments[t]=(Q(m,t*(t+1))-(m+t+1)*moments[t+1])/(m-t)
    total=0
    for s,c in enumerate(weights):
        y=Q(s,n)
        z=sum(sum(co*y**j for j,co in enumerate(row[4:]))*moments[row[0]*n+row[1]*s]
              *moments[row[2]*n+row[3]*s] for row in ROWS)
        total+=c*z/prod(y+h for h in (-3,-1,1,3,5))
    value=total*Q(factorial(6*n)*n*n,720*factorial(n)**6)
    if value.denominator!=1 or value<0:raise AssertionError(f"nonintegral source at {n}")
    return value.numerator


def small_widths(rows):
    counts=[None]+[exact_small_count(n) for n in range(1,NONSINGULAR_FROM+4)]
    if counts[1:5]!=[1,1,32,5741]:raise AssertionError("wrong initial values")
    for n in range(1,NONSINGULAR_FROM):
        if sum(sum(c*n**i for i,c in enumerate(p))*counts[n+j] for j,p in enumerate(rows)):
            raise AssertionError(f"finite exception at width {n}")
    print(f"All {NONSINGULAR_FROM-1} remaining recurrence windows verified "
          f"directly over Q through source width {len(counts)-1}.")


def prove(path):
    op=read_operator(path)
    check_source_split()
    symbolic()
    check(path.with_name("factors.tsv"))
    small_widths(op)
    by_name=inner(op)
    basis=("h2","h3","h4","h5","r1","r2","r3","r4","r5")
    channels={"1":(0,)*9}
    for i,name in enumerate(basis):
        channels[name]=tuple(int(i==j) for j in range(9))
    channels["r1h3"]=tuple(int(name in ("r1","h3")) for name in basis)
    inner_vector={channels[k]:v for k,v in by_name.items()}
    residual=static_outer(op)
    for k,v in inner_vector.items(): residual[k]=residual.get(k,Rat(0))+v
    if any(residual.values()):raise AssertionError("nonzero formal rational coefficient")
    print(f"Proved L a_(6,n)=0 for every positive integer n. "
          f"All {len(residual)} terminal coefficients vanish identically in Q(n).")


if __name__=="__main__":
    prove(Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).with_name("operators.tsv"))
