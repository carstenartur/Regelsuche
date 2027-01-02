from pathlib import Path
import numpy as np,pandas as pd,json
out=[]
for file in sorted(Path('results').glob('*.json')):
    r=json.loads(file.read_text())
    ds,i,m=file.stem.split('-')
    t=np.load(f'work/{ds}-{i}.npz')['test_y']
    p=np.load(file.with_suffix('.npy'))
    assert t.shape==p.shape and np.isfinite(p).all()
    def metrics(p):
        return dict(n=len(t),sse=np.sum((t-p)**2),absolute=np.sum(abs(t-p)))
    row=dict(dataset=ds,split=i,arm=m,cpu=r['seconds'],**metrics(p))
    if m in ('VALIDATED','RANDOM'):
        u=np.load('results/'+file.stem+'-alone.npy')
        assert np.isfinite(u).all()
        row.update(standalone=metrics(u)['sse'],**{k:r[k] for k in ['attempted','certified','take','depth','structure','mse','old']})
        prev=np.load(f'results/{ds}-{i}-portfolio.npy')
        assert np.array_equal(p,u if r['take'] else prev)
    out.append(row)
pd.DataFrame(out).to_csv('measurements.csv',index=False)
