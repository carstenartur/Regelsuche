#!/usr/bin/env python3
"""Independent post-run integrity and endpoint review; never changes fit/scoring artifacts."""

import argparse
import csv
import datetime
import gzip
import hashlib
import json
import math
from pathlib import Path
import struct


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def load(path):
    return json.loads(Path(path).read_text())


def matrix(path):
    data = Path(path).read_bytes()
    n, d = struct.unpack_from(">ii", data)
    assert len(data) == 8+8*n*(d+1)
    rows = list(struct.iter_unpack(">"+"d"*(d+1), data[8:]))
    return [r[:-1] for r in rows], [r[-1] for r in rows]


def independent_endpoints(values, targets, training):
    ordered = sorted(training)
    median = ordered[(len(ordered)-1)//2]/2+ordered[len(ordered)//2]/2
    scale = max([1e-12] + [abs(y-median) for y in ordered])
    half = not math.isfinite(scale)
    if half:
        scale = max([5e-13] + [abs(y/2-median/2) for y in ordered])
    nonfinite = sum(not math.isfinite(v) for v in values)
    numerical = all(math.isfinite(v) and abs(v-y) <= 1e-8+1e-6*abs(y)
                    for v, y in zip(values, targets, strict=True))
    residuals = []
    for v, y in zip(values, targets, strict=True):
        delta = v-y
        if half:
            residuals.append(abs((delta/scale)/2 if math.isfinite(delta) else (v/2-y/2)/scale))
        else:
            residuals.append(abs(delta/scale if math.isfinite(delta) else v/scale-y/scale))
    # Independent norm algorithm (Python hypot rather than the study's scaled sum of squares).
    divisor = math.sqrt(len(values))
    rmse = math.hypot(*(r/divisor for r in residuals)) if nonfinite == 0 else math.inf
    return numerical, nonfinite, (not math.isfinite(rmse) or rmse > 1e6), rmse


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--report-dir", type=Path,
                        help="write a new audit without replacing a previous report")
    parser.add_argument("--baseline-root", type=Path,
                        help="explicit historical native-vector root, including isolated negative controls")
    args = parser.parse_args()
    out = args.out.resolve()
    report = args.report_dir.resolve() if args.report_dir else out
    report.mkdir(parents=True, exist_ok=True)
    freeze, panel = load(out/"freeze.json"), load(out/"panel.json")
    arms = freeze["arms"]
    expected = {(arm, row["id"]) for row in panel for arm in arms}
    actual = {(p.parent.parent.name, p.parent.name) for p in (out/"runs").glob("*/*/status.json")}
    assert actual == expected and len(actual) == 432
    with (out/"scores.tsv").open() as source:
        scores = {(r["arm"], r["id"]): r for r in csv.DictReader(source, delimiter="\t")}
    assert set(scores) == expected
    source_root = Path(__file__).resolve().parent
    assert sha(source_root/"PROTOCOL.md") == freeze["protocol_sha256"]
    for name, digest in freeze["source_hashes"].items():
        assert sha(source_root/name) == digest, name
    assert sha(out/"panel.json") == freeze["panel_sha256"]
    checks = {"input_hashes": 0, "probe_matrices": 0, "selection_hashes": 0,
              "ranked_selections": 0, "endpoint_rows": 0, "baseline_external_vectors": 0}
    baseline_mismatches = []
    maximum_relative_rmse_disagreement = 0
    for case in panel:
        for key, digest in case["hashes"].items():
            assert sha(case[key]) == digest, (case["id"], key)
            checks["input_hashes"] += 1
        train_x, train_y = matrix(case["training"])
        external_x, external_y = matrix(case["external"])
        probes = Path(case["probes"]).read_bytes()
        expected_probe = struct.pack(">ii", len(external_x), len(external_x[0]))
        expected_probe += b"".join(struct.pack(">"+"d"*len(row), *row) for row in external_x)
        assert probes == expected_probe
        assert len(train_x[0]) == len(external_x[0])
        checks["probe_matrices"] += 1
        for arm in arms:
            folder = out/"runs"/arm/case["id"]
            status = load(folder/"status.json")
            assert status["id"] == case["id"] and status["arm"] == arm
            assert freeze["frozen_at"] < status["started_at"] <= status["ended_at"]
            score = scores[(arm, case["id"])]
            values = [math.nan]*len(external_y)
            if status["status"] == "ok":
                assert status["started_at"] <= status["selection_frozen_at"] <= status["ended_at"]
                assert sha(folder/"selection.json") == status["selection_sha256"]
                checks["selection_hashes"] += 1
                selection = load(folder/"selection.json")
                assert selection["training_sha256"] == case["hashes"]["training"]
                assert selection["arm"] == arm
                with gzip.open(folder/"ranked.json.gz", "rt") as source:
                    ranked = json.load(source)
                assert len(ranked) == selection["ranked"]
                chosen = [r for r in ranked if r["selected"]]
                assert chosen == ([] if selection["selected"] is None else [selection["selected"]])
                with gzip.open(folder/"predictions.json.gz", "rt") as source:
                    predictions = json.load(source)
                expected_ranks = {r["rank"] for r in ranked if r["selected"] or r["family"].startswith("stable_")}
                assert {r["rank"] for r in predictions} == expected_ranks
                for prediction in predictions:
                    model = ranked[prediction["rank"]-1]
                    assert all(prediction[key] == model[key] for key in ("rank", "selected", "family", "expression"))
                    assert len(prediction["values"]) == len(external_y)
                chosen_predictions = [r for r in predictions if r["selected"]]
                if chosen_predictions:
                    values = list(map(float, chosen_predictions[0]["values"]))
                checks["ranked_selections"] += 1
            numerical, nonfinite, extreme, rmse = independent_endpoints(values, external_y, train_y)
            assert int(score["numerical"]) == numerical
            assert int(score["nonfinite_points"]) == nonfinite
            assert int(score["nonfinite"]) == (nonfinite > 0)
            assert int(score["extreme"]) == extreme
            prior_rmse = float(score["scaled_rmse"])
            if math.isfinite(rmse) and math.isfinite(prior_rmse):
                difference = abs(rmse-prior_rmse)/max(1e-300, rmse, prior_rmse)
                maximum_relative_rmse_disagreement = max(maximum_relative_rmse_disagreement, difference)
                assert difference <= 2e-14
            else:
                assert not math.isfinite(rmse) and not math.isfinite(prior_rmse)
            checks["endpoint_rows"] += 1
            if arm == "translated" and case["stratum"] == "development":
                original_root = args.baseline_root.resolve() if args.baseline_root else Path(case["training"]).parents[2]
                native_file = original_root/"native/translated"/(case["id"]+".selected.bin")
                raw = native_file.read_bytes()
                (n,) = struct.unpack_from(">i", raw)
                assert n == len(values) and len(raw) == 4+8*n
                original_values = struct.unpack(">"+"d"*n, raw[4:])
                agrees = all((math.isnan(a) and math.isnan(b)) or struct.pack(">d", a) == struct.pack(">d", b)
                             for a, b in zip(values, original_values, strict=True))
                if not agrees:
                    baseline_mismatches.append(case["id"])
                checks["baseline_external_vectors"] += int(agrees)
    if baseline_mismatches:
        raise AssertionError("historical native-vector mismatch: " + ", ".join(baseline_mismatches))
    summary = load(out/"summary.json")
    assert summary["scores_sha256"] == sha(out/"scores.tsv")
    assert summary["freeze_sha256"] == sha(out/"freeze.json")
    # Confirm the control summaries independently from the recorded point-level predictions.
    for runtime in ("original", "underflow"):
        rows = load(out/("mechanisms-"+runtime+".json"))
        positives = [r for r in rows if r["kind"] == "rewrite"]
        for row in positives:
            points = row["stress_predictions"]
            for name in ("raw", "revised"):
                invalid = sum(not math.isfinite(float(p[name])) for p in points)
                failed = sum(not math.isfinite(float(p[name])) or
                             abs(float(p[name])-p["target"])/max(1e-300, abs(p["target"])) > 5e-13 for p in points)
                assert invalid == row[name+"_nonfinite"] and failed == row[name+"_failures"]
            for point in row["domain_points"]:
                assert point["preserved"] == (row["proposal_count"] > 0 and
                    not math.isfinite(float(point["raw"])) and not math.isfinite(float(point["revised"])))
    inventory = [(str(p.relative_to(out)), sha(p)) for p in sorted(out.rglob("*")) if p.is_file()
                 and p.name not in ("audit.json", "inventory.tsv")]
    with (report/"inventory.tsv").open("x") as target:
        target.write("path\tsha256\n")
        for path, digest in inventory:
            target.write(path+"\t"+digest+"\n")
    audit = {"status": "pass", "audited_at": datetime.datetime.now(datetime.timezone.utc).isoformat(),
             "auditor_sha256": sha(__file__), "expected_attempts": len(expected), "actual_attempts": len(actual),
             "checks": checks, "baseline_external_mismatches": baseline_mismatches,
             "maximum_relative_rmse_disagreement": maximum_relative_rmse_disagreement,
             "inventory_files": len(inventory), "inventory_sha256": sha(report/"inventory.tsv"),
             "freeze_sha256": sha(out/"freeze.json"), "summary_sha256": sha(out/"summary.json")}
    with (report/"audit.json").open("x") as target:
        json.dump(audit, target, indent=2, allow_nan=False)
        target.write("\n")
    print(json.dumps(audit, indent=2))


if __name__ == "__main__":
    main()
