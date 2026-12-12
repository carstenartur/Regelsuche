"""Numerical accounting of frozen native vectors; no fitting or symbolic parsing."""
import math
from pathlib import Path
import struct

import numpy as np

from external import matrix


def vector(path, count):
    data = Path(path).read_bytes()
    if len(data) != 4 + 8 * count or struct.unpack(">i", data[:4])[0] != count:
        raise ValueError("invalid prediction-vector length")
    return np.frombuffer(data[4:], dtype=">f8").astype(float)


def measured_vector(values, targets, train):
    wide = train.astype(np.longdouble)
    scale = max(np.longdouble("1e-12"), np.max(np.abs(wide - np.median(wide))))
    nonfinite = int(np.sum(~np.isfinite(values)))
    with np.errstate(all="ignore"):
        success = int(nonfinite == 0 and np.all(np.abs(values - targets) <= 1e-8 + 1e-6 * np.abs(targets)))
        error = float("inf")
        if nonfinite == 0:
            residual = (values.astype(np.longdouble) - targets.astype(np.longdouble)) / scale
            error = float(np.sqrt(np.mean(np.square(residual))))
    if math.isnan(error):
        error = float("inf")
    return {"numerical": success, "observed_nonfinite_points": nonfinite,
            "observed_nonfinite": int(nonfinite > 0), "nonfinite": int(nonfinite > 0),
            "invalid_points": nonfinite, "scaled_rmse": error,
            "rmse_overflow_with_finite_predictions": int(nonfinite == 0 and not math.isfinite(error)),
            "extreme": int(not math.isfinite(error) or error > 1e6)}


def native_case(work, arm, key, entry, fit, portfolio, process, native_rows):
    result = {"id": key, "solver": arm, "task": entry["task"], "family": entry["family"],
              "seed": entry["seed"], "train_sha256": entry["train_sha256"], "expression": fit["expression"],
              "fit_status": fit["status"], "fit_diagnostic": fit.get("diagnostic", ""),
              "fit_seconds": fit.get("fit_seconds", ""), "native_process_status": process["status"],
              "native_diagnostic": process.get("diagnostic", ""), "native_status": "unavailable",
              "missing_prediction": 1, "numerical": 0, "scaled_rmse": float("inf"),
              "nonfinite": 1, "observed_nonfinite": 0, "observed_nonfinite_points": 0,
              "invalid_points": 0, "extreme": 1, "external_rows": 0,
              "rmse_overflow_with_finite_predictions": 0, "ranked": len(portfolio),
              "java_complexity": int(fit["complexity"] or 0), "parameters": int(fit["parameters"] or 0),
              "availability": 0, "passing_candidates": 0, "unavailable_candidates": len(portfolio),
              "generation_status": entry["generation_status"]}
    available = {"id": key, "solver": arm, "passing_ranks": "", "unavailable_ranks": ""}
    if entry["generation_status"] != "ok":
        return result, available
    _, train = matrix(work / "panel/train" / (key + ".bin"))
    _, y = matrix(work / "panel/scoring" / (key + ".bin"))
    result.update(invalid_points=len(y), external_rows=len(y))
    selected = [(i, row) for i, row in enumerate(portfolio, 1) if row["selected"] == "1"]
    if fit["status"] == "ok" and (len(selected) != 1 or selected[0][1]["expression"] != fit["expression"]):
        raise ValueError("frozen selected model changed")
    if process["status"] != "ok":
        native_rows = []
    if native_rows:
        if len(native_rows) != len(portfolio) or [int(r["rank"]) for r in native_rows] != list(range(1, len(portfolio) + 1)):
            raise ValueError("native ranking differs from frozen ranking")
        if any(r["status"] not in ("ok", "unavailable") or r["strict"] not in ("0", "1") for r in native_rows):
            raise ValueError("invalid native candidate status")
        passing = [i for i, row in enumerate(native_rows, 1) if row["status"] == "ok" and row["strict"] == "1"]
        unknown = [i for i, row in enumerate(native_rows, 1) if row["status"] != "ok"]
        available.update(passing_ranks=",".join(map(str, passing)), unavailable_ranks=",".join(map(str, unknown)))
        result.update(availability=int(bool(passing)), passing_candidates=len(passing), unavailable_candidates=len(unknown))
        if selected:
            chosen = native_rows[selected[0][0] - 1]
            if chosen["status"] == "ok":
                values = vector(work / "native" / arm / (key + ".selected.bin"), len(y))
                measured = measured_vector(values, y, train)
                if measured["numerical"] != int(chosen["strict"]) or measured["observed_nonfinite_points"] != int(chosen["nonfinite"]):
                    raise ValueError("Java vector and native summary disagree")
                if chosen["source"] not in ("portable", "opaque_baseline_replay", "historical_training_replay"):
                    raise ValueError("unknown native reconstruction source")
                result.update(measured, missing_prediction=0, native_status=chosen["source"])
    else:
        available["unavailable_ranks"] = ",".join(str(i) for i in range(1, len(portfolio) + 1))
    return result, available


def quantile(values, p):
    if not values:
        raise ValueError("empty denominator")
    return sorted(values)[max(0, math.ceil(p * len(values)) - 1)]


def tail_gate(baseline, candidate):
    if math.isinf(baseline):
        return "inconclusive" if math.isinf(candidate) else "pass"
    return "pass" if candidate <= max(1.1 * baseline, baseline + 1e-8) else "fail"


def finite_json(value):
    if isinstance(value, float) and not math.isfinite(value):
        return "Infinity" if value > 0 else "-Infinity" if value < 0 else "NaN"
    if isinstance(value, dict):
        return {key: finite_json(item) for key, item in value.items()}
    if isinstance(value, (list, tuple)):
        return [finite_json(item) for item in value]
    return value


def paired(before, after):
    if set(before) != set(after) or len(before) != 768:
        raise ValueError("incomplete paired denominator")
    families = sorted({row["family"] for row in before.values()})
    if len(families) != 256:
        raise ValueError("incomplete family denominator")
    differences = []
    for family in families:
        keys = [key for key, row in before.items() if row["family"] == family]
        if len(keys) != 3 or any(after[key]["family"] != family for key in keys):
            raise ValueError("wrong family association")
        differences.append(np.mean([int(after[key]["numerical"]) - int(before[key]["numerical"]) for key in keys]))
    differences = np.asarray(differences)
    bootstrap = np.random.default_rng(2026121299).choice(differences, (20000, 256), replace=True).mean(axis=1)
    lower, upper = map(float, np.quantile(bootstrap, (.025, .975)))
    baseline = sum(int(row["numerical"]) for row in before.values()) / 768
    gain = float(differences.mean())
    return {"families": 256, "draws": 768, "absolute_gain": gain,
            "relative_gain": gain / baseline if baseline else (float("inf") if gain > 0 else 0),
            "cluster_ci95": [lower, upper], "bootstrap_replicates": 20000, "bootstrap_seed": 2026121299,
            "gained_ids": [key for key in before if int(after[key]["numerical"]) > int(before[key]["numerical"])],
            "lost_ids": [key for key in before if int(after[key]["numerical"]) < int(before[key]["numerical"])],
            "practical_gain_pass": bool(gain >= .05 and baseline > 0 and gain / baseline >= .20 and lower > 0)}


def summarize_numerical(rows):
    arms = ("submitted-joint", "translated")
    indexed = {arm: {row["id"]: row for row in rows if row["solver"] == arm} for arm in arms}
    if len(rows) != 1536 or any(len(value) != 768 for value in indexed.values()):
        raise ValueError("incomplete numerical Cartesian product")
    summary = {"arms": {}, "entry_authorized": False}
    for arm, group in indexed.items():
        values = list(group.values())
        errors = [float(r["scaled_rmse"]) for r in values]
        if any(math.isnan(error) or error < 0 for error in errors):
            raise ValueError("invalid scaled errors")
        result = {key: sum(int(r[key]) for r in values) for key in
                  ("numerical", "nonfinite", "observed_nonfinite", "observed_nonfinite_points",
                   "missing_prediction", "extreme", "availability", "rmse_overflow_with_finite_predictions")}
        result["process_failures"] = sum(r["fit_status"] in ("error", "timeout") for r in values)
        result["native_process_failures"] = sum(r["native_process_status"] in ("error", "timeout") for r in values)
        result["any_process_failures"] = sum(r["fit_status"] in ("error", "timeout") or
                                             r["native_process_status"] in ("error", "timeout") for r in values)
        result["generation_failures"] = sum(r["generation_status"] != "ok" for r in values)
        result["errors"] = {name: quantile(errors, p) for name, p in (("median", .5), ("p95", .95), ("p99", .99), ("max", 1))}
        summary["arms"][arm] = result
    comparison = paired(indexed[arms[0]], indexed[arms[1]])
    before, after = (summary["arms"][arm] for arm in arms)
    comparison["risk_gates"] = {key: "pass" if (after[key] - before[key]) / 768 <= .005 else "fail"
                               for key in ("process_failures", "native_process_failures", "any_process_failures", "nonfinite", "extreme")}
    comparison["risk_gates"].update({p: tail_gate(before["errors"][p], after["errors"][p]) for p in ("p95", "p99")})
    comparison["introduced_extreme_ids"] = [key for key in indexed[arms[0]] if int(indexed[arms[1]][key]["extreme"])
                                             and not int(indexed[arms[0]][key]["extreme"])]
    comparison["numerical_gates_pass"] = comparison["practical_gain_pass"] and all(v == "pass" for v in comparison["risk_gates"].values())
    summary["comparison"] = comparison
    return summary
