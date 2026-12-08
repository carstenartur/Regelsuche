import hashlib, json, subprocess
def g(*args):
 return subprocess.check_output(["git",*args])
def tree(commit):
 return g("rev-parse",commit+"^{tree}").decode().strip()
def ls(c):
 result={}
 for entry in g("ls-tree","-r","-z",c).split(b"\0"):
  if entry:
   meta,name=entry.split(b"\t",1); result[name.decode()]=meta.decode()
 return result
def diff(a,b):
 return {k for k in a.keys()|b.keys() if a.get(k)!=b.get(k)}
base="2690e00482f540e6691244b50d751bd7e278af73"
main="d4525b9ced592740468498b607736e90e36ab897"
prev="7d64d86034bc261f77ed729b4e80e1b7345e1881"
original="3526c0aa14e31b10d5e11e975f2d024c85d51008"
a="ca7589294c512aa059cad8cdd4882c3bf12a5c78"
b="37ed2677d1a16186c6c33b4bdbf339f924545792"
c="1002e83c7e4309e883895facb7e6bd5287f21460"
oldb="4f8cdbc6bab66f48076674fc64abd957daabde4e"
oldc="67207d286c2746a04591d24b6db3e5a7437ed526"
assert tree(a)=="c948a1a8cd0ff18678cbfeffd56c1985c39d1bd8" and tree(b)=="bf86497c0f9f9df6c44e85d4060c1c8444193249" and tree(c)=="7b60caea660f6fcd6c5604c8f2214e94e6cc8e66"
assert g("merge-tree","--write-tree",main,prev).decode().strip()==tree(original)
assert g("merge-tree","--write-tree",main,a).decode().strip()==tree(a)
assert g("merge-tree","--write-tree",a,b).decode().strip()==tree(b)
assert g("merge-tree","--write-tree",b,c).decode().strip()==tree(c)
tables={key:ls(key) for key in (base,main,prev,original,a,b,c,oldb,oldc)}
def evidence(p):
 return p.startswith("ai-knowledge/") or p=="docs/ai-knowledge.md"
mchanges=diff(tables[base],tables[main]);sc=diff(tables[base],tables[prev]);assert len(mchanges)==22 and len(sc)==16 and not mchanges&sc
assert {p for p in diff(tables[main],tables[a]) if not evidence(p)}==sc
assert all(tables[a][p]==tables[prev][p] for p in sc)
assert all(tables[a][p]==tables[main][p] for p in mchanges)
proof=diff(tables[prev],tables[oldb]);newproof=diff(tables[a],tables[b])
assert {p for p in proof if not evidence(p)}=={p for p in newproof if not evidence(p)}
assert all(tables[b][p]==tables[oldb][p] for p in proof if not evidence(p))
paper=diff(tables[oldb],tables[oldc]);assert len(paper)==14 and diff(tables[b],tables[c])==paper
assert all(tables[c][p]==tables[oldc][p] for p in paper)
assert tables[a]["ai-knowledge/complexity-baseline.json"]==tables[oldb]["ai-knowledge/complexity-baseline.json"]==tables[c]["ai-knowledge/complexity-baseline.json"]
assert not any(p.startswith(".github/") for p in diff(tables[main],tables[a])|diff(tables[a],tables[b])|diff(tables[b],tables[c]))
pdf=g("show",c+":docs/forschungsnotizen/verschobene-streifen/shifted-strips-v1.pdf");assert hashlib.sha256(pdf).hexdigest()=="f324ad6dc161667deee5e0e2af526684cb96ec6b87147ce15f175f82724c5149"
print(json.dumps({"integrated_main_paths":len(mchanges),"interpolation_scientific_paths":len(sc),"width_scientific_paths":len([p for p in newproof if not evidence(p)]),"paper_paths":len(paper),"interpolation_reference_paths":len(diff(tables[original],tables[a])),"pdfSha256":hashlib.sha256(pdf).hexdigest()}))

validation="ea65fc3e6fcd5bcca39d92cf174763fddf24a5a8"
newheads=["ce127d230741a2d0ffeff8f61d3d081ac19b270c","47da16e34873612b399b508aa7701b1c5fc0e932","712f5b05a10d67a519a2ca69c9ca58fa3de55e5f"]
newtrees=["81678165478bb8acc16c6a3d12be843e02fe293b","7ea37127a3881f0dc5686fda1cd1901220eb9935","8fb95cafe77fd5d00a5334fdb923316261e13a3f"]
oldheads=[a,b,c];four=diff(ls(validation),ls(main));assert len(four)==4
for prevhead,nexthead,nt in zip(oldheads,newheads,newtrees):
 assert tree(nexthead)==nt and g("merge-tree","--write-tree",validation,prevhead).decode().strip()==nt
 assert diff(ls(prevhead),ls(nexthead))==four
 assert all(ls(nexthead)[f]==ls(validation)[f] for f in four)
for older,newer,olderbase,newbase in zip(oldheads,newheads,[main,a,b],[validation,newheads[0],newheads[1]]):
 left,right=ls(older),ls(newer)
 paths=diff(ls(olderbase),left)
 assert diff(ls(newbase),right)==paths and not four&paths
 assert all(left.get(f)==right.get(f) for f in paths)
print(json.dumps({"validation_main":validation,"validation_paths":len(four),"interpolation_scientific_paths":len(sc),"width_scientific_paths":len([p for p in newproof if not evidence(p)]),"paper_paths":len(paper),"trees":newtrees},sort_keys=True))

newmain="1f25db249eabf36ff880089037759a0900156fca"
updatedheads=["fb44fd8b5d3240f7ff2fbdb07da70b51df3aee1f","eafdffb814083b5113e33a0a0ef09e38f08b2008","50816386483722a40b57997824d9f6125dfccce6"]
updatedtrees=["41738c6e8f79033b0d11c1bccb13c47558a1fe58","361400b32af8e7f34a4e22dca875904873b789ea","71c299089b2fc5847cd9ea5fc064f9ca90d5f38b"]
changes=diff(ls(validation),ls(newmain));assert len(changes)==41
assert ".github/workflows/gradle.yml" in changes and "scripts/verify-solver-ir-evidence.py" in changes
for oldhead,newhead,newtree,oldbase,newbase in zip(newheads,updatedheads,updatedtrees,[validation,*newheads[:2]],[newmain,*updatedheads[:2]]):
 assert tree(newhead)==newtree and g("merge-tree","--write-tree",newmain,oldhead).decode().strip()==newtree
 before,after,mainpaths=ls(oldhead),ls(newhead),ls(newmain); scientific=diff(ls(oldbase),before)
 assert diff(before,after)==changes and not changes&scientific and diff(ls(newbase),after)==scientific
 assert all(mainpaths.get(f)==after.get(f) for f in changes) and all(before.get(f)==after.get(f) for f in scientific)
print(json.dumps({"merged_main":newmain,"merged_main_paths":len(changes),"research_paths_including_evidence":[len(diff(ls(old),ls(new))) for old,new in zip([newmain,*updatedheads[:2]],updatedheads)],"exact_native_trees":updatedtrees},sort_keys=True))

oldmain="5562f9b48c5797d570f1791474f3bd317ff87f74"
oldpaper="54fcae2ad2fca7286eea7594753bcdb748dc8062"
newmain="3deeb363f4ca12fc912cd9456ec13eb6e92169b3"
newpaper="3a6381511017d4cec8ce8419ebed45071c2f8b4d"
testmerge="9f4b45756e5c7c9926ab80cd9dd06fc2a9aae299"
expected_tree="324d016011724fb5a2af005424e2399843f14c49"
strategy="docs/research/strategies.md"
oldroot=ls(oldmain); original=ls(oldpaper); newroot=ls(newmain); combined=ls(newpaper)
paper=diff(oldroot,original); incoming=diff(oldroot,newroot); shared=paper&incoming
assert len(paper)==14 and len(incoming)==44 and shared=={strategy}
assert diff(newroot,combined)==paper and diff(original,combined)==incoming
assert all(combined.get(k)==original.get(k) for k in paper-shared)
assert all(combined.get(k)==newroot.get(k) for k in incoming-shared)
def paper_edits(base, result):
 lines=g("diff","--unified=0",base,result,"--",strategy).decode().splitlines()
 return [line for line in lines if line.startswith(("+","-")) and not line.startswith(("+++","---"))]
oldedits=paper_edits(oldmain,oldpaper); newedits=paper_edits(newmain,newpaper)
assert oldedits==newedits and len(oldedits)==2 and all(s.startswith("+") for s in oldedits)
assert g("merge-tree","--write-tree",newmain,oldpaper).decode().strip()==expected_tree==tree(newpaper)==tree(testmerge)
assert g("show","-s","--format=%P",testmerge).decode().strip().split()==[newmain,newpaper]
pdf=g("show",newpaper+":docs/forschungsnotizen/verschobene-streifen/shifted-strips-v1.pdf")
assert hashlib.sha256(pdf).hexdigest()=="f324ad6dc161667deee5e0e2af526684cb96ec6b87147ce15f175f82724c5149"
print(json.dumps({"main":newmain,"head":newpaper,"candidate":testmerge,"nativeTree":expected_tree,"incomingMainPaths":len(incoming),"manuscriptPaths":len(paper),"unchangedManuscriptBlobs":len(paper-shared),"additionsInStrategyIndex":len(newedits),"pdfSha256":hashlib.sha256(pdf).hexdigest()},sort_keys=True))
