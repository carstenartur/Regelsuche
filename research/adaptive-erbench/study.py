"""Fixed study configuration and evidence checks; contains no reference equations."""
import csv
import hashlib
import json
from pathlib import Path
import subprocess
import sys

REPO = Path(__file__).resolve().parents[3]
SCRIPTS = REPO / "scripts/erbench"
sys.path.insert(0, str(SCRIPTS))
ARMS = ("joint", "shared", "integrated-1", "integrated-5", "integrated-45")
BUDGETS = {"integrated-1": [1000, 64, 128, 2],
           "integrated-5": [5000, 256, 256, 3],
           "integrated-45": [45000, 1024, 512, 3]}
SEGMENTS = {"regression": ((532, 64), (728, 64), (440, 48), (792, 8), (864, 16), (1040, 24)),
            "fresh": ((488, 12), (596, 4), (1064, 1))}
COUNTS = {"regression": 448, "fresh": 34, "controls": 96}


def sha(path):
    digest = hashlib.sha256()
    with Path(path).open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def read_table(path):
    with Path(path).open(newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def write_table(path, rows):
    if not rows:
        raise ValueError("cannot write an untyped empty table")
    with Path(path).open("x", newline="") as stream:
        out = csv.DictWriter(stream, fieldnames=rows[0], delimiter="\t", lineterminator="\n")
        out.writeheader()
        out.writerows(rows)


def write_json(path, value):
    with Path(path).open("x") as stream:
        json.dump(value, stream, indent=2, sort_keys=True, allow_nan=False)
        stream.write("\n")


def source_freeze(path):
    value = json.loads(Path(path).read_text())
    if value["arms"] != list(ARMS) or value["budgets"] != BUDGETS:
        raise ValueError("source freeze does not match registered arms and budgets")
    for name, digest in value["files"].items():
        if sha(name) != digest:
            raise ValueError("frozen source/build changed: " + name)
    return value


def training_ids(work):
    plan = json.loads((work / "panel.json").read_text())
    ids = sorted(p.stem for p in (work / "panel/train").glob("*.bin"))
    if len(ids) != COUNTS[plan["panel"]] or ids != sorted(plan["ids"]):
        raise ValueError("missing or additional training matrix")
    return plan, ids


def evidence_paths(work):
    paths = []
    for arm in ARMS:
        paths.append(work / (arm + ".tsv"))
        for folder in ("portfolio", "trace"):
            paths.extend(sorted((work / arm / folder).glob("*")))
    return paths


def verify(work):
    work = Path(work)
    manifest = json.loads((work / "frozen.json").read_text())
    source_freeze(manifest["source_freeze"])
    if sha(manifest["source_freeze"]) != manifest["source_freeze_sha256"]:
        raise ValueError("source freeze manifest changed")
    plan, ids = training_ids(work)
    if manifest["arms"] != list(ARMS) or manifest["ids"] != ids:
        raise ValueError("incomplete frozen Cartesian product")
    current = {str(p.relative_to(work)) for p in evidence_paths(work)}
    if current != set(manifest["evidence"]):
        raise ValueError("evidence file set changed")
    for group in ("evidence", "training"):
        for name, digest in manifest[group].items():
            if sha(work / name) != digest:
                raise ValueError("frozen file changed: " + name)
    if sha(work / "panel.json") != manifest["panel_sha256"]:
        raise ValueError("panel specification changed")
    fits = {}
    for arm in ARMS:
        rows = read_table(work / (arm + ".tsv"))
        if len(rows) != len(ids) or sorted(r["id"] for r in rows) != ids:
            raise ValueError("missing or duplicate prediction: " + arm)
        fits[arm] = {r["id"]: r for r in rows}
        for key, row in fits[arm].items():
            if row["solver"] != arm or row["train_sha256"] != manifest["training"][f"panel/train/{key}.bin"]:
                raise ValueError("wrong solver or training hash")
            if row["status"] == "ok":
                for suffix in (f"portfolio/{key}.tsv.gz", f"trace/{key}.json"):
                    if f"{arm}/{suffix}" not in manifest["evidence"]:
                        raise ValueError("successful fit lacks frozen evidence")
    return plan, ids, fits


def git_revision(root):
    return subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
