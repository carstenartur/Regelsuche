"""Verify retained GitHub quality evidence and stage a reference update without writing to the repository."""
import base64, hashlib, json, os, subprocess as s, tempfile, urllib.request, zipfile
from pathlib import Path
REPO="carstenartur/Regelsuche"
PUSH=48000515066
PR=47987206400
ORIGINAL=48001650822
MAIN="ece7b5ed11476dffb4471ea77045261df9d3cfd4"
PR_MERGE="5e8b20a37b9bec5c9f87fce024d145da1dc6df79"
ACCEPTED_TREE="2c30d379cb69416a35e58f09e7c5da4fd222dbbb"
ORIG="caa36f21ef757ee2667f98c400984752e59bc173"
BASE="899d27a2a0506c51976764bcfeb1590a244437bc"
HIST=Path("ai-knowledge/baseline-history/2026-12-08-merged-1541")
ROOT=Path.cwd(); TMP=Path(tempfile.mkdtemp()); OUTPUT=ROOT/"retained-proof-reports"
def gh(path):
 return json.loads(s.check_output(["gh","api","repos/"+REPO+"/"+path]))
def git(*args,data=None,env=None):
 return s.check_output(["git",*map(str,args)],input=data,env=env)
def digest(data):
 return hashlib.sha256(data).hexdigest()
def write(path,data):
 path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)
def jf(path):
 return json.loads(path.read_bytes())
def pretty(value):
 return (json.dumps(value,ensure_ascii=False,indent=2)+"\n").encode()
def fetch_archive(number,tag):
 r=gh("actions/runs/"+str(number)); jobs=gh("actions/runs/"+str(number)+"/jobs?per_page=100")["jobs"]
 a=next(x for x in gh("actions/runs/"+str(number)+"/artifacts?per_page=100")["artifacts"] if x["name"]==tag)
 path=TMP/(str(a["id"])+".zip")
 with path.open("wb") as f:s.run(["gh","api","repos/"+REPO+"/actions/artifacts/"+str(a["id"])+"/zip"],stdout=f,check=True)
 assert a["size_in_bytes"]==path.stat().st_size and a["digest"]=="sha256:"+hashlib.file_digest(path.open("rb"),"sha256").hexdigest()
 return r,jobs,a,zipfile.ZipFile(path)
def accepted(number):
 r,jobs,a,z=fetch_archive(number,"quality-acceptance-evidence")
 assert r["conclusion"]=="success" and any(i["name"]=="Checkout-local ciCheck" and i["conclusion"]=="success" for i in jobs)
 assert all(i["conclusion"] in ("success","skipped") for i in jobs)
 idx=json.loads(z.read("index.json")); expected=MAIN if number==PUSH else PR_MERGE
 assert idx["completeness"]=="COMPLETE" and not idx["problems"]
 assert idx["checkout"]=={"revision":expected,"tree":ACCEPTED_TREE,"trackedChangesPresent":False}
 assert git("rev-parse",MAIN+"^{tree}").decode().strip()==ACCEPTED_TREE
 tracked={path:info.split()[-1].decode() for line in git("ls-tree","-r","-z",MAIN).split(b"\0") if line for info,path in [line.split(b"\t",1)]}
 count=0
 for item in idx["files"]:
  b=z.read(item["path"]);assert len(b)==item["bytes"] and "sha256:"+digest(b)==item["sha256"]
  p=item["sourcePath"].encode()
  if p in tracked:assert hashlib.sha1(b"blob "+str(len(b)).encode()+b"\0"+b).hexdigest()==tracked[p];count+=1
 dest=TMP/str(number)
 for name in ("check","complexity"):write(dest/(name+".json"),z.read("files/build/ai-knowledge/"+name+".json"))
 old=z.read("files/ai-knowledge/complexity-baseline.json");assert old==git("show",MAIN+":ai-knowledge/complexity-baseline.json")
 write(dest/"previous/ai-knowledge/complexity-baseline.json",old)
 meta={"run":number,"event":r["event"],"head":r["head_sha"],"conclusion":r["conclusion"],"jobs":[{"id":j["id"],"name":j["name"],"conclusion":j["conclusion"]} for j in jobs],"artifactId":a["id"],"archiveBytes":a["size_in_bytes"],"archiveSha256":a["digest"][7:],"verifiedIndexFiles":len(idx["files"]),"verifiedTrackedGitBlobs":count,"checkout":idx["checkout"]}
 return dest,meta
main,main_meta=accepted(PUSH); pr,pr_meta=accepted(PR)
assert (pr_meta["verifiedIndexFiles"],pr_meta["verifiedTrackedGitBlobs"])==(294,64)
assert main_meta["verifiedIndexFiles"]>0 and main_meta["verifiedTrackedGitBlobs"]>0
assert main_meta["head"]==MAIN and main_meta["event"]=="push" and pr_meta["event"]=="pull_request" and pr_meta["artifactId"]==16141600150 and pr_meta["archiveSha256"]=="af0259292d4463606817c4ac8af3538a58c9b3ae519c1c1ff1afbda7f91d9712"
r,jobs,a,z=fetch_archive(ORIGINAL,"repository-verification");g=next(j for j in jobs if j["name"]=="Checkout-local Gradle authority")
assert r["head_sha"]==ORIG and r["event"]=="workflow_dispatch" and g["id"]==147259701752 and g["conclusion"]=="failure" and a["id"]==16143518700 and a["digest"]=="sha256:429b795f515b9e80d93872cb73a81ae9b93f32e6586760b6d99140201d4407c0"
rej=TMP/"rejected"
for name in ("complexity","check","metrics-snapshot","trend"):write(rej/(name+".json"),z.read("build/ai-knowledge/"+name+".json"))
rej_meta={"run":ORIGINAL,"event":r["event"],"head":ORIG,"testedTree":git("rev-parse",ORIG+"^{tree}").decode().strip(),"gradleJob":g["id"],"gradleConclusion":g["conclusion"],"artifactId":a["id"],"archiveBytes":a["size_in_bytes"],"archiveSha256":a["digest"][7:]}
assert rej_meta["testedTree"]=="ffe91aec407df3de1100fb9a627dc2a0915c7b40"
# Compile the same four implementation files and retained native projection driver used by the project.
assert git("-C",ROOT/"verify-extractor","rev-parse","HEAD").decode().strip()=="b409bed957c31d63ce7b6ef37205890f0f0ebd9a"
src=ROOT/"verify-extractor/core/src/main/java/org/aiknowledge/core";classes=TMP/"classes";classes.mkdir()
jars=[]
for artifact,ver in [("jackson-annotations","2.23"),("jackson-core","2.23.0"),("jackson-databind","2.23.0")]:
 name=artifact+"-"+ver+".jar";url="https://repo.maven.apache.org/maven2/com/fasterxml/jackson/core/"+artifact+"/"+ver+"/"+name
 data=urllib.request.urlopen(url,timeout=60).read(); expected=urllib.request.urlopen(url+".sha1",timeout=60).read().decode().split()[0]
 assert hashlib.sha1(data).hexdigest()==expected;write(TMP/name,data);jars.append(str(TMP/name))
cp=os.pathsep.join(jars);driver=TMP/"ProjectionDriver.java"
write(driver,git("show",MAIN+":ai-knowledge/baseline-history/2026-11-24-main-f183aedd/ProjectionDriver.java"))
s.run(["javac","--release","17","-cp",cp,"-d",str(classes),*[str(src/(name+".java")) for name in ("TrendAnalyzer","StableIo","JsonSupport","ExtractionOptions")],str(driver)],check=True)
def project(d,reference,tag):
 snapshot=d/(tag+"-snapshot.json");trend=d/(tag+"-trend.json")
 s.run(["java","-cp",str(classes)+os.pathsep+cp,"org.aiknowledge.core.ProjectionDriver",d/"complexity.json",d/"check.json",reference,snapshot,trend],check=True)
 return snapshot.read_bytes(),trend.read_bytes()
old=main/"previous/ai-knowledge"; accept_snapshot,accept_trend=project(main,old,"projected"); pr_snapshot,_=project(pr,old,"projected")
assert pr_snapshot==accept_snapshot and json.loads(accept_trend)["passed"] and json.loads(accept_snapshot)["estimatedContextTokens"]==1073415
original_snapshot,original_trend=project(rej,old,"original")
assert original_snapshot==(rej/"metrics-snapshot.json").read_bytes() and original_trend==(rej/"trend.json").read_bytes()
orig=json.loads(original_trend);assert [v["metric"] for v in orig["violations"]]==["estimatedContextTokens"] and orig["current"]["estimatedContextTokens"]==1080915 and orig["deltas"]["estimatedContextTokens"]["absolute"]==17260
new=TMP/"new/ai-knowledge";write(new/"complexity-baseline.json",accept_snapshot);check,replayed=project(rej,new,"accepted-main")
replay=json.loads(replayed);assert check==original_snapshot and replay["passed"] and replay["deltas"]["estimatedContextTokens"]["absolute"]==7500 and replay["thresholds"]==orig["thresholds"]
history={"accepted-check.json":(main/"check.json").read_bytes(),"accepted-complexity.json":(main/"complexity.json").read_bytes(),"metrics-snapshot.json":accept_snapshot,"accepted-trend-projected.json":accept_trend,"previous-baseline.json":(old/"complexity-baseline.json").read_bytes(),"original-width-check.json":(rej/"check.json").read_bytes(),"original-width-complexity.json":(rej/"complexity.json").read_bytes(),"original-width-trend.json":original_trend,"replayed-width-trend.json":replayed}
previous=json.loads(git("show",BASE+":ai-knowledge/baseline-history/2026-12-08-merged-1539/provenance.json"))
policy={p:digest(git("show",BASE+":"+p)) for p in previous["policySha256"]};assert policy==previous["policySha256"]
history["provenance.json"]=pretty({"accepted":main_meta,"independentPullRequestCheck":pr_meta,"originalGradleRejection":rej_meta,"extractor":previous["extractor"],"policySha256":policy,"reportSha256":{p:digest(b) for p,b in sorted(history.items())}})
history["README.md"]=f"""# Accepted main reference for the shifted-strip width proofs

The [main push after #1541](https://github.com/carstenartur/Regelsuche/actions/runs/{PUSH}) passed with 1,073,415 estimated context tokens at commit {MAIN}. The [independent PR run](https://github.com/carstenartur/Regelsuche/actions/runs/{PR}) tested the identical Git tree and produced the same native snapshot.

| Source | Reference | Estimated tokens | Increase | Outcome |
|---|---|---:|---:|---|
| Accepted main after #1541 | Previous #1539 | 1,073,415 | 9,760 | Passed |
| Original #1544 study | Previous #1539 | 1,080,915 | 17,260 | Exceeded the 15,000-token limit |
| Identical #1544 reports replayed | Accepted main after #1541 | 1,080,915 | 7,500 | Passed |

The accepted main archive contains {main_meta['verifiedIndexFiles']} indexed files. Every size and SHA-256 matches. Its {main_meta['verifiedTrackedGitBlobs']} tracked files also match their Git blobs. Both accepted archives identify clean checkouts. The [provenance](provenance.json) records the commits, jobs, archive digests and policy hashes. The active reference copies the [accepted native snapshot](metrics-snapshot.json) byte for byte.

The [original Gradle job](https://github.com/carstenartur/Regelsuche/actions/runs/{ORIGINAL}/job/{g['id']}) measured the complete study at {ORIG}. Using extractor v0.1.10, the [native projection](../2026-11-24-main-f183aedd/README.md#reproduce-the-native-projection) reproduces its [original rejection](original-width-trend.json) and original snapshot byte for byte against the [previous reference](previous-baseline.json). The [accepted-main replay](replayed-width-trend.json) uses the same original reports. Both comparisons use the 15,000-token, three-radius-unit and ten-normalized-debt-unit thresholds.
""".encode()
patch={str(HIST/p):b for p,b in history.items()}
patch["ai-knowledge/complexity-baseline.json"]=accept_snapshot
doc="docs/ai-knowledge.md"; before=git("show",BASE+":"+doc).decode();heading="## Context-debt trend baseline\n";old_line="The active reference is the 1,063,655-token snapshot"
assert before.count(heading)==before.count(old_line)==1
section="\n### Context reference after the height-polynomial proof (2026-12-08)\n\nThe active reference is the independently accepted main snapshot after #1541, with 1,073,415 estimated context tokens. The original #1544 proof and implementation exceed the previous reference by 17,260 tokens. Replaying the same measurement against the accepted main snapshot gives a 7,500-token increase. [Original reports and native replays](../ai-knowledge/baseline-history/2026-12-08-merged-1541/README.md)\n"
patch[doc]=before.replace(old_line,"The preceding reference was the 1,063,655-token snapshot").replace(heading,heading+section).encode()
for fname,old_text,new_text in [("refinement-submodules.md","Das folgt aus dem Polorbit der größten ungeraden Teilgröße mit unterschiedlicher Multiplizität.","Das folgt aus dem Polorbit der größten ungeraden Teilgröße mit unterschiedlicher Multiplizität. [Beweis der rationalen Unterscheidbarkeit](odd-partition-signatures.md)"),("odd-partition-signatures.md","Die endliche Suche im Prüfer","Die endliche Suche im [Prüfer](verify_odd_partition_signatures.py)")]:
 path="docs/research/shifted-strip-width/"+fname;content=git("show",BASE+":"+path).decode();assert content.count(old_text)==1
 patch[path]=content.replace(old_text,new_text).encode()
env=dict(os.environ,GIT_INDEX_FILE=str(TMP/"index"));git("read-tree",BASE,env=env);entries=[]
for path,b in sorted(patch.items()):
 write(OUTPUT/path,b);blob=git("hash-object","-w","--stdin",data=b).decode().strip()
 git("update-index","--add","--cacheinfo","100644",blob,path,env=env);entries.append({"path":path,"blob":blob,"sha256":digest(b),"bytes":len(b)})
 data=base64.b64encode(b).decode()
 for i in range(0,len(data),6000):print("VERIFIED_PUBLIC_BLOB",blob,i//6000,data[i:i+6000])
tree=git("write-tree",env=env).decode().strip()
manifest={"baseCommit":BASE,"baseTree":git("rev-parse",BASE+"^{tree}").decode().strip(),"tree":tree,"entries":entries}
write(OUTPUT/"manifest.json",pretty(manifest))
print("VERIFIED_PUBLIC_MANIFEST",json.dumps(manifest,separators=(",",":")))
print("Verified complete accepted reports, retained source digests and native projections from both CI events.")

# Check the unchanged 14 paper paths and merge them onto the new proof reference in an isolated Git index.
PAPER="ab63df95985644952ac5a61ad114a8343599a2c0"
author=dict(os.environ,GIT_AUTHOR_NAME="Research verification",GIT_AUTHOR_EMAIL="qualification@localhost",GIT_COMMITTER_NAME="Research verification",GIT_COMMITTER_EMAIL="qualification@localhost")
candidate=git("commit-tree",tree,"-p",BASE,"-m","Locally verified proof reference",env=author).decode().strip()
assert git("merge-base",candidate,PAPER).decode().strip()==ORIG
paper_tree=git("merge-tree","--write-tree",PAPER,candidate).decode().strip()
assert len(paper_tree)==40
def listing(key):
 return {path.decode():(info.split()[0].decode(),info.split()[2].decode()) for line in git("ls-tree","-r","-z",key).split(b"\0") if line for info,path in [line.split(b"\t",1)]}
pt=listing(paper_tree); source=listing(PAPER); proof=listing(tree); before=listing(ORIG);integration=listing(BASE)
expected=sorted(p for p in source.keys()|before.keys() if source.get(p)!=before.get(p))
changed=sorted(p for p in pt.keys()|proof.keys() if pt.get(p)!=proof.get(p))
assert changed==expected and len(changed)==14, (changed,expected)
known={x[1] for aset in (source,before,proof,integration) for x in aset.values()}
paper_entries=[];printed=set()
for path in changed:
 mode,blob=pt[path];paper_entries.append({"path":path,"mode":mode,"type":"blob","sha":blob})
 if blob in known or blob in printed:continue
 data=git("cat-file","blob",blob);print("VERIFIED_NEW_PAPER_CONTENT",path,len(data))
 assert len(data)<1500000 and b"\0" not in data
 enc=base64.b64encode(data).decode()
 for i in range(0,len(enc),6000):print("VERIFIED_PAPER_BLOB",blob,i//6000,enc[i:i+6000])
 printed.add(blob)

# Verify the exact source bodies on the final assembled trees.
study=TMP/"verify_odd_partition_signatures.py"
write(study,git("show",tree+":docs/research/shifted-strip-width/verify_odd_partition_signatures.py"))
s.run(["python3","-I",study],check=True,timeout=60)
pdf_path="verschobene-streifen/shifted-strips-v1.pdf"
checksum=next(row.split()[0] for row in git("show",paper_tree+":docs/forschungsnotizen/SHA256SUMS").decode().splitlines() if row.split()[1]==pdf_path)
assert digest(git("show",paper_tree+":docs/forschungsnotizen/"+pdf_path))==checksum
print("Verified merged proof executable and retained publication PDF checksum",checksum)

paper_manifest={"previousPaperHead":PAPER,"baseTree":tree,"paperTree":paper_tree,"entries":paper_entries,"newBlobs":sorted(printed)}
write(OUTPUT/"paper-manifest.json",pretty(paper_manifest))
print("VERIFIED_PAPER_MANIFEST",json.dumps(paper_manifest,separators=(",",":")))
