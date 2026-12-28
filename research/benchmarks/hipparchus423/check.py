"""Recompose exported raw derivatives independently at 70 decimal digits."""
from decimal import Decimal as D, getcontext
from math import factorial, prod, comb
from pathlib import Path
import sys

getcontext().prec = 70
zero = (0, 0, 0)

def multiply(a, b):
    result = {}
    for p, x in a.items():
        limit = 8 - sum(p)
        for q, y in b.items():
            if sum(q) <= limit:
                r = tuple(i+j for i,j in zip(p,q))
                result[r] = result.get(r, 0) + x*y
    return result

def residual(f, g):
    output = [{} for _ in range(3)]
    for p in set().union(*f):
        # Deliberately expand monomials independently, one factor at a time.
        term = {zero: D(1)}
        for exponent, row in zip(p, g):
            for _ in range(exponent):
                term = multiply(term, row)
        for row, dest in zip(f, output):
            if p in row:
                for q,v in term.items():
                    dest[q] = dest.get(q, 0) + row[p]*v
    for i, row in enumerate(output):
        unit = tuple(int(i==j) for j in range(3))
        row[unit] = row.get(unit, 0) - 1
    return max(abs(v) for row in output for v in row.values())

for path in sys.argv[1:]:
    lines = Path(path).read_text().splitlines()
    for family in ('kepler','dense'):
        maps = [[{} for _ in range(3)] for _ in range(3)]
        seen = set()
        for line in lines:
            name, *fields = line.split()
            if name != family:
                continue
            p = tuple(map(int, fields[:3]))
            assert sum(p) <= 8 and p not in seen and len(fields)==12
            seen.add(p)
            scale = prod(map(factorial,p))
            for j, value in enumerate(fields[3:]):
                x = D.from_float(float(value)) / scale
                if x:
                    maps[j//3][j%3][p] = x
        assert len(seen)==comb(11,3)
        f, ref, inv = maps
        diff = max(abs(a.get(p,0)-b.get(p,0)) / max(1,abs(a.get(p,0)))
                   for a,b in zip(ref,inv) for p in seen)
        errors = [residual(a,b) for a,b in [(f,ref),(ref,f),(f,inv),(inv,f)]]
        print(Path(path).name, family, 'scaled difference, ref FG/GF, candidate FG/GF:',
              *(f'{x:.6E}' for x in [diff,*errors]),flush=True)
        assert diff < D('1e-9') and max(errors[2:]) < D('1e-9')
