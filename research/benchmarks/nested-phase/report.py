import sys, csv, collections, statistics
path=sys.argv[1]
rows=list(csv.reader(open(path),delimiter="\t"))
assert len(rows)==len(set(r[0] for r in rows))==(444 if "history" in path else 360)
assert all(len(r)==20 and {r[2],r[8],r[14]}<={"true","false"} for r in rows)
def report(group,rows):
    hits=[{r[0] for r in rows if r[i]=="true"} for i in [2,8,14]]
    print(path,group,len(rows),"hits",*[len(a) for a in hits],
          "vsWide",*[(len(a-hits[0]),len(hits[0]-a)) for a in hits[1:]],
          "vsDual",len(hits[2]-hits[1]),len(hits[1]-hits[2]),
          "cpu",*(round(sum(int(r[i]) for r in rows)/1e9,3) for i in [5,11,17]))
    if group=="all":
        print("work",*[sum(int(r[i]) for r in rows) for i in [3,9,15]],
              "fit",*[sum(int(r[i]) for r in rows) for i in [4,10,16]])
        for i in [6,12,18]: print(collections.Counter(r[i] for r in rows))
        for a in hits[1:]:
            print("lost",sorted(hits[0]-a))
            if "history" in path:print("gained",sorted(a-hits[0]))
    if "nois" in group:
        print(group,"median_rmse",*[statistics.median(float(r[i]) for r in rows) for i in [7,13,19]],
            "rmse_le_1e-4",*[sum(float(r[i])<=1e-4 for r in rows) for i in [7,13,19]])
report("all",rows)
if "families" in path:
    for family in sorted({r[0].rsplit("-",2)[0] for r in rows}):
        report(family,[r for r in rows if r[0].rsplit("-",2)[0]==family])
