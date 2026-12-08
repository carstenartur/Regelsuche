"""Reconstruct the primitive integer coefficient vector, with unseen prime images as checks."""
from fractions import Fraction
from math import gcd,isqrt,lcm
from pathlib import Path
import csv
import sys

def reconstruct(residue,modulus,bound):
    """The Euclidean rational reconstruction with the symmetric uniqueness bound."""
    if abs(residue if residue<=modulus//2 else residue-modulus)<=bound:
        return Fraction(residue if residue<=modulus//2 else residue-modulus)
    r0,r1,t0,t1=modulus,residue,0,1
    while r1>bound:
        q,r=divmod(r0,r1)
        r0,r1,t0,t1=r1,r,t1,t0-q*t1
    if not t1 or abs(t1)>bound or gcd(r1,t1)!=1 or (r1-t1*residue)%modulus:
        raise ValueError("insufficient CRT modulus")
    return Fraction(r1,t1)

def read_image(path,p):
    rows=[list(map(int,l.split())) for l in path.read_text().splitlines()]
    if len(rows)!=7 or any(len(row)!=148 for row in rows):
        raise ValueError("unexpected kernel shape")
    lead=pow(rows[-1][-1],-1,p)
    return [c*lead%p for row in rows for c in row]

def fit(primes,cache, output):
    residues=[0]*(7*148); m=1
    for p in primes:
        image=read_image(cache/f"{p}-6-6.tsv",p)
        inv=pow(m,-1,p)
        residues=[a+m*((b-a)%p*inv%p) for a,b in zip(residues,image)]
        m*=p
    bound=isqrt(m//2)
    # First recover a shared denominator using the leading-degree terms and a
    # few coefficients. This permits small integer representatives in the rest.
    den=1
    order=[147+i*148 for i in range(7)]+list(range(len(residues)))
    for k in order:
        a=residues[k]*den%m
        if min(a,m-a)>bound:
            den*=reconstruct(a,m,bound).denominator
            if den>bound:raise ValueError("shared denominator not recovered")
    nums=[v*den%m for v in residues]
    nums=[v if v<=m//2 else v-m for v in nums]
    if max(map(abs,nums))>bound:raise ValueError("CRT integer bound")
    if gcd(*nums)!=1 or nums[-1]!=den:raise ValueError("nonprimitive vector")
    with output.open("w") as out:
        print("lag\tcoefficients_constant_first",file=out)
        for j in range(7):
            print(str(j)+chr(9)+','.join(map(str,nums[148*j:148*(j+1)])),file=out)
    return nums

if __name__=="__main__":
    cache=Path(sys.argv[1])
    primes=list(map(int,(cache/"primes.txt").read_text().split()))
    primes=[p for p in primes if (cache/f"{p}-6-6.tsv").exists()]
    if len(sys.argv)>3:primes=primes[:int(sys.argv[3])]
    fit_primes=primes[:-2]
    print("CRT",len(fit_primes),"fit primes,",primes[-2:],"unused primes")
    coeffs=fit(fit_primes,cache,Path(sys.argv[2]))
    for p in primes[-2:]:
        image=read_image(cache/f"{p}-6-6.tsv",p)
        if any((v-coeffs[-1]*t)%p for v,t in zip(coeffs,image)):
            raise ValueError("independent prime image mismatch")
    print("bits",max(abs(x).bit_length() for x in coeffs),"zero",coeffs.count(0))
