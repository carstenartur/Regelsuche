#!/usr/bin/env python3
"""Read-only independent evidence audit; standard library only, no fitting or CAS.

Supply a frozen panel directory with its hash-matching training/external matrices.
Those regenerable matrices are not duplicated in the published evidence archive.
Use --native-only before final score tables exist. Full mode checks final tables,
but does not rerun symbolic recovery. JSON is written to stdout, never to inputs.
Original build files are checked unless --skip-build-files is explicitly supplied.
That option is reported and does not claim the same build-file verification.
"""

import argparse
from collections import Counter
import csv
from datetime import datetime, timezone
from decimal import Decimal, localcontext
import gzip
import hashlib
import json
import math
import os
from pathlib import Path
import statistics
import struct
import subprocess
import time


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(path):
    value = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            value.update(block)
    return value.hexdigest()


def document(path):
    return json.loads(path.read_text())


def table(path):
    opener = gzip.open if path.suffix == ".gz" else open
    with opener(path, "rt", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def indexed(rows, ids, field="id"):
    result = {row[field]: row for row in rows}
    require(len(rows) == len(result) and set(result) == set(ids), "missing/duplicate rows")
    return result


def hash_group(base, mapping):
    for name, expected in mapping.items():
        require(digest(base / name) == expected, "hash mismatch: " + name)
    return len(mapping)


def matrix(path):
    data = path.read_bytes()
    rows, width = struct.unpack(">ii", data[:8])
    require(rows > 0 and width > 0 and len(data) == 8 + 8 * rows * (width + 1), "matrix layout")
    values = struct.unpack(">" + str(rows * (width + 1)) + "d", data[8:])
    require(all(math.isfinite(v) for v in values), "nonfinite input matrix")
    return rows, width, values[width::width + 1]


def vector(path, count):
    data = path.read_bytes()
    require(len(data) == 4 + 8 * count and struct.unpack(">i", data[:4])[0] == count, "vector layout")
    return struct.unpack(">" + str(count) + "d", data[4:])


def decimal_scale(train):
    values = sorted(Decimal.from_float(v) for v in train)
    n = len(values)
    median = values[n // 2] if n % 2 else (values[n // 2 - 1] + values[n // 2]) / 2
    return max(Decimal("1e-12"), max(abs(v - median) for v in values))


def numerical(predictions, target, scale):
    invalid = sum(not math.isfinite(v) for v in predictions)
    passed = not invalid and all(abs(p - y) <= 1e-8 + 1e-6 * abs(y) for p, y in zip(predictions, target))
    rmse = math.inf
    if not invalid:
        squares = ((Decimal.from_float(p) - Decimal.from_float(y)) ** 2 for p, y in zip(predictions, target))
        rmse = float((sum(squares) / len(target)).sqrt() / scale)
    return dict(numerical=int(passed), invalid_points=invalid, nonfinite=int(invalid > 0),
                extreme=int(not math.isfinite(rmse) or rmse > 1e6), scaled_rmse=rmse)


def bindings(work, skip_build):
    frozen, native, inputs = (document(work / name) for name in
                              ("frozen.json", "native-frozen.json", "scoring-inputs.json"))
    ids, arms = frozen["ids"], frozen["arms"]
    require(len(ids) == len(set(ids)) and len(arms) == len(set(arms)), "duplicate IDs/arms")
    source_path = Path(frozen["source_freeze"])
    if not source_path.exists():
        source_path = work / "source-freeze.json"
    require(digest(source_path) == frozen["source_freeze_sha256"], "source manifest binding")
    source, plan = document(source_path), document(work / "panel.json")
    require(digest(work / "panel.json") == frozen["panel_sha256"], "panel binding")
    require(set(plan["ids"]) == set(ids) and source["arms"] == arms, "panel/arm identity")
    expected_training = {f"panel/train/{key}.bin" for key in ids}
    expected_inputs = {f"panel/scoring/{key}.bin" for key in ids} | {"panel/scoring/manifest.json"}
    actual_training = {str(p.relative_to(work)) for p in (work / "panel/train").iterdir() if p.is_file()}
    actual_inputs = {str(p.relative_to(work)) for p in (work / "panel/scoring").iterdir() if p.is_file()}
    actual_native = {str(p.relative_to(work)) for p in (work / "native").rglob("*") if p.is_file()} | {"native-status.tsv"}
    actual_evidence = {arm + ".tsv" for arm in arms}
    for arm in arms:
        for folder in ("portfolio", "trace"):
            actual_evidence.update(str(p.relative_to(work)) for p in (work / arm / folder).iterdir() if p.is_file())
    require(actual_training == set(frozen["training"]) == expected_training, "training file set")
    require(actual_inputs == set(inputs["files"]) == expected_inputs, "external file set")
    require(actual_native == set(native), "native file set")
    require(actual_evidence == set(frozen["evidence"]), "fit evidence file set")
    require(set(inputs["bindings"]) == {"frozen.json", "native-frozen.json"}, "v2 input bindings")
    supplemental = {str(p.relative_to(work)): digest(p) for name in ("failed", "logs")
                    for p in (work / name).rglob("*") if p.is_file()}
    require(supplemental == inputs["supplemental_files"], "supplemental file set/hashes")
    for name, expected in inputs["runtime_sources"].items():
        matches = {value for path, value in source["files"].items() if path.endswith("/" + name)}
        require(matches == {expected}, "runtime source binding: " + name)
    counts = {"training": hash_group(work, frozen["training"]), "fit": hash_group(work, frozen["evidence"]),
              "native": hash_group(work, native), "external": hash_group(work, inputs["files"]),
              "bindings": hash_group(work, inputs["bindings"]), "supplemental": len(supplemental),
              "runtime_sources": len(inputs["runtime_sources"]), "source_build": 0}
    if not skip_build:
        counts["source_build"] = hash_group(Path("/"), source["files"])
    refs = document(work / "panel/scoring/manifest.json")
    require(set(refs) == set(ids), "reference/input manifest IDs")
    for key in ids:
        require(refs[key]["train_sha256"] == frozen["training"][f"panel/train/{key}.bin"], "input association")
    if plan["panel"] != "controls":
        families = {r["family"] for r in refs.values()}
        expected = Counter((family, seed) for family in families for seed in (41871, 99173))
        require(Counter((r["family"], r["seed"]) for r in refs.values()) == expected, "registered family/seed pairs")
    metadata = dict(panel=plan["panel"], source_revision=source["revision"],
                    source_freeze_sha256=digest(source_path), capture_phase=inputs["capture_phase"],
                    captured_at_utc=inputs["captured_at_utc"], upstream_revision=inputs["upstream_revision"],
                    skipped_original_build_files=skip_build, verified_hash_counts=counts)
    return frozen, refs, metadata


def inspect_choice(work, arm, key, fit, target, scale):
    portfolio_path = work / arm / "portfolio" / (key + ".tsv.gz")
    portfolio = table(portfolio_path) if portfolio_path.exists() else []
    native_path = work / "native" / arm / (key + ".tsv")
    native = table(native_path) if native_path.exists() else []
    require(len(portfolio) == int(fit["ranked"] or 0), "fit portfolio count")
    require(not native or len(native) == len(portfolio), "native portfolio count")
    if native:
        require([int(r["rank"]) for r in native] == list(range(1, len(native) + 1)), "candidate rank order")
    selected = [(i, r) for i, r in enumerate(portfolio, 1) if r["selected"] == "1"]
    if fit["status"] == "ok":
        require(len(selected) == 1, "missing/multiple selected candidates")
        rank, row = selected[0]
        require(rank == int(fit["selected_rank"]) and row["expression"] == fit["expression"], "choice identity")
    passed = [i for i, row in enumerate(native, 1) if row["strict"] == "1"]
    unknown = [i for i, row in enumerate(native, 1) if row["status"] != "ok"] if native else list(range(1, len(portfolio) + 1))
    result = dict(numerical=0, invalid_points="", nonfinite="", extreme="", scaled_rmse="",
                  selected_family=selected[0][1]["family"] if selected else "",
                  native_status="unavailable", selected_vector_sha256="", passing_ranks=passed,
                  unavailable_ranks=unknown, availability=int(bool(passed)), availability_complete=int(not unknown),
                  ranked=len(portfolio), passing_candidates=len(passed), unavailable_candidates=len(unknown),
                  nonfinite_candidates=sum(int(r["nonfinite"]) > 0 for r in native if r["status"] == "ok"))
    if selected and native and native[selected[0][0] - 1]["status"] == "ok":
        chosen = native[selected[0][0] - 1]
        path = work / "native" / arm / (key + ".selected.bin")
        result.update(numerical(vector(path, len(target)), target, scale))
        require(result["numerical"] == int(chosen["strict"]), "selected strict flag")
        require(result["invalid_points"] == int(chosen["nonfinite"]), "selected invalid-point count")
        result.update(native_status=chosen["source"], selected_vector_sha256=digest(path))
    return result, portfolio


def compare_main(work, baseline, frozen, fits, portfolios):
    record, original = document(work / "main-equivalence.json"), document(baseline / "frozen.json")
    require(record["baseline_freeze_sha256"] == digest(baseline / "frozen.json"), "main freeze binding")
    require(record["fit_freeze_sha256"] == digest(work / "frozen.json"), "main fit binding")
    require(record["source_freeze_sha256"] == frozen["source_freeze_sha256"], "main source binding")
    require(record["baseline_revision"] == original["revision"], "main revision binding")
    count = hash_group(baseline, original["files"])
    comparisons = {}
    for arm in ("joint", "shared"):
        old = indexed(table(baseline / (arm + ".tsv")), frozen["ids"])
        changed_choices, changed_portfolios = [], []
        for key in frozen["ids"]:
            if old[key]["expression"] != fits[arm][key]["expression"]:
                changed_choices.append(key)
            rows = table(baseline / (arm + "-portfolio") / (key + ".bin.tsv"))
            signature = lambda group: [(r["family"], r["expression"]) for r in group]
            if signature(rows) != signature(portfolios[arm, key]):
                changed_portfolios.append(key)
        require(changed_choices == record["arms"][arm]["changed_choices"], "main selected comparison")
        require(changed_portfolios == record["arms"][arm]["changed_ordered_portfolios"], "main ordered comparison")
        comparisons[arm] = dict(draws=len(old), changed_choices=changed_choices, changed_ordered_portfolios=changed_portfolios)
    return dict(baseline_revision=original["revision"], verified_files=count, arms=comparisons,
                scope="Selected expression and ordered (family, expression) equality; no native baseline bit comparison.")


def fit_timing(rows):
    values = [float(r["fit_seconds"]) for r in rows]
    return dict(total_decimal=str(sum(Decimal(r["fit_seconds"]) for r in rows)),
                median=statistics.median(values), p95=sorted(values)[math.ceil(len(values) * .95) - 1],
                maximum=max(values), startup_total_decimal=str(sum(Decimal(r["startup_seconds"]) for r in rows)))


def check_scores(work, frozen, refs, fits, native):
    rows = table(work / "scores.tsv")
    keys = {(arm, key) for arm in frozen["arms"] for key in frozen["ids"]}
    scores = {(r["solver"], r["id"]): r for r in rows}
    availability_rows = table(work / "availability.tsv")
    availability = {(r["arm"], r["id"]): r for r in availability_rows}
    require(len(rows) == len(scores) == len(keys) and set(scores) == keys, "score Cartesian product")
    require(len(availability_rows) == len(availability) == len(keys) and set(availability) == keys, "availability Cartesian product")
    largest_difference = largest_ulps = 0.0
    for (arm, key), row in scores.items():
        own, fit = native[arm, key], fits[arm][key]
        require(row["fit_status"] == fit["status"] and row["fit_diagnostic"] == fit["diagnostic"], "fit status/diagnostic preserved")
        require(row["train_sha256"] == refs[key]["train_sha256"], "score input association")
        require(int(row["chosen_rank"]) == int(fit["selected_rank"] or 0), "scored chosen rank")
        require(row["fit_seconds"] == fit["fit_seconds"] and row["startup_seconds"] == fit["startup_seconds"], "scored timing preserved")
        require(int(row["symbolic_applicable"]) == int(refs[key]["expression"] is not None), "symbolic denominator")
        for field in ("numerical", "invalid_points", "nonfinite", "extreme", "availability", "availability_complete",
                      "ranked", "passing_candidates", "unavailable_candidates", "native_status"):
            require(row[field] == str(own[field]), "selected/native score mismatch: " + field)
        for field in ("passing_ranks", "unavailable_ranks"):
            require(availability[arm, key][field] == ",".join(map(str, own[field])), "availability rank list")
        if own["scaled_rmse"] != "":
            stored, value = float(row["scaled_rmse"]), own["scaled_rmse"]
            if math.isfinite(value):
                difference = abs(stored - value)
                ulps = difference / math.ulp(value)
                require(ulps <= 2, "selected RMSE differs by more than two double ULPs")
                largest_difference, largest_ulps = max(largest_difference, difference), max(largest_ulps, ulps)
            else:
                require(stored == value, "selected nonfinite RMSE")
    return scores, dict(maximum_rmse_absolute_difference=largest_difference, maximum_rmse_ulp_difference=largest_ulps)


def aggregate(work, frozen, refs, fits, native, scores):
    result, pairs = {}, {}
    summary = document(work / "summary.json") if scores else None
    for arm in frozen["arms"]:
        group = [native[arm, key] for key in frozen["ids"]]
        counts = {name: sum(row[name] == 1 for row in group) for name in ("numerical", "availability", "extreme", "nonfinite")}
        counts.update(draws=len(group), symbolic_denominator=sum(r["expression"] is not None for r in refs.values()),
                      native_unavailable=sum(r["native_status"] == "unavailable" for r in group),
                      availability_incomplete=sum(not r["availability_complete"] for r in group),
                      ranked_total=sum(r["ranked"] for r in group), passing_candidate_instances=sum(r["passing_candidates"] for r in group),
                      unavailable_candidates=sum(r["unavailable_candidates"] for r in group),
                      nonfinite_candidates=sum(r["nonfinite_candidates"] for r in group),
                      fit_status=dict(Counter(r["status"] for r in fits[arm].values())),
                      terminations=dict(Counter(r["termination"] for r in fits[arm].values())),
                      timing=fit_timing(list(fits[arm].values())))
        if scores:
            selected = [scores[arm, key] for key in frozen["ids"]]
            counts.update(recovery=sum(r["recovery"] == "1" for r in selected),
                          strict_identity=sum(r["relation"] == "identity" for r in selected),
                          score_status=dict(Counter(r["status"] for r in selected)),
                          diagnostics=dict(Counter(r["diagnostic"] for r in selected if r["diagnostic"])),
                          relations=dict(Counter(r["relation"] for r in selected)))
            for name in ("draws", "symbolic_denominator", "numerical", "availability", "extreme", "nonfinite",
                         "native_unavailable", "availability_incomplete", "ranked_total", "recovery", "strict_identity", "fit_status", "diagnostics"):
                require(counts[name] == summary["arms"][arm][name], "summary mismatch: " + arm + "/" + name)
            timing = summary["arms"][arm]["fit_seconds"]
            require(math.isclose(float(counts["timing"]["total_decimal"]), timing["total"], rel_tol=1e-12), "time sum")
            for name in ("median", "p95", "maximum"):
                require(counts["timing"][name] == timing[name], "time statistic: " + name)
        result[arm] = counts
        counts["failure_groups"] = {
            "passing_candidate_not_selected": [key for key in frozen["ids"] if native[arm, key]["availability"] and not native[arm, key]["numerical"]],
            "no_passing_candidate": [key for key in frozen["ids"] if fits[arm][key]["status"] == "ok" and not native[arm, key]["availability"] and not native[arm, key]["unavailable_candidates"]],
            "execution_or_native_archive": [key for key in frozen["ids"] if fits[arm][key]["status"] != "ok" or native[arm, key]["native_status"] == "unavailable"],
        }
        if arm == "shared":
            continue
        changed = dict(expressions=[key for key in frozen["ids"] if fits[arm][key]["expression"] != fits["shared"][key]["expression"]],
                       selected_vectors=[key for key in frozen["ids"] if native[arm, key]["selected_vector_sha256"] != native["shared", key]["selected_vector_sha256"]])
        for metric in ("numerical", "availability", "extreme", "recovery", "identity"):
            if metric in ("recovery", "identity") and not scores:
                continue
            sets = dict(increased=[], decreased=[], unscored=[])
            for key in frozen["ids"]:
                if metric in ("recovery", "identity"):
                    if refs[key]["expression"] is None:
                        sets["unscored"].append(key)
                        continue
                    values = [int(scores[a, key]["relation"] == "identity") if metric == "identity" else scores[a, key]["recovery"] for a in ("shared", arm)]
                else:
                    values = [native[a, key][metric] for a in ("shared", arm)]
                if "" in values:
                    sets["unscored"].append(key)
                elif int(values[1]) > int(values[0]):
                    sets["increased"].append(key)
                elif int(values[1]) < int(values[0]):
                    sets["decreased"].append(key)
            if scores and metric != "identity":
                for name, ids in sets.items():
                    require(sorted(ids) == sorted(summary["pairs"][arm][metric][name]), "paired summary")
            changed[metric] = sets
        rmse = dict(lower=[], higher=[], equal=[], unavailable=[])
        for key in frozen["ids"]:
            before, after = (native[a, key]["scaled_rmse"] for a in ("shared", arm))
            category = "unavailable" if "" in (before, after) else "lower" if after < before else "higher" if after > before else "equal"
            rmse[category].append(key)
        changed["scaled_rmse_diagnostic"] = rmse
        if arm.startswith("integrated"):
            cases = []
            for key in changed["expressions"]:
                case = {name: refs[key][name] for name in ("task", "family", "seed")}
                case["id"] = key
                for label, variant in (("shared", "shared"), ("integrated", arm)):
                    case[label] = {name: native[variant, key][name] for name in
                                   ("selected_family", "numerical", "invalid_points", "extreme", "scaled_rmse")}
                    if isinstance(case[label]["scaled_rmse"], float) and not math.isfinite(case[label]["scaled_rmse"]):
                        case[label]["scaled_rmse"] = "Infinity"
                cases.append(case)
            changed["selected_change_details"] = cases
        pairs[arm] = changed
    return result, pairs


def audit(args):
    work = args.work
    frozen, refs, report = bindings(work, args.skip_build_files)
    ids, arms = frozen["ids"], frozen["arms"]
    fits = {arm: indexed(table(work / (arm + ".tsv")), ids) for arm in arms}
    status = indexed(table(work / "native-status.tsv"), ids)
    native, portfolios, dimensions, points = {}, {}, Counter(), 0
    with localcontext() as context:
        context.prec = 80
        for key in ids:
            train_rows, width, training = matrix(work / "panel/train" / (key + ".bin"))
            test_rows, test_width, target = matrix(work / "panel/scoring" / (key + ".bin"))
            require(width == test_width, "input width changed")
            dimensions[f"train={train_rows},external={test_rows},width={width}"] += 1
            scale = decimal_scale(training)
            for arm in arms:
                fit = fits[arm][key]
                require(fit["solver"] == arm and fit["train_sha256"] == refs[key]["train_sha256"], "fit association")
                native[arm, key], portfolio = inspect_choice(work, arm, key, fit, target, scale)
                if args.baseline and arm in ("joint", "shared"):
                    portfolios[arm, key] = [{"family": r["family"], "expression": r["expression"]} for r in portfolio]
                if native[arm, key]["native_status"] != "unavailable":
                    points += test_rows
            require(sum(native[a, key]["unavailable_candidates"] for a in arms) == int(status[key]["unavailable_candidates"]), "native unavailable candidate total")
            require(sum(native[a, key]["native_status"] == "unavailable" for a in arms) == int(status[key]["unavailable_selected"]), "native unavailable selected total")
    scores, comparison = (None, {}) if args.native_only else check_scores(work, frozen, refs, fits, native)
    counts, pairs = aggregate(work, frozen, refs, fits, native, scores)
    report.update(schema="independent-frozen-panel-audit/v1", phase="native-only" if args.native_only else "final",
                  script_sha256=digest(Path(__file__)), case_count=len(ids), family_count=len({r["family"] for r in refs.values()}),
                  seeds=sorted({r["seed"] for r in refs.values()}), selected_vectors=sum(r["native_status"] != "unavailable" for r in native.values()),
                  selected_predictions_checked=points, matrix_dimensions=dict(dimensions),
                  native_status=dict(Counter(r["status"] for r in status.values())), arms=counts, pairs=pairs,
                  independent_rmse_precision_digits=80, **comparison)
    names = ["frozen.json", "native-frozen.json", "scoring-inputs.json", "panel.json"]
    if scores:
        names += ["scores.tsv", "availability.tsv", "summary.json"]
    report["input_file_hashes"] = {name: digest(work / name) for name in names}
    if args.baseline:
        report["main_equivalence"] = compare_main(work, args.baseline, frozen, fits, portfolios)
    if args.upstream:
        revision = report["upstream_revision"]
        for name in ("src/metrics.py", "src/utils.py"):
            original = subprocess.check_output(["git", "-C", str(args.upstream), "show", revision + ":" + name])
            require(original == (args.upstream / name).read_bytes(), "upstream metric changed")
        report["upstream_metric_files_verified"] = ["src/metrics.py", "src/utils.py"]
    report["limits"] = ["Symbolic recovery is counted from the frozen final scored rows, not independently rerun.",
                        "All selected vectors are independently recomputed; other candidates use hash-bound native summaries.",
                        "Panels and seeds/permutations are not pooled into independent law discoveries."]
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("work", type=Path)
    parser.add_argument("--native-only", action="store_true")
    parser.add_argument("--skip-build-files", action="store_true")
    parser.add_argument("--baseline", type=Path)
    parser.add_argument("--upstream", type=Path)
    args = parser.parse_args()
    observed_start = datetime.now(timezone.utc).isoformat()
    clock_start = time.monotonic()
    result = audit(args)
    result["audit_execution"] = dict(observed_start_utc=observed_start,
                                    observed_finish_utc=datetime.now(timezone.utc).isoformat(),
                                    elapsed_seconds=time.monotonic() - clock_start,
                                    cpu_affinity=sorted(os.sched_getaffinity(0)),
                                    scope="Independent audit execution, excluded from all solver/scorer timings.")
    print(json.dumps(result, indent=2, sort_keys=True, allow_nan=False))
