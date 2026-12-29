"""Sensitivity checks and cluster bootstrap. Run after score.py."""
from pathlib import Path
import sys
import pandas as pd
import numpy as np

root = Path(sys.argv[1])
scores = pd.read_csv(root/'scores.csv')
raw = pd.read_csv(root/('raw.csv' if (root/'raw.csv').exists() else 'raw.csv.gz'))
points = pd.read_csv(root/'points.csv')
keys = ['jdk','fork','size']
models = ['early','local','batch']
p = points.merge(scores,on=keys,validate='many_to_one')
p['cost_only_ns'] = p.local_rate*p.n - p.batch_cost
p['rate_only_ns'] = p.batch_rate*p.n - p.early_cost
for m in models+['cost_only','rate_only']:
    v = p[m+'_ns']
    p[m+'_error'] = (v>0)!=(p.saving_ns>0)
    p[m+'_false_win'] = (v>0)&(p.saving_ns<=0)
    p[m+'_absolute'] = abs(v-p.saving_ns)/1e6

cols = [m+'_error' for m in models+['cost_only','rate_only']]
print('Error counts and rates')
print(p[cols].sum())
print(p.groupby('size')[cols].mean().round(3))
print(p.groupby('jdk')[cols].mean().round(3))
print(p.groupby(p.fork>=3)[cols].mean().round(3))
print('False wins',p[[m+'_false_win' for m in models]].sum())
print('Median model parameters')
print(scores.groupby('size')[[m+'_'+k for k in ['cost','rate','n'] for m in models]+['lo','hi']].median().round(1).to_string())
print('Censored:',np.isinf(scores.hi).sum(), (scores.lo==0).sum())
print('Process-cluster bootstrap for the reduction in wrong choices, percentage points')
rng = np.random.default_rng(20261221)
for size in [0,1024,4096,16384]:
    g = p if size==0 else p[p['size']==size]
    by_jvm = g.groupby(['jdk','fork'])[cols].mean()
    changes = (by_jvm.early_error-by_jvm.batch_error).to_numpy().reshape(3,6)*100
    samples = np.stack([rng.choice(row,(10000,6)) for row in changes]).mean(axis=(0,2))
    print(size, changes.mean().round(2),np.percentile(samples,[2.5,97.5]).round(2))
print('Time diagnostics')
test = raw[raw.phase=='test'].copy()
test['gap'] = (test.ns-test.cpu)/test.ns
print('GC windows', (test.gc>0).sum(),'out of',len(test),'gap >10%',(test.gap>.10).sum())
for clock in ['ns','cpu']:
    pair = test.pivot(index=keys+['n','trial'],columns='arm',values=clock)
    med = (pair[0]-pair[2]).groupby(keys+['n']).median().rename('response')
    t = p.merge(med.reset_index(),on=keys+['n'])
    print(clock,'errors',[(m,((t[m+'_ns']>0)!=(t.response>0)).sum()) for m in models])
print('Cases with no positive fitted slope:',(scores.batch_rate<=0).sum())
print('Calibration cost (timed ms, median)')
print(raw[raw.phase=='fit'].groupby(keys).ns.sum().median()/1e6)
print('Calibration repeatability')
print(scores.groupby(keys[:2])[[m+'_errors' for m in models]].sum().to_string())
print('Sensitivity to order and GC (paired medians)')
for label,keep in [('stock first',test.arm.eq(test.position*2)),('packed first',test.arm.ne(test.position*2)),
                    ('no GC',test.groupby(keys+['n','trial']).gc.transform('sum').eq(0))]:
    pair = test[keep].pivot(index=keys+['n','trial'],columns='arm',values='ns')
    med = (pair[0]-pair[2]).groupby(keys+['n']).median().rename('response')
    t = p.merge(med.reset_index(),on=keys+['n'])
    print(label,len(t),[(m,((t[m+'_ns']>0)!=(t.response>0)).sum()) for m in models])
print('Test at sizes not used for calibration')
unseen = p[~(p.n*p['size']).isin([65536,131072,262144])]
print(len(unseen),unseen[cols].mean())
# Transfer: freeze per-build, per-size cutoffs from the first three processes.
# Infinite cutoffs remain valid "do not switch" recommendations.
frozen = scores[scores.fork<3].groupby(['jdk','size'])[[m+'_n' for m in models]].median()
holdout = p[p.fork>=3].merge(frozen.reset_index(),on=['jdk','size'],suffixes=('','_frozen'))
print('Transfer to the last 9 processes', len(holdout))
for m in models:
    pred = holdout.n>=holdout[m+'_n_frozen']
    print(m,int((pred!=(holdout.saving_ns>0)).sum()))
print('4 KiB by JDK')
print(scores[scores['size']==4096].groupby('jdk')[['early_n','local_n','batch_n','lo','hi']].median())
