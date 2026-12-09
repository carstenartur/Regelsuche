"""Summarize paired EventStudy predictions. Uses only Python's standard library."""
from csv import DictReader, writer
from math import isfinite
from statistics import median

controls = "CLEAN WHITE AR SPIKES BLOCK BURST".split()
signals = "GAUSSIAN SECH ASYMMETRIC DOUBLE MIXED JITTER".split()
cases = controls + signals + ["SMOOTH_FAULT"]
groups = {name:[name] for name in cases} | {"CONTROLS":controls, "SIGNALS":signals}
arms = "LS HUBER EVENT SEARCH SEARCH_EVENT".split()
with open("raw.tsv") as file:
    rows = list(DictReader(file, delimiter="\t"))
index = {(r["base"],r["case"],int(r["seed"]),r["arm"]): r for r in rows}
assert len(rows) == len(index) == 1248
for base in ("QUADRATIC", "HARMONIC"):
    for case in cases:
        for i in range(12):
            for arm in (arms if base == "QUADRATIC" else arms[:3]):
                r = index[base, case, 863101+2053*i, arm]
                assert (r["inside"] != "-") == (case in signals)
                assert float(r["rmse"]) >= 0
                if case == "GAUSSIAN":
                    twin = index[base,"SMOOTH_FAULT",int(r["seed"]),arm]
                    assert (r["family"],r["events"]) == (twin["family"],twin["events"])

def value(rows, field, f):
    values = [float(r[field]) for r in rows if r[field] != "-"]
    return f(values) if values else "-"

def weight_counts(rows, field):
    return value(rows, field, lambda v: int(sum(v)))

with open("summary.tsv","w",newline="") as out:
    table = writer(out,delimiter="\t",lineterminator="\n")
    table.writerow("case arm n missing_or_nonfinite median_rmse median_inside median_outside max_rmse proposed multiple eventN eventLow faultN faultLow".split())
    for name,group in groups.items():
        for arm in arms:
            batch = [r for r in rows if r["arm"] == arm and r["case"] in group]
            table.writerow([name,arm,len(batch),sum(not isfinite(float(r["rmse"])) for r in batch),
                            *(value(batch,k,median) for k in ("rmse","inside","outside")),
                            value(batch,"rmse",max),
                            *(value(batch,"events",lambda v: sum(x>=threshold for x in v)) for threshold in (1,2)),
                            *(weight_counts(batch,k) for k in ("eventN","eventLow","faultN","faultLow"))])

with open("pairs.tsv","w",newline="") as out:
    table = writer(out,delimiter="\t",lineterminator="\n")
    table.writerow("case method reference region n win tie loss".split())
    for name,group in groups.items():
        for method,reference in (("EVENT","HUBER"),("EVENT","LS"),("SEARCH_EVENT","SEARCH")):
            for region in ("rmse","inside","outside"):
                pairs = [(float(r[region]),float(index[base,case,seed,reference][region]))
                         for (base,case,seed,arm),r in index.items()
                         if arm==method and case in group and r[region] != "-"]
                if not pairs: continue
                wins = sum(a+1e-10<b for a,b in pairs)
                losses = sum(b+1e-10<a for a,b in pairs)
                table.writerow([name,method,reference,region,len(pairs),wins,len(pairs)-wins-losses,losses])
