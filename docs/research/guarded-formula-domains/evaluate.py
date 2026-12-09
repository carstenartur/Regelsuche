"""Score a frozen DomainCheck archive on the external matrices.

Usage: PYTHONPATH=/path/to/Regelsuche/scripts/erbench python3 evaluate.py DATA FROZEN_ZIP [OUTPUT]
The archive is read and all training fingerprints checked before external points are loaded.
Rank zero means abstention, which counts as a miss but has no error measurement.
"""
import csv
import hashlib
import io
import json
import math
from pathlib import Path
import sys
import zipfile

import numpy as np
from equations import predict, submission_expression
from external import matrix

PANELS = {"532": 128, "728": 128, "440": 96, "792": 96, "transfer": 256}
ARMS = ("ordinary", "box", "guarded")


def table(raw):
    return list(csv.DictReader(io.StringIO(raw.decode()), delimiter="\t"))


def write(name, data):
    with (OUTPUT / name).open("x", newline="") as out:
        writer = csv.DictWriter(out, fieldnames=data[0].keys(), delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(data)


def hashes(raw):
    return {path: digest for digest, path in (line.split("  ", 1) for line in raw.decode().splitlines())}


def frozen_ranks(archive):
    manifest = hashes(archive.read("frozen.sha256"))
    ranks = {}
    seen = set()
    for tag, count in PANELS.items():
        name = tag + ".tsv"
        raw = archive.read(name)
        assert hashlib.sha256(raw).hexdigest() == manifest[name]
        rows = table(raw)
        panel = {r["id"]: r for r in rows}
        assert len(rows) == len(panel) == count and not (seen & panel.keys())
        assert panel.keys() == {p.stem for p in (DATA / tag / "train").glob("*.bin")}
        for r in rows:
            train = DATA / tag / "train" / (r["id"] + ".bin")
            assert hashlib.sha256(train.read_bytes()).hexdigest() == r["train_sha256"]
            grouped = {}
            for arm in ARMS:
                index, formula = int(r[arm]), r[arm + "_expr"]
                assert bool(formula) == bool(index) and grouped.setdefault(index, formula) == formula
            assert 0 < int(r["ordinary"]) <= int(r["ranked"])
            assert all(0 <= int(r[a]) <= int(r["ranked"]) for a in ARMS)
        seen.update(panel)
        ranks[tag] = panel
    return ranks


def score(formula, x, y, scale):
    if not formula:
        return dict(formula="", hits=0, passed=0, invalid=None, nonfinite=None, extreme=None, rmse=None)
    expr = submission_expression(formula, x.shape[1])
    with np.errstate(all="ignore"):
        v = predict(expr, x)
        finite = np.isfinite(v) if np.isrealobj(v) else np.zeros(len(y), dtype=bool)
        hits = int(np.sum(finite & (np.abs(v - y) <= 1e-8 + 1e-6 * np.abs(y))))
        invalid = int(len(y) - finite.sum())
        rmse = math.inf
        if not invalid:
            error = (v.astype(np.longdouble) - y) / np.longdouble(scale)
            rmse = float(np.sqrt(np.mean(np.square(error))))
    return dict(formula=expr, hits=hits, passed=int(hits == len(y)), invalid=invalid,
                nonfinite=int(invalid > 0), extreme=int(not math.isfinite(rmse) or rmse > 1e6), rmse=rmse)



def evaluate(tag, ranks):
    root = DATA / tag
    meta = json.loads((root / "scoring" / "manifest.json").read_text())
    assert ranks.keys() == meta.keys()
    for key, r in sorted(ranks.items()):
        m = meta[key]
        train = root / "train" / (key + ".bin")
        test = root / "scoring" / (key + ".bin")
        assert hashlib.sha256(train.read_bytes()).hexdigest() == r["train_sha256"] == m["train_sha256"]
        _, t = matrix(train)
        x, y = matrix(test)
        assert len(t) and len(y) and np.isfinite(t).all() and np.isfinite(y).all()
        scale = max(1e-12, float(np.max(np.abs(t - np.median(t)))))
        result = dict(panel=tag, id=key, family=m["family"], task=m["task"], seed=m["seed"],
                      ranked=int(r["ranked"]), size=len(y), test_sha256=hashlib.sha256(test.read_bytes()).hexdigest())
        cache = {}
        for arm in ARMS:
            rank = int(r[arm])
            if rank not in cache:
                cache[rank] = score(r[arm + "_expr"], x, y, scale)
            result[arm] = rank
            result.update({arm + "_" + k: v for k, v in cache[rank].items()})
        yield result


def compare(rows, a, b):
    changed = [r for r in rows if r[a] != r[b]]
    both = [r for r in changed if r[a] and r[b]]
    out = dict(changed=len(changed), both_predicted=len(both),
               became_abstention=sum(bool(r[a]) and not r[b] for r in changed),
               began_predicting=sum(not r[a] and bool(r[b]) for r in changed),
               lower_rmse=sum(r[b+"_rmse"] < r[a+"_rmse"] for r in both),
               higher_rmse=sum(r[b+"_rmse"] > r[a+"_rmse"] for r in both))
    for metric in ("passed", "nonfinite", "extreme"):
        eligible = changed if metric == "passed" else both
        for sign, label in ((1, "added"), (-1, "removed")):
            subset = [r for r in eligible if r[b+"_"+metric] - r[a+"_"+metric] == sign]
            out[metric+"_"+label] = len(subset)
            out[metric+"_"+label+"_families"] = len({r["family"] for r in subset})
    return out


def summarize(rows):
    out = dict(draws=len(rows), families=len({r["family"] for r in rows}),
               ranked=sum(r["ranked"] for r in rows), external_points=sum(r["size"] for r in rows))
    for arm in ARMS:
        issued = [r for r in rows if r[arm]]
        out[arm] = dict(abstained=len(rows)-len(issued), predicted=len(issued),
                        **{k: sum(r[arm+"_"+k] for r in issued) for k in ("passed", "nonfinite", "extreme", "invalid")})
    for a, b in (("ordinary", "box"), ("ordinary", "guarded"), ("box", "guarded")):
        out[a+"_to_"+b] = compare(rows, a, b)
    return out


def main():
    if not __debug__:
        raise RuntimeError("Enable assertions for the pairing and integrity checks.")

    OUTPUT.mkdir()
    with zipfile.ZipFile(sys.argv[2]) as archive:
        ranks = frozen_ranks(archive)
        data = [row for tag, panel in ranks.items() for row in evaluate(tag, panel)]
        assert ranks == frozen_ranks(archive)
    assert len({(r["family"], r["seed"]) for r in data}) == len(data) == 704
    summaries = {"all": summarize(data), "replay": summarize([r for r in data if r["panel"] != "transfer"])}
    summaries.update({tag: summarize([r for r in data if r["panel"] == tag]) for tag in PANELS})
    assert summaries["all"]["families"] == 352 and summaries["all"]["external_points"] == 117056
    write("outcomes.tsv", data)
    write("changed.tsv", [r for r in data if len({r[a] for a in ARMS}) > 1])
    with (OUTPUT / "summary.json").open("x") as stream:
        json.dump(summaries, stream, indent=2)
        stream.write("\n")
    print(json.dumps(summaries["all"], indent=2))


if __name__ == "__main__":
    DATA = Path(sys.argv[1])
    OUTPUT = Path(sys.argv[3] if len(sys.argv) > 3 else "results")
    main()
