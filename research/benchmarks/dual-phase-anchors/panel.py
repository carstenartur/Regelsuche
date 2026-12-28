"""Regenerate the historical subset from the pinned public author dataset."""
import ast, csv, gzip, hashlib, io, json, sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path("scripts/erbench").resolve()))
from prepare import save_matrix, REVISION
source=Path(sys.argv[1]).resolve()
sys.path.insert(0,str(source/"src"))
from benchmark import generate_problems

root=Path("docs/research/erbench/confirmation-20261212/completed")
def sha(data):
    return hashlib.sha256(data).hexdigest()

def table(name):
    meta=json.loads((root/"source-results-manifest.json").read_text())["artifacts"][name+".tsv"]
    data=gzip.decompress((root/meta["retained_file"]).read_bytes())
    if sha(data)!=meta["original_sha256"]:
        raise ValueError(name)
    return {r["id"]:r for r in csv.DictReader(io.StringIO(data.decode()),delimiter="\t") if r["solver"]=="translated"}

keys=sorted(k for k,r in table("availability").items() if not r["passing_ranks"])
native=table("native-results")
assert len(keys)==444 and len(native)==768
with (source/"train.csv").open(newline="",encoding="utf-8") as f:
    rows={r["task_ID"]:r for r in csv.DictReader(f)}
for d in ("train","test"):
    Path("panel",d).mkdir(parents=True,exist_ok=True)
for k in keys:
    case=native[k]
    row=rows[case["task"]]
    np.random.seed((int(case["family"][:8],16)+int(case["seed"]))%2**32)
    spec=dict(expression=row["expression"],support=ast.literal_eval(row["support"]),dtype=row["dtype"])
    problem,=generate_problems([spec],[64],0.,[.5],verbose=False)
    train=Path("panel/train",k+".bin")
    save_matrix(train,problem["X"],problem["y"])
    if sha(train.read_bytes())!=case["train_sha256"]:
        raise ValueError("Historical training data mismatch: "+k)
    save_matrix(Path("panel/test",k+".bin"),problem["X_eval"],problem["y_eval"])
Path("panel/ids").write_text("\n".join(keys)+"\n")
print("444 training matrices verified",REVISION)
