import sys, csv, collections
path=sys.argv[1]
rows=list(csv.reader(open(path),delimiter="\t"))
assert len(rows)==len(set(r[0] for r in rows))==(444 if "history" in path else 240)
assert all(len(r)==10 and {r[2],r[6]}<={"true","false"} for r in rows)
def report(group,rows):
    a={r[0] for r in rows if r[2]=="true"}
    b={r[0] for r in rows if r[6]=="true"}
    print(path,group,len(rows),"wide",len(a),"dual",len(b),"gains",len(b-a),"losses",len(a-b),
          "cpu_seconds",*(round(sum(int(r[i]) for r in rows)/1e9,3) for i in [4,8]),
          "work",*(sum(int(r[i]) for r in rows) for i in [3,7]))
    if a-b: print("loss ids",sorted(a-b))
report("all",rows)
if "families" in path:
    for family in sorted({r[0].split("-")[0] for r in rows}):
        report(family,[r for r in rows if r[0].startswith(family+"-")])
for i in [5,9]:
    print(collections.Counter(r[i] for r in rows))
