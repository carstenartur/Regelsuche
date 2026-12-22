"""Compare only completed paired cases with fixed external thresholds."""
from pathlib import Path
from collections import defaultdict
import csv
import sys
root=Path(__file__).resolve().parent

def load(paths):
    out={}
    for p in paths:
        for line in p.read_text().splitlines():
            v=line.split('\t')
            if len(v) not in (29,32) or v[1]!='COMPLETED':
                raise ValueError(f'Incomplete result in {p}: {v[0]} ({len(v)} columns)')
            if v[0] in out: raise ValueError(f'Duplicate {v[0]}')
            out[v[0]]=v
    return out

def group(path):
    case,train,_=path.split('\t')
    folder=train.split('/')[0]
    return folder,case

base=load((root/'reference').glob('*.tsv'))
new=load(root.glob('?.tsv'))
cases=dict((k,g) for g,k in map(group,(root/'full.list').read_text().splitlines()))
assert set(base)<=set(cases) and set(new)<=set(cases)
if '--complete' in sys.argv:
    assert base.keys()==new.keys()==cases.keys(),(len(base),len(new),len(cases))
rows=defaultdict(list)
for k in cases:
    if k not in base or k not in new:continue
    b,n=base[k],new[k]
    rows[cases[k]].append((b,n))
    if cases[k]=='freshfm':rows[k.rsplit('-',1)[0]].append((b,n))
headers=['group','paired','baseline','fm','gains','losses','changed','base_gen','fm_gen','base_fit','fm_fit','fm_providers_added','fm_raw_hit','fm_selected']
print('\t'.join(headers))
for g,p in rows.items():
    vals=[g,len(p),sum(b[13]=='0' for b,n in p),sum(n[13]=='0' for b,n in p),sum(b[13]!='0' and n[13]=='0' for b,n in p),sum(b[13]=='0' and n[13]!='0' for b,n in p),sum(b[16]!=n[16] for b,n in p),sum(int(b[2]) for b,n in p),sum(int(n[2]) for b,n in p),sum(int(b[3]) for b,n in p),sum(int(n[3]) for b,n in p),sum(int(n[20]) for b,n in p),sum(n[22]=='true' for b,n in p),sum(n[23]=='true' for b,n in p)]
    print('\t'.join(map(str,vals)))
