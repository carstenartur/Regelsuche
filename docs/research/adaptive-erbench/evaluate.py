"""Score only frozen choices, using Java prediction vectors for numerical outcomes."""
import argparse
from collections import Counter, defaultdict
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache
import csv
import gzip
import json
import math
import os
from pathlib import Path
import signal
import statistics
import struct

os.environ.setdefault("SYMPY_GROUND_TYPES", "python")
os.environ.setdefault("OPENBLAS_NUM_THREADS", "1")
os.environ.setdefault("OMP_NUM_THREADS", "1")
import numpy as np
import sympy as sp

from study import ARMS, read_table, sha, verify, write_json, write_table
from equations import submission_expression
from external import matrix
from prepare import upstream
from score import score, timeout
from pack import correction_members, scoring_members


def initialize(source):
    upstream(source)
    signal.signal(signal.SIGALRM, timeout)


def candidate_rows(work, arm, key):
    path = work / arm / "portfolio" / (key + ".tsv.gz")
    if not path.is_file():
        return []
    with gzip.open(path, "rt", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def vector(path, count):
    data = path.read_bytes()
    if len(data) != 4 + 8 * count or struct.unpack(">i", data[:4])[0] != count:
        raise ValueError("invalid Java prediction vector")
    return np.frombuffer(data[4:], dtype=">f8").astype(float)


def evaluate_draw(job):
    from metrics import recovery
    work, key, entry, fits, native_status = job
    x, y = matrix(work / "panel/scoring" / (key + ".bin"))
    _, train = matrix(work / "panel/train" / (key + ".bin"))
    wide_train = train.astype(np.longdouble)
    scale = max(np.longdouble("1e-12"), np.max(np.abs(wide_train - np.median(wide_train))))
    @lru_cache(maxsize=None)
    def normalize(raw):
        try:
            return submission_expression(raw, x.shape[1])
        except (ArithmeticError, KeyError, TypeError, ValueError, SyntaxError):
            return None
    cache, results, candidates = {}, [], []
    for arm in ARMS:
        row = fits[arm]
        scoring_row = {key: value for key, value in row.items() if key != "diagnostic"}
        if row["train_sha256"] != entry["train_sha256"]:
            raise ValueError("changed training/scoring association")
        symbolic = entry["expression"] is not None
        converted = (normalize(row["expression"]) or row["expression"]) if row["status"] == "ok" else ""
        signature = (row["status"], converted)
        if symbolic:
            if signature not in cache:
                cache[signature] = score(scoring_row, entry, x, y, recovery)
            result = dict(cache[signature])
            result["export_extrapolation"] = result.pop("extrapolation")
        else:
            result = dict(task=entry["task"], family=entry["family"], seed=entry["seed"], **scoring_row,
                          recovery="", relation="not_applicable", diagnostic="", export_extrapolation="")
        # A shared symbolic assessment does not share ranks, complexity, cost or diagnostics of fitting.
        for field, value in row.items():
            if field not in ("expression", "status", "diagnostic"):
                result[field] = value
        result.update(fit_status=row["status"], fit_diagnostic=row.get("diagnostic", ""), symbolic_applicable=int(symbolic),
                      chosen_rank=int(row["selected_rank"] or 0), java_complexity=int(row["complexity"] or 0),
                      fitted_parameters=int(row["parameters"] or 0), native_status="unavailable",
                      numerical=0, nonfinite="", extreme="", scaled_rmse="", invalid_points="", external_rows=len(y))
        portfolio = candidate_rows(work, arm, key)
        native_path = work / "native" / arm / (key + ".tsv")
        arm_native_status = native_status.get("arm_status", {}).get(arm, native_status["status"])
        native_rows = read_table(native_path) if arm_native_status == "ok" and native_path.is_file() else []
        if native_rows and len(native_rows) != len(portfolio):
            raise ValueError("native candidate count differs from frozen ranking")
        selected = [(i, r) for i, r in enumerate(portfolio, 1) if r["selected"] == "1"]
        if row["status"] == "ok" and (len(selected) != 1 or selected[0][1]["expression"] != row["expression"]):
            raise ValueError("frozen actual choice is inconsistent")
        if selected and native_rows:
            chosen = native_rows[selected[0][0] - 1]
            if chosen["status"] == "ok":
                yp = vector(work / "native" / arm / (key + ".selected.bin"), len(y))
                nonfinite = int(np.sum(~np.isfinite(yp)))
                passed = int(nonfinite == 0 and np.all(np.abs(yp - y) <= 1e-8 + 1e-6 * np.abs(y)))
                if passed != int(chosen["strict"]) or nonfinite != int(chosen["nonfinite"]):
                    raise ValueError("Java vector and Java native summary disagree")
                rmse = float("inf")
                if not nonfinite:
                    residual = (yp.astype(np.longdouble) - y.astype(np.longdouble)) / scale
                    rmse = float(np.sqrt(np.mean(np.square(residual))))
                result.update(native_status=chosen["source"], numerical=passed, nonfinite=int(nonfinite > 0),
                              extreme=int(not math.isfinite(rmse) or rmse > 1e6), scaled_rmse=rmse, invalid_points=nonfinite)
        passed, unknown = [], []
        distinct, invalid_conversion = set(), 0
        for rank, candidate in enumerate(portfolio, 1):
            state = native_rows[rank - 1] if native_rows else {"status": "unavailable", "strict": "0", "source": "unavailable"}
            if int(state["strict"]):
                passed.append(rank)
            if state["status"] != "ok":
                unknown.append(rank)
            converted_candidate = normalize(candidate["expression"])
            if converted_candidate is None:
                invalid_conversion += 1
            else:
                distinct.add(converted_candidate)
        result.update(ranked=len(portfolio), distinct_expressions=len(distinct), passing_candidates=len(passed),
                      unavailable_candidates=len(unknown), availability=int(bool(passed)),
                      availability_complete=int(not unknown), invalid_conversions=invalid_conversion)
        try:
            result["symbolic_operations"] = int(sp.count_ops(sp.sympify(converted))) if converted else ""
        except (ArithmeticError, KeyError, TypeError, ValueError, SyntaxError):
            result["symbolic_operations"] = ""
        categories = []
        if row["status"] != "ok" or result["native_status"] == "unavailable": categories.append("execution_or_native_archive")
        if not result["numerical"] and not passed and not unknown and row["status"] == "ok": categories.append("no_passing_candidate")
        if passed and not result["numerical"]: categories.append("passing_candidate_not_selected")
        if result["numerical"] and symbolic and result["relation"] != "identity": categories.append("numerical_without_confirmed_identity")
        if result["extreme"] == 1: categories.append("domain_or_extreme_error")
        result["failure_classes"] = ",".join(categories)
        results.append(result)
        candidates.append(dict(id=key, arm=arm, family=entry["family"], seed=entry["seed"],
                               passing_ranks=",".join(map(str, passed)), unavailable_ranks=",".join(map(str, unknown))))
    return results, candidates


def finite_json(value):
    if isinstance(value, float) and not math.isfinite(value):
        return "Infinity" if value > 0 else "NaN"
    if isinstance(value, dict): return {k: finite_json(v) for k, v in value.items()}
    if isinstance(value, list): return [finite_json(v) for v in value]
    return value


def percentile(values, proportion):
    return sorted(values)[max(0, math.ceil(len(values) * proportion) - 1)] if values else None


def summarize(work, plan, rows):
    summary = dict(panel=plan["panel"], draws=len(plan["ids"]), families=len({r["family"] for r in rows}), arms={}, pairs={})
    by_arm = {arm: {r["id"]: r for r in rows if r["solver"] == arm} for arm in ARMS}
    for arm, indexed in by_arm.items():
        group = list(indexed.values())
        fit = [float(r["fit_seconds"]) for r in group]
        errors = [float(r["scaled_rmse"]) for r in group if r["scaled_rmse"] != ""]
        counters = Counter(category for r in group for category in r["failure_classes"].split(",") if category)
        stages = defaultdict(Counter)
        for key in indexed:
            trace = json.loads((work / arm / "trace" / (key + ".json")).read_text())
            for stage in trace.get("diagnostics", {}).get("stages", []):
                name = str(stage["generator"]) + "/level-" + str(stage["level"])
                stages[name].update({k: stage[k] for k in ("proposed", "refits", "accepted", "elapsedNanos")})
                stages[name].update({"rejected_" + k: v for k, v in stage["rejections"].items()})
        summary["arms"][arm] = dict(
            draws=len(group), fit_status=Counter(r["fit_status"] for r in group),
            recovery=sum(r["recovery"] == 1 for r in group), strict_identity=sum(r["relation"] == "identity" for r in group),
            symbolic_denominator=sum(r["symbolic_applicable"] for r in group), numerical=sum(r["numerical"] for r in group),
            availability=sum(r["availability"] for r in group), availability_incomplete=sum(not r["availability_complete"] for r in group),
            native_unavailable=sum(r["native_status"] == "unavailable" for r in group),
            extreme=sum(r["extreme"] == 1 for r in group), nonfinite=sum(r["nonfinite"] == 1 for r in group),
            diagnostics=Counter(r["diagnostic"] for r in group if r["diagnostic"]),
            java_complexity_median=statistics.median(r["java_complexity"] for r in group),
            ranked_total=sum(r["ranked"] for r in group), failure_classes=counters, stages=dict(stages),
            fit_seconds=dict(total=sum(fit), median=statistics.median(fit), p95=percentile(fit, .95), maximum=max(fit)),
            startup_seconds=sum(float(r["startup_seconds"]) for r in group),
            scaled_rmse=dict(available=len(errors), median=statistics.median(errors) if errors else None,
                             p95=percentile(errors, .95), p99=percentile(errors, .99), maximum=max(errors) if errors else None))
    for arm in ARMS:
        if arm == "shared": continue
        comparisons = {}
        for metric in ("numerical", "recovery", "availability", "extreme"):
            gained, lost, unscored = [], [], []
            for key, after in by_arm[arm].items():
                before = by_arm["shared"][key]
                a, b = before[metric], after[metric]
                if a == "" or b == "": unscored.append(key)
                elif b > a: gained.append(key)
                elif b < a: lost.append(key)
            comparisons[metric] = dict(increased=gained, decreased=lost, unscored=unscored,
                                       increased_families=len({by_arm[arm][k]["family"] for k in gained}),
                                       decreased_families=len({by_arm[arm][k]["family"] for k in lost}))
        summary["pairs"][arm] = comparisons
    return finite_json(summary)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("work", type=Path)
    parser.add_argument("--workers", type=int, default=4)
    args = parser.parse_args()
    plan, ids, fits = verify(args.work)
    correction_members(args.work, evaluator=Path(__file__))
    scoring_members(args.work)
    native_hashes = json.loads((args.work / "native-frozen.json").read_text())
    for name, digest in native_hashes.items():
        if sha(args.work / name) != digest: raise ValueError("native evidence changed")
    native_status = {r["id"]: r for r in read_table(args.work / "native-status.tsv")}
    manifest = json.loads((args.work / "panel/scoring/manifest.json").read_text())
    if sorted(manifest) != ids or sorted(native_status) != ids:
        raise ValueError("incomplete scoring or native status manifest")
    if plan["panel"] != "controls":
        pairs = Counter((r["family"], r["seed"]) for r in manifest.values())
        families = {r["family"] for r in manifest.values()}
        if pairs != Counter((family, seed) for family in families for seed in (41871, 99173)):
            raise ValueError("expected both registered seeds of every whole family")
    jobs = ((args.work, key, manifest[key], {arm: fits[arm][key] for arm in ARMS}, native_status[key]) for key in ids)
    rows, candidates = [], []
    with ProcessPoolExecutor(args.workers, initializer=initialize, initargs=(args.source,)) as pool:
        for results, availability in pool.map(evaluate_draw, jobs):
            rows.extend(results)
            candidates.extend(availability)
            if len(rows) % 80 == 0:
                print(json.dumps({"scored_draws": len(rows) // len(ARMS), "total": len(ids)}), flush=True)
    write_table(args.work / "scores.tsv", rows)
    write_table(args.work / "availability.tsv", candidates)
    summary = summarize(args.work, plan, rows)
    write_json(args.work / "summary.json", summary)
    verify(args.work)
    scoring_members(args.work)
    print(json.dumps({"panel": plan["panel"], "draws": len(ids),
                      "numerical": {arm: summary["arms"][arm]["numerical"] for arm in ARMS}}))


if __name__ == "__main__":
    main()
