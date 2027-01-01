import pandas as pd
d=pd.read_csv("results.csv")
d["group"]=d["case"].str.split("/").str[0].str.replace(r'\d','',regex=True)
d["fraction"]=100*d.found_W/d.peak_W
assert d.groupby('case').method.nunique().eq(10).all() and len(d)==157950
assert d.indices.str.split().apply(lambda a:len(set(a))==len(a)==10).all()
assert d.cpu_ns.max()<=1500000000
d["success"]=d.fraction>=99-1e-10
d["miss"]=d.fraction<90-1e-10
summary=d.groupby(["group","method"]).agg(curves=("case","size"),mean_pct=("fraction","mean"),worst_pct=("fraction","min"),at_least_99=("success","sum"),below_90=("miss","sum"),median_ns=("cpu_ns","median"),max_ns=("cpu_ns","max"))
summary.round(5).to_csv('summary.csv')
print(summary.round(3).to_string())
from pathlib import Path
dup=Path('duplicates.txt').read_text().splitlines()
unique=d[(d.group=='optimal') & ~d['case'].isin(dup)]
assert len(unique)==13070
unique.groupby('method').fraction.mean().to_csv('optimal-unique.csv')
sim=d[d.group=='sim'].pivot(index='case',columns='method',values='fraction')
sim.groupby(sim.index.str.split('/').str[0]).mean().to_csv('scenarios.csv')
