"""Offline audit of the published aggregate statistics, no training or network."""
from pathlib import Path
import sys
import numpy as np
import pandas as pd

def check(a, b):
    np.testing.assert_allclose(a, b, rtol=1e-8, atol=1e-10)

def interval(data, reference):
    totals = data.groupby('block')[['Adaptive_sq', reference+'_sq']].sum().to_numpy()
    rng = np.random.default_rng(20270101)
    weights = np.array([np.bincount(rng.choice(len(totals), size=len(totals)),
                                    minlength=len(totals)) for _ in range(5000)])
    a, b = (weights @ totals).T
    return np.quantile(100 * (1 - np.sqrt(a / b)), [.025, .975])

def audit(root):
    if not __debug__:
        raise RuntimeError('Assertions required')
    summary = pd.read_csv(root/'summary.csv')
    methods = pd.read_csv(root/'methods.csv')
    runs = pd.read_csv(root/'runs.csv')
    blocks = pd.read_csv(root/'blocks.csv')
    assert summary.dataset.is_unique and len(summary) == 13
    assert blocks.split.nunique() == runs.name.nunique() == 46
    assert not runs.duplicated(['name','method']).any()
    assert runs.seconds.between(0, 45, inclusive='right').all()
    for r in summary.itertuples():
        data = blocks[blocks.dataset == r.dataset]
        primary = data[data.primary == 1]
        assert primary.n.sum() == r.n and primary.block.nunique() == r.groups
        arm = methods[methods.dataset == r.dataset].set_index('method')
        times = runs[runs.name.isin(data.split)].pivot(index='name', columns='method', values='seconds')
        assert set(arm.index) == set(times) and not times.isna().any().any()
        assert len(times) == data.split.nunique()
        for m, t in arm.iterrows():
            assert data[[m+'_sq',m+'_abs']].notna().all().all()
            check(np.sqrt(primary[m+'_sq'].sum()/r.n), t.rmse)
            check(primary[m+'_abs'].sum()/r.n, t.mae)
            check(times[m].sum(), t.cpu_total)
            check(times[m].max(), t.cpu_max)
            by_split = data.groupby('split')[[m+'_sq',m+'_abs','n']].sum()
            filtered = runs[(runs.method == m) & runs.name.isin(data.split)].sort_values('name')
            check(np.sqrt(by_split[m+'_sq']/by_split.n), filtered.rmse)
            check(by_split[m+'_abs']/by_split.n, filtered.mae)
        refs = arm.drop(index=['Regelsuche','Grouped','Adaptive'])
        assert len(refs) == r.methods and refs.rmse.idxmin() == r.reference
        quick = [m for m in refs.index if (times[m] <= times.Adaptive).all()]
        assert refs.loc[quick].rmse.idxmin() == r.quick
        check([r.old, r.grouped, r.rs_rmse, r.ref_rmse, r.quick_rmse],
              arm.loc[['Regelsuche','Grouped','Adaptive',r.reference,r.quick],'rmse'])
        check([r.rs_mae,r.ref_mae], arm.loc[['Adaptive',r.reference],'mae'])
        for m, gain in [(r.reference,r.gain), ('Regelsuche',r.vs_old), ('Grouped',r.vs_grouped),
                        ('XGBoost',r.vs_xgb), (r.quick,r.quick_gain)]:
            check(100*(1-r.rs_rmse/arm.loc[m,'rmse']), gain)
        check(interval(primary,r.reference), [r.low,r.high])
        check(interval(primary,'Regelsuche'), [r.vs_old_low,r.vs_old_high])
        parts = data.groupby('part')[['Adaptive_sq',r.reference+'_sq']].sum()
        assert len(parts)==r.parts and (parts.Adaptive_sq < parts[r.reference+'_sq']).sum()==r.wins
        assert r.success == (r.gain>=10 and r.rs_mae<=r.ref_mae and r.low>0 and 3*r.wins>=2*r.parts)
        print('OK',r.dataset,r.reference,round(r.gain,3))
    print(len(runs),'runs verified')

if __name__ == '__main__':
    audit(Path(sys.argv[1] if len(sys.argv)>1 else 'comparison'))
