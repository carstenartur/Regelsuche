import base64, hashlib, io, json, os, subprocess as s, tempfile, urllib.request, zipfile
from pathlib import Path
REPO="carstenartur/Regelsuche"
RUN=48064572806; JOB=147471100598; AID=16167564590
SHA="53ec7ae7a06390830fa110bd77e2e8b32d525d8789f953026f377dc3142ceb54"
SOURCE="3526c0aa14e31b10d5e11e975f2d024c85d51008"; TREE="95cdcac3c9f25a6bdcd2654debf5b41dfb241eeb"
ACCEPTED_PACKAGE="4f8cdbc6bab66f48076674fc64abd957daabde4e"
MAIN=SOURCE;ROOT=Path.cwd();TMP=Path(tempfile.mkdtemp())
def gh(path):
 return s.check_output(["gh","api","repos/"+REPO+"/"+path])
def git(*args,data=None,env=None):
 return s.check_output(["git",*map(str,args)],input=data,env=env)
def write(path,data):
 path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(data)
def digest(data):
 return hashlib.sha256(data).hexdigest()
def pretty(data):
 return (json.dumps(data,ensure_ascii=False,indent=2)+"\n").encode()
assert git("rev-parse",SOURCE+"^{tree}").decode().strip()==TREE
meta=json.loads(gh("actions/runs/"+str(RUN)));assert meta["conclusion"]=="failure" and meta["event"]=="push" and meta["head_sha"]=="617d608634f0a022e06b87151e814cde58b1b31a"
jobs=json.loads(gh("actions/runs/"+str(RUN)+"/jobs?per_page=100"))["jobs"];assert len(jobs)==1 and jobs[0]["id"]==JOB and [x["name"] for x in jobs[0]["steps"] if x["conclusion"]=="failure"]==["Run the native checkout-local context check"]
artifact=next(x for x in json.loads(gh("actions/runs/"+str(RUN)+"/artifacts?per_page=100"))["artifacts"] if x["id"]==AID)
blob=gh("actions/artifacts/"+str(AID)+"/zip"); assert len(blob)==artifact["size_in_bytes"]==9168 and digest(blob)==artifact["digest"][7:]==SHA
rejected=TMP/"original"
with zipfile.ZipFile(io.BytesIO(blob)) as z:
 for name in ("complexity","check","metrics-snapshot","trend"):
  match=[p for p in z.namelist() if p.endswith("ai-knowledge/"+name+".json")];assert len(match)==1
  write(rejected/(name+".json"),z.read(match[0]))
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

old=TMP/"old/ai-knowledge";new=TMP/"new/ai-knowledge"
write(old/"complexity-baseline.json",git("show",SOURCE+":ai-knowledge/complexity-baseline.json"))
active=git("show",ACCEPTED_PACKAGE+":ai-knowledge/complexity-baseline.json")
write(new/"complexity-baseline.json",active)
path="ai-knowledge/baseline-history/2026-12-08-merged-1541/"
p=json.loads(git("show",ACCEPTED_PACKAGE+":"+path+"provenance.json"))
assert active==git("show",ACCEPTED_PACKAGE+":"+path+"metrics-snapshot.json") and json.loads(active)["estimatedContextTokens"]==1073415
assert p["accepted"]["archiveSha256"]=="7fae95534587ae916f01896e7d4689ea6aa61be5791111b01edb6775f413adbf"
for pol,val in p["policySha256"].items():assert digest(git("show",SOURCE+":"+pol))==val
snapshot,trend=project(rejected,old,"verify-original")
assert snapshot==(rejected/"metrics-snapshot.json").read_bytes() and trend==(rejected/"trend.json").read_bytes()
tx=json.loads(trend);print("ORIGINAL_TREND",json.dumps(tx,separators=(",",":")),flush=True)
assert not tx["passed"] and len(tx["violations"])==1 and tx["violations"][0]["metric"]=="estimatedContextTokens" and tx["baseline"]["estimatedContextTokens"]==1063655
same,rerun=project(rejected,new,"accepted");up=json.loads(rerun)
assert snapshot==same and up["passed"] and not up["violations"] and up["thresholds"]==tx["thresholds"]
parts={"original-integrated-interpolation-check.json":(rejected/"check.json").read_bytes(),"original-integrated-interpolation-complexity.json":(rejected/"complexity.json").read_bytes(),"original-integrated-interpolation-snapshot.json":snapshot,"original-integrated-interpolation-trend.json":trend,"replayed-integrated-interpolation-trend.json":rerun}
prov={"accepted":p["accepted"],"independentPullRequestCheck":p["independentPullRequestCheck"],"extractor":p["extractor"],"policySha256":p["policySha256"],"combinedSource":{"revision":SOURCE,"tree":TREE,"main":"d4525b9ced592740468498b607736e90e36ab897","previousInterpolation":"7d64d86034bc261f77ed729b4e80e1b7345e1881","originalGradleTask":":ai-knowledge-verification:aiKnowledgeCheck","workflow":RUN,"job":JOB,"artifact":AID,"archiveBytes":len(blob),"archiveSha256":SHA},"reportSha256":{k:digest(v) for k,v in sorted(parts.items())}}
parts["integrated-interpolation-provenance.json"]=pretty(prov)
manifest={"source":SOURCE,"tree":TREE,"baseline":tx["baseline"]["estimatedContextTokens"],"current":tx["current"]["estimatedContextTokens"],"oldIncrease":tx["deltas"]["estimatedContextTokens"]["absolute"],"newBaseline":up["baseline"]["estimatedContextTokens"],"newIncrease":up["deltas"]["estimatedContextTokens"]["absolute"],"threshold":up["thresholds"]["maxContextTokenIncrease"],"radius":up["current"]["conceptRadius"],"debt":up["current"]["aiContextDebt"],"files":[]}
for name,data in sorted(parts.items()):
 sha=git("hash-object","--stdin",data=data).decode().strip();manifest["files"].append({"name":name,"sha":sha,"bytes":len(data)})
 payload=base64.b64encode(data).decode()
 for i in range(0,len(payload),6000):print("INTERPOLATION_BLOB",sha,i//6000,payload[i:i+6000],flush=True)
print("INTERPOLATION_MANIFEST",json.dumps(manifest,separators=(",",":")),flush=True)
