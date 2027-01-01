"""One case per physical sweep, no weighting by grid size."""
import pandas as pd
d = pd.read_csv("results.csv")
assert len(d) == 68*11 and d.cpu_ns.between(0, 1_500_000_000).all()
assert all(len(set(ids.split())) == len(ids.split()) == 10 for ids in d.indices)
p = (100*d.found_W/d.peak_W).rename("pct")
table = d.assign(pct=p).pivot(index="case", columns="method", values="pct")
assert table.shape == (68, 11) and not table.isna().any().any()
delta = table.rsub(table.HYBRID, axis=0)
summary = pd.DataFrame(dict(mean=table.mean(), worst=table.min(), hit=(table>=99).sum(),
                            wins=(delta>0).sum(), losses=(delta<0).sum(), ties=(delta==0).sum(),
                            cpu_median_ns=d.groupby("method").cpu_ns.median()))
summary.sort_values("mean", ascending=False).to_csv("paired.csv")
print(summary.round(6).to_string())
print(table.groupby(table.index.str.split('_').str[0]).mean().round(5).to_string())
