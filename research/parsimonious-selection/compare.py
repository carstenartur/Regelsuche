"""Audit two sets of shared-profile predictions. Run with PYTHONPATH including scripts/erbench."""
from collections import Counter
from concurrent.futures import ProcessPoolExecutor
import csv
import hashlib
import json
from pathlib import Path
import signal
import statistics
import subprocess
import sys

import numpy as np
from equations import predict
from external import matrix
from prepare import upstream
from score import score, timeout

ARMS = ("before", "after")
N = 256
PANEL = Path("panel")


def read(path):
    with path.open(newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def write(path, rows):
    with path.open("x", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=rows[0], delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def verify():
    subprocess.run(["sha256sum", "--quiet", "-c", "frozen.sha256"], check=True)
    frozen = {line.split("  ", 1)[1] for line in Path("frozen.sha256").read_text().splitlines()}
    keys = sorted(p.stem for p in (PANEL / "train").glob("*.bin"))
    assert len(keys) == N
    fits = {}
    for arm in ARMS:
        assert arm + ".tsv" in frozen
        rows = read(Path(arm + ".tsv"))
        assert len(rows) == N and sorted(r["id"] for r in rows) == keys
        fits[arm] = {r["id"]: r for r in rows}
    pairs = {}
    for key in keys:
        digest = hashlib.sha256((PANEL / "train" / (key + ".bin")).read_bytes()).hexdigest()
        pair = {}
        order = {}
        for arm in ARMS:
            row = fits[arm][key]
            assert row["solver"] == "shared" and row["train_sha256"] == digest
            rank = 0
            if row["status"] == "ok":
                path = Path(arm + "-portfolio") / (key + ".bin.tsv")
                assert str(path) in frozen
                portfolio = read(path)
                assert all(r["selected"] in ("0", "1") for r in portfolio)
                selected = [(i, r["expression"]) for i, r in enumerate(portfolio, 1) if r["selected"] == "1"]
                assert len(selected) == 1 and selected[0][1] == row["expression"]
                rank = selected[0][0]
                order[arm] = [(r["family"], r["expression"]) for r in portfolio]
            pair[arm] = {**row, "arm": arm, "selected_rank": rank, "ranked": len(order.get(arm, []))}
        verified = len(order) == 2
        if verified:
            assert order["before"] == order["after"], key
        pair["verified"] = int(verified)
        pairs[key] = pair
    print("Frozen files", len(frozen), "draws", len(pairs), "equal rankings", sum(p["verified"] for p in pairs.values()),
          "changed expressions", sum(p["before"]["expression"] != p["after"]["expression"] for p in pairs.values()))
    for arm in ARMS:
        print(arm, Counter(r["status"] for r in fits[arm].values()),
              "ranked", sum(p[arm]["ranked"] for p in pairs.values()),
              "seconds", round(sum(float(r["fit_seconds"]) for r in fits[arm].values()), 6))
    return pairs


def evaluate(job):
    from metrics import recovery
    signal.signal(signal.SIGALRM, timeout)
    key, pair, entry = job
    assert entry["train_sha256"] == pair["before"]["train_sha256"]
    _, train = matrix(PANEL / "train" / (key + ".bin"))
    x, y = matrix(PANEL / "scoring" / (key + ".bin"))
    scale = max(1e-12, np.max(np.abs(train - np.median(train))))
    cache = {}
    results = []
    for arm in ARMS:
        row = pair[arm]
        signature = (row["status"], row["expression"])
        if signature not in cache:
            result = score(row, entry, x, y, recovery)
            rmse, invalid = float("inf"), len(y)
            if result["status"] == "ok":
                with np.errstate(all="ignore"):
                    yp = np.broadcast_to(predict(result["expression"], x), y.shape)
                    if np.isrealobj(yp):
                        invalid = int(len(y) - np.isfinite(yp).sum())
                        if not invalid:
                            residual = (yp.astype(np.longdouble) - y) / np.longdouble(scale)
                            rmse = float(np.sqrt(np.mean(np.square(residual))))
            result.update(scaled_rmse=rmse, extreme=int(not np.isfinite(rmse) or rmse > 1e6),
                          nonfinite=int(invalid > 0), invalid_points=invalid, external_rows=len(y))
            cache[signature] = result
        result = dict(cache[signature])
        for field in ("arm", "selected_rank", "ranked", "startup_seconds", "fit_seconds"):
            result[field] = row[field]
        results.append(result)
    a, b = results
    comparison = dict(id=key, family=a["family"], task=a["task"], seed=a["seed"],
                      ranking_verified=pair["verified"], changed=int(pair["before"]["expression"] != pair["after"]["expression"]))
    for r in results:
        for field in ("status", "ranked", "selected_rank", "extrapolation", "recovery", "relation", "extreme", "nonfinite"):
            comparison[r["arm"] + "_" + field] = r[field]
    return results, comparison


def summarize(scores, comparisons):
    data = {"draws": N, "families": len({r["family"] for r in comparisons}),
            "ranking_verified": sum(r["ranking_verified"] for r in comparisons),
            "changed": sum(r["changed"] for r in comparisons)}
    assert data["families"] == N // 2
    for arm in ARMS:
        group = [r for r in scores if r["arm"] == arm]
        timings = [float(r["fit_seconds"]) for r in group]
        data[arm] = dict(status=Counter(r["status"] for r in group),
                         ranked=sum(r["ranked"] for r in group),
                         diagnostics=Counter(r["diagnostic"] for r in group if r["diagnostic"]),
                         relation=Counter(r["relation"] for r in group),
                         fit_seconds_total=round(sum(timings), 6), fit_seconds_median=statistics.median(timings),
                         fit_seconds_max=max(timings), startup_seconds_total=round(sum(float(r["startup_seconds"]) for r in group), 6),
                         invalid_points=sum(r["invalid_points"] for r in group),
                         external_rows=sum(r["external_rows"] for r in group))
    for metric in ("extrapolation", "recovery", "extreme", "nonfinite"):
        for arm in ARMS:
            data[arm][metric] = sum(r[arm + "_" + metric] for r in comparisons)
        for label, direction in (("gain", 1), ("loss", -1)):
            cases = [r for r in comparisons if r["after_" + metric] - r["before_" + metric] == direction]
            data.setdefault("pairs", {}).setdefault(metric, {}).update({
                label: len(cases), "families_" + label: len({r["family"] for r in cases}), label + "_ids": [r["id"] for r in cases]})
    return data


def main():
    if not __debug__:
        raise RuntimeError("Run with assertions enabled")
    pairs = verify()
    if sys.argv[1:] == ["verify"]:
        return
    assert sys.argv[1] == "score" and Path("FROZEN").is_file()
    upstream(Path(sys.argv[2]))
    manifest = json.loads((PANEL / "scoring" / "manifest.json").read_text())
    assert pairs.keys() == manifest.keys()
    families = {r["family"] for r in manifest.values()}
    assert len(families) == 128
    if Path("families.sha256").is_file():
        assert sorted(families) == Path("families.sha256").read_text().splitlines()
    assert Counter((r["family"], r["seed"]) for r in manifest.values()) == Counter((f, seed) for f in families for seed in (41871, 99173))
    scores, comparisons = [], []
    jobs = ((key, pair, manifest[key]) for key, pair in pairs.items())
    with ProcessPoolExecutor(4) as pool:
        for results, comparison in pool.map(evaluate, jobs):
            scores.extend(results)
            comparisons.append(comparison)
    write(Path("scores.tsv"), scores)
    write(Path("comparison.tsv"), comparisons)
    summary = json.dumps(summarize(scores, comparisons), indent=2, sort_keys=True) + "\n"
    Path("summary.json").write_text(summary)
    print(summary)


if __name__ == "__main__":
    main()
