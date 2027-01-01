"""Prior grouped checks and attainable errors, kept out of the search and winner selection."""
import csv
from collections import Counter
from pathlib import Path
p=Path(__file__).resolve().parent.parent
def table(file):
    return {r['dataset']:r for r in csv.DictReader(open(p/file))}
a=table('regions59/regions.csv')
b=table('regions59/holdout.csv')
c=table('compression59/holdout.csv')
d=table('compression59/details.csv')
def outcome(x,y,tol):
    return '=' if abs(x-y)<=tol else '+' if x<y else '-'
assert len(a)==len(d)==59 and len(b)==len(c)==25
print('reference at lower bound',sum(float(r['best11'])<=float(r['floor'])+float(d[k]['tol']) for k,r in a.items()))
print('nonzero minimum',sum(float(r['floor'])>float(d[k]['tol']) for k,r in a.items()))
print('same floor',sum(float(r['new'])<=float(a[k]['floor'])+float(r['tol']) for k,r in d.items()))
print('grouped vs Extra Trees',Counter(outcome(float(c[k]['new']),float(v['extra']),float(v['tol'])) for k,v in b.items()))
print('grouped vs mean',Counter(outcome(float(c[k]['new']),float(v['mean']),float(v['tol'])) for k,v in b.items()))
