"""Summarize paired results using only the Python standard library."""
import csv
from math import isfinite
from statistics import median

valid = "ZERO REGULAR UNEQUAL JITTER INVERTED GAPS".split()
controls = "FLAT PERIODIC UNRELATED OUTSIDE".split()
cases = "SHARED SINGLE_FAULT COMMON_FAULT MIXED".split()
arms = "direct same aligned oracle".split()
with open("raw.tsv") as f:
    rows = list(csv.DictReader(f, delimiter="\t"))
index = {(r["mode"], r["case"], int(r["seed"])):r for r in rows}
assert len(rows) == len(index) == 480
for mode in valid + controls:
    for i in range(12):
        batch = [index[mode,k,1202309+1033*i] for k in cases]
        for key in ["true_lag","lag","correlation","overlap"]:
            assert len({r[key] for r in batch}) == 1
        for r in batch:
            if r["lag"] == "-":
                assert r["aligned"] == r["same"] and r["aligned_n"] == r["same_n"]
            else:
                assert isfinite(float(r["lag"])) and abs(float(r["lag"])) <= .27
            assert all(float(r[a]) >= 0 for a in arms)
        assert all(batch[0][arm+"_n"] == batch[2][arm+"_n"] for arm in arms)

def med(xs):
    return median(xs) if xs else "-"

def compare(rs):
    pairs = [(float(r["aligned"]),float(r["same"])) for r in rs]
    good = sum(x+1e-10 < y for x,y in pairs)
    bad = sum(y+1e-10 < x for x,y in pairs)
    return [good,len(pairs)-good-bad,bad]

groups = {k:[k] for k in valid+controls} | {"IN_RANGE":valid,"CONTROL":controls}
with open("lags.tsv","w",newline="") as f:
    out = csv.writer(f, delimiter="\t", lineterminator="\n")
    out.writerow(["mode","n","estimated","abstained","within_0.01","median_error","max_error"])
    for group, modes in groups.items():
        subset = [r for r in rows if r["mode"] in modes and r["case"]=="SHARED"]
        errors = [abs(float(r["lag"])-float(r["true_lag"])) for r in subset if r["lag"]!="-"]
        metrics = [sum(e<=.01 for e in errors),med(errors),max(errors,default="-")]
        out.writerow([group,len(subset),len(errors),len(subset)-len(errors)] +
                     (metrics if modes[0] in valid else ["-"]*3))
with open("events.tsv","w",newline="") as f:
    out = csv.writer(f, delimiter="\t", lineterminator="\n")
    out.writerow(["group","case","filter","n",*arms,"better","tie","worse","nonfinite"])
    for group, modes in groups.items():
        for case in cases:
            subset = [r for r in rows if r["mode"] in modes and r["case"]==case]
            for label, rs in [("all",subset),("accepted",[r for r in subset if r["lag"]!="-"])]:
                errors = [med([float(r[a]) for r in rs]) for a in arms]
                bad = sum(any(not isfinite(float(r[a])) for a in arms) for r in rs)
                out.writerow([group,case,label,len(rs),*errors,*compare(rs),bad])
