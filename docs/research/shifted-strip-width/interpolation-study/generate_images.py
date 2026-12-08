"""Generate independent prime images after the pilot fixed the degree at 147."""
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import subprocess
import sys
import sympy

root=Path(__file__).resolve().parent
height=int(sys.argv[2]) if len(sys.argv)>2 else 8
order,train,step=(6,1050,4096) if height==8 else (8,2770,8192)
cache=root/("image-cache" if height==8 else "nine-image-cache")
cache.mkdir(exist_ok=True)
primes=[998244353,1004535809]
k=1000000000//step
while len(primes)<int(sys.argv[1]):
    p=step*k+1
    k-=1
    if p not in primes and sympy.isprime(p):primes.append(p)
(cache/"primes.txt").write_text("\n".join(map(str,primes))+"\n")

def run(p):
    prefix=cache/str(p)
    coeff=cache/f"{p}-{order}-{order}.tsv"
    if coeff.exists():return
    table=cache/f"{p}-widths.tsv"
    with table.open('w') as f:
        subprocess.run([root/"widths",str(train+50),str(height),str(p),str(sympy.primitive_root(p))],stdout=f,check=True)
    with (cache/f"{p}.log").open("w") as f:
        subprocess.run([root/"relations",table,str(height),str(train),str(order),str(order),prefix,str(p)],stdout=f,check=True)
    if not coeff.exists():raise ValueError(p)
    print(p,flush=True)
with ThreadPoolExecutor(max_workers=4) as executor:
    list(executor.map(run,primes))
