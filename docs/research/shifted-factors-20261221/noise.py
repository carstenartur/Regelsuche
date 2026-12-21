"""Paired first raw suggestion errors on externally sampled, clean targets."""
from stats import *
meta=panels()
plain={r['id']:r for r in csv.DictReader(open('unweighted.tsv'),delimiter='\t')}
robust={r['id']:r for r in csv.DictReader(open('raw.tsv'),delimiter='\t') if r['source']=='variant1'}
labels=('low','high','spikes','old_noise','check_noise','check_spikes')
assert set(plain)=={k for k,v in meta.items() if v['label'] in labels}
summary=[]
for label in labels:
    keys=[k for k in plain if meta[k]['label']==label]
    pairs=[(float(plain[k]['firstError']),float(robust[k]['firstError'])) for k in keys]
    valid=[(x,y) for x,y in pairs if math.isfinite(x) and math.isfinite(y)]
    med=lambda values:statistics.median(values) if valid else None
    summary.append(dict(label=label,n=len(keys),paired=len(valid),better=sum(b<a for a,b in valid),
        worse=sum(b>a for a,b in valid),plain=med([a for a,b in valid]),robust=med([b for a,b in valid]),
        plainOnly=sum(math.isfinite(x) and not math.isfinite(y) for x,y in pairs),
        robustOnly=sum(math.isfinite(y) and not math.isfinite(x) for x,y in pairs)))
write('noise.tsv',summary)
