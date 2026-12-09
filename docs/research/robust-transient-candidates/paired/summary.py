from csv import DictReader
from statistics import median
from math import isfinite
from collections import Counter
with open("paired.tsv") as file:
    rows=list(DictReader(file,delimiter="\t"))
assert len(rows)==len(set((r["case"],r["seed"]) for r in rows))==64
methods=["HUBER","EVENT","REFERENCE"]
counts=["other_count","event_count","confirmed_count"]
assert all(isfinite(float(r[k])) for r in rows for k in methods)
def pairs(rs,base):
    x=[(float(r["REFERENCE"]),float(r[base])) for r in rs]
    w=sum(a+1e-10<b for a,b in x)
    l=sum(b+1e-10<a for a,b in x)
    return f"{w}/{len(x)-w-l}/{l}"
print("case","HUBER","EVENT","REFERENCE","vs_EVENT","vs_HUBER","other_count","event_count","confirmed_count",sep="\t")
for case in [*dict.fromkeys(r["case"] for r in rows),"ALL"]:
    rs=[r for r in rows if r["case"]==case or case=="ALL"]
    print(case,*(f"{median(float(r[k]) for r in rs):.6f}" for k in methods),
          pairs(rs,"EVENT"),pairs(rs,"HUBER"),
          *(",".join(f"{n}x{a}" for a,n in sorted(Counter(r[k] for r in rs).items())) for k in counts),sep="\t")
