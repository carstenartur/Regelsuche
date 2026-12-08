"""Check the exact operator fingerprint and compare one exact integer with winding counts."""
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
from pathlib import Path
from math import gcd,prod
import argparse
import csv
import subprocess
import sys
import sympy

FINGERPRINT_DENOMINATORS=(1,-27,729,3125,-84375,-823543)
INITIAL=(1,1,128,195025,1546100352,40820345224064)

def load(path):
    with path.open() as inp:
        rows=list(csv.DictReader(inp,delimiter='\t'))
    if [int(v['lag']) for v in rows]!=list(range(7)):raise ValueError("missing lag")
    coeffs=[list(map(int,v['coefficients_constant_first'].split(','))) for v in rows]
    if any(len(row)!=148 or not all(row) for row in coeffs) or gcd(*(v for row in coeffs for v in row))!=1:
        raise ValueError("size, coefficients, or content")
    char=sympy.symbols('X')
    leading=sum(row[-1]*char**j for j,row in enumerate(coeffs))
    predicted=prod(den*char-8**8 for den in FINGERPRINT_DENOMINATORS)
    if sympy.Poly(leading,char).monic()!=sympy.Poly(predicted,char).monic():raise ValueError("characteristic polynomial")
    return coeffs

def evaluate(poly,n):
    v=0
    for a in reversed(poly): v=v*n+a
    return v

def continue_counts(coeffs,n):
    seq=[0,*INITIAL]
    while len(seq)<=n:
        k=len(seq)-6
        weights=[evaluate(row,k) for row in coeffs]
        t,rem=divmod(-sum(a*b for a,b in zip(weights[:-1],seq[-6:])),weights[-1])
        if rem or t<=0:raise ValueError(f'nonpositive or nonintegral at width {k+6}')
        seq.append(t)
    return seq

def check_exact(args,number):
    n=args.width
    bound=8**(8*n)
    if not 0<number<=bound:raise ValueError("row-word bound")
    step=1<<((2*n-2).bit_length())
    k=1_000_000_000//step
    primes=[]
    modulus=1
    while modulus<=bound:
        p=step*k+1
        k-=1
        if not sympy.isprime(p): continue
        primes.append(p)
        modulus*=p
    def check(p):
        cmd=[str(args.counter.resolve()),str(n),"8",str(p),str(sympy.primitive_root(p)),str(n)]
        row=subprocess.check_output(cmd,text=True).split()
        if int(row[0])!=n or int(row[-1])!=number%p:raise ValueError(f'wrong direct residue modulo {p}')
    with ThreadPoolExecutor(max_workers=args.workers) as executor:
        list(executor.map(check,primes))
    print(f'{len(primes)} direct images. Product {modulus.bit_length()} bits > 8^(8n) = 2^{24*n}.')
    data=(str(number)+'\n').encode()
    print(f'Width {n}: {len(data)-1} digits; SHA-256 with LF {sha256(data).hexdigest()}.')

if __name__=="__main__":
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--operator',type=Path,default=Path(__file__).resolve().parents[1] / 'eight-operator.tsv')
    cli.add_argument('--counter',type=Path,default=Path(__file__).with_name('widths'))
    cli.add_argument('--width',type=int,default=2003)
    cli.add_argument('--workers',type=int,default=3)
    args=cli.parse_args()
    if hasattr(sys,'set_int_max_str_digits'):sys.set_int_max_str_digits(0)
    coeffs=load(args.operator)
    print('All six characteristic factors agree over Q, maximal bit length',max(abs(v).bit_length() for row in coeffs for v in row),flush=True)
    number=continue_counts(coeffs,args.width)[args.width]
    check_exact(args,number)
