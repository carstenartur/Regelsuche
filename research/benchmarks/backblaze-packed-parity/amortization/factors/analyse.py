"""Run in the directory containing raw.csv.gz. Requires pandas, NumPy and SciPy."""
import numpy as np
import pandas as pd
from scipy.stats import theilslopes
from scipy.optimize import isotonic_regression

d = pd.read_csv("raw.csv.gz")
d["group"] = np.where(d["mode"]=="tiered", d.condition, d["mode"])
groups = ["base","batch","c1","sham","flush","load"]
grid = [4,8,16,24,28,32,40,48,64,96]
keys = ["fork","group","trial","n"]
pauses = d.fork.min()==200
repeat = d.fork.min() in (100,200)
if repeat:
    groups.append("idle")
    grid = [8,16,24,28,32,40,48,80]
forks = range(100,108) if repeat else range(8)
trials = range(8) if repeat else range(6)
if pauses:
    groups = ["pause","continuous"]
    forks = range(200,208)
expected = pd.MultiIndex.from_product([forks,groups,trials,grid,[0,1]], names=keys+["arm"])
assert d.set_index(keys+["arm"]).index.sort_values().equals(expected.sort_values())
assert (d.arm == (d.pos ^ (d.trial%2))).all()
assert (d[["ns","cpu","pre","post"]]>0).all().all()
pairs = d.pivot(index=keys,columns="arm",values="ns")
gain = (pairs[0]-pairs[1])/1000
rows, curves = [], []
for (fork,g), s in gain.groupby(level=[0,1]):
    train = s[s.index.get_level_values("trial")<2].groupby("n").median()
    test = s[s.index.get_level_values("trial")>=2].groupby("n").median()
    slope, offset, *_ = theilslopes(train.values,grid,method="joint")
    pred = np.floor(-offset/slope)+1 if slope>0 else np.inf
    fitted = isotonic_regression(test.values).x
    crossing = np.interp(0,fitted,grid) if fitted[0]<0<fitted[-1] else np.nan
    stable = next((n for n in grid if (test.loc[n:]>0).all()),np.nan)
    r = d[(d.fork==fork)&(d.group==g)&(d.trial>=2)]
    rows.append(dict(fork=fork,group=g,cross=crossing,stable=stable,fit=pred,
                     miss28=sum((test.index>=28)!=(test>0)),missFit=sum((test.index>=pred)!=(test>0)),
                     probe_ns=np.median(r[["pre","post"]]),jit_ms=r.jit_ms.sum(),
                     stock28_us=r[(r.n==28)&(r.arm==0)].ns.median()/1000,
                     packed28_us=r[(r.n==28)&(r.arm==1)].ns.median()/1000,
                     delta28_us=test[28],cpu_ratio=np.median(r.cpu/r.ns)))
    for n,y,z in zip(grid,test,fitted):
        curves.append((fork,g,n,y,z))
a = pd.DataFrame(rows)
a.to_csv("forks.csv",index=False,float_format="%.6f")
pd.DataFrame(curves,columns=["fork","group","n","gain_us","iso_us"]).to_csv("curves.csv",index=False)
print(a.groupby("group").median().round(3).to_string())
print(a.groupby("group")[["miss28","missFit"]].sum())
print(a.pivot(index="fork",columns="group",values="cross").round(1))
rng = np.random.default_rng(5917)
out = []
comparisons = [("batch","base"),("c1","base"),("flush","sham"),("load","idle" if repeat else "base")]
if pauses:
    comparisons = [("pause","continuous")]
for arm,ctrl in comparisons:
    for metric in ["cross","stable","probe_ns","delta28_us"]:
        p = a.pivot(index="fork",columns="group",values=metric)
        dif = (p[arm]-p[ctrl]).dropna().values
        if not len(dif): continue
        lo,hi = np.percentile(np.median(rng.choice(dif,(20000,len(dif))),axis=1),[2.5,97.5])
        out.append((arm,ctrl,metric,len(dif),np.median(dif),lo,hi))
effect = pd.DataFrame(out,columns=["arm","control","metric","pairs","median","low","high"])
effect.to_csv("effects.csv",index=False,float_format="%.6f")
print(effect.round(3).to_string(index=False))
