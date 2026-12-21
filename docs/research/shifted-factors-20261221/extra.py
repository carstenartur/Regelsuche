"""Measure the cost of moving the provider forward or granting more generation work."""
from stats import load, write, panels, math, statistics

m=panels()
prior=load('safety-reference.tsv')
keep={k for k,v in prior.items() if v['hit']}
check=load('safety-before.tsv')
enlarged=load('expanded.tsv')
assert set(check)==keep
assert set(enlarged)==keep|{k for k,v in m.items() if v['folder'] in ('fresh','novel','confirm')}
labels={k:('retained' if k in keep else m[k]['label']) for k in enlarged}
base={**load('result-recursive.tsv'),**prior}
early={**load('result-before.tsv'),**check}
rows=[]
for label in sorted(set(labels.values())):
    keys=[k for k in labels if labels[k]==label]
    for arm,data in [('recursive',base),('before',early),('expanded',enlarged)]:
        changes=[data[k]['hit']-base[k]['hit'] for k in keys]
        finite=[data[k]['error'] for k in keys if math.isfinite(data[k]['error'])]
        paired=[(data[k]['error'],base[k]['error']) for k in keys if all(math.isfinite(v[k]['error']) for v in (data,base))]
        rows.append(dict(panel=label,arm=arm,n=len(keys),hit=sum(data[k]['hit'] for k in keys),
            gain=changes.count(1),loss=changes.count(-1),median=statistics.median(finite) if finite else None,
            invalid=len(keys)-len(finite),better=sum(x<y for x,y in paired),worse=sum(x>y for x,y in paired),
            timeouts=sum(data[k]['status']=='TIME_LIMIT' for k in keys)))
write('budget.tsv',rows)
