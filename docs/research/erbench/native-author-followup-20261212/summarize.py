"""Account for the complete fixed technical panel; no fitting or method selection."""
import argparse
from collections import Counter
import csv
import gzip
import importlib.util
import io
import math
from pathlib import Path
import struct
import sys

ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT / "scripts/erbench"))
import confirmation as c
import native_author_followup as n
from confirmation_metrics import measured_vector, quantile, finite_json, vector
from external import matrix
import numpy as np
import equations

# Use the product's reviewed portable audit statistic, not a second implementation.
sys.modules["regelsuche_srbench_equations"] = equations
spec = importlib.util.spec_from_file_location("current_followup_regressor",
    ROOT / "research/srbench/experiment/methods/regelsuche/regressor.py")
regressor = importlib.util.module_from_spec(spec)
spec.loader.exec_module(regressor)


def load_component(directory, name, request):
    receipt = directory / (name + ".json")
    if not receipt.is_file():
        return None, {"status": "unavailable"}
    info = c.checked(receipt)
    if info["request_sha256"] != c.digest(request):
        raise ValueError("different component request")
    if info["status"] != "ok":
        return None, info
    path = directory / (name + ".bin")
    if c.sha(path) != info["vector_sha256"]:
        raise ValueError("changed component vector")
    data = path.read_bytes()
    if info["kind"] not in ("real", "complex") or struct.unpack(">i", data[:4])[0] != info["count"]:
        raise ValueError("invalid component vector")
    dtype = ">f8" if info["kind"] == "real" else ">c16"
    expected = 4 + info["count"] * (8 if info["kind"] == "real" else 16)
    if len(data) != expected:
        raise ValueError("invalid component length")
    return np.frombuffer(data[4:], dtype=dtype).copy(), info


def measurement(values, y, train):
    if values is None:
        return {"numerical": 0, "missing_prediction": 1, "scaled_rmse": float("inf"),
                "observed_nonfinite_points": 0, "extreme": 1, "complex_predictions": 0}
    if not np.isrealobj(values):
        return {"numerical": 0, "missing_prediction": 0, "scaled_rmse": float("inf"),
                "observed_nonfinite_points": int(np.sum(~np.isfinite(values))),
                "extreme": 1, "complex_predictions": 1}
    return {**measured_vector(values, y, train), "missing_prediction": 0, "complex_predictions": 0}


def summarize_rows(rows):
    stats = {}
    for name in ("native", "display_ast", "submission_ast", "author"):
        observed = [row[name] for row in rows]
        errors = [value["scaled_rmse"] for value in observed]
        stats[name] = {"denominator": 768, **{key: sum(value[key] for value in observed) for key in (
            "numerical", "missing_prediction", "observed_nonfinite_points", "extreme", "complex_predictions")},
            "observed_nonfinite_cases": sum(value["observed_nonfinite_points"] > 0 for value in observed),
            "rmse": {"median": quantile(errors, .5), "p95": quantile(errors, .95),
                     "p99": quantile(errors, .99), "maximum": max(errors)}}
    return stats


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("work", type=Path)
    args = parser.parse_args()
    work = args.work.resolve()
    with c.work_lock(work):
        frozen, prepared = n.verified(work)
        for phase in ("fits", "native", "author"):
            complete = c.checked(work / (phase + ".complete.json"))
            if complete["cases"] != 768:
                raise ValueError("incomplete phase")
            c.verify_artifacts(work, complete["files"])
        opened = c.checked(work / "evaluation.opened.json")
        c.verify_artifacts(work, opened["files"])
        entries = c.read_json(work / "panel/scoring/manifest.json")
        rows = []
        for key in prepared["ids"]:
            fit_directory = work / "attempts/fit" / key
            native_directory = work / "attempts/native" / key
            author_directory = work / "attempts/author" / key
            fit_process = c.checked(fit_directory / "completed.json")["result"]
            fit = n.successful_fit(work, key)
            native_process = c.checked(native_directory / "completed.json")["result"]
            author_process = c.checked(author_directory / "completed.json")["result"]
            request = c.checked(author_directory / "started.json")
            x, y = matrix(work / "panel/scoring" / (key + ".bin"))
            _, train = matrix(work / "panel/train" / (key + ".bin"))
            values = vector(native_directory / "prediction.bin", len(y)) if native_process["status"] == "ok" else None
            row = {"id": key, "family": entries[key]["family"], "seed": entries[key]["seed"],
                "training_sha256": c.sha(work / "panel/train" / (key + ".bin")),
                "evaluation_sha256": c.sha(work / "panel/scoring" / (key + ".bin")),
                "external_rows": len(y), "fit_process_status": fit_process["status"],
                "fit_status": fit_process.get("fit_status", "unavailable"),
                "native_process_status": native_process["status"], "author_process_status": author_process["status"],
                "native_export_status": fit.get("native_status", "unavailable") if fit else "unavailable",
                "native_limitations": fit.get("native_limitations", []) if fit else [],
                "expression": fit["expression"] if fit else "",
                "training_transport_equal": fit.get("training_transport_equal", "unavailable") if fit else "unavailable",
                "complexity": fit.get("complexity") if fit else None,
                "fit_seconds": fit_process.get("seconds"),
                "native": measurement(values, y, train), "components": {}, "comparison": {}}
            for name in ("display_ast", "submission_ast", "author"):
                predicted, component = load_component(author_directory, name, request)
                row["components"][name] = component
                row[name] = measurement(predicted, y, train)
                if values is not None and predicted is not None and np.isrealobj(predicted):
                    comparison = regressor._prediction_comparison(values, predicted)
                    with np.errstate(all="ignore"):
                        comparison["within_historical_pointwise_tolerance"] = bool(
                            np.isfinite(values).all() and np.isfinite(predicted).all()
                            and np.all(np.abs(predicted - values) <= 1e-8 + 1e-6 * np.abs(values)))
                    comparison["strict_decisions_agree"] = row["native"]["numerical"] == row[name]["numerical"]
                    row["comparison"][name] = comparison
            symbolic = author_process.get("author", {})
            row["recovery"] = symbolic.get("recovery", "UNKNOWN")
            row["relation"] = symbolic.get("relation", "UNKNOWN")
            row["author_status"] = symbolic.get("status", author_process["status"])
            row["diagnostics"] = symbolic.get("diagnostics", {})
            rows.append(row)
        if len(rows) != 768 or len({row["id"] for row in rows}) != 768:
            raise ValueError("wrong final denominator")
        historical_path = ROOT / "docs/research/erbench/confirmation-20261212/completed/native-results.tsv.gz"
        with gzip.open(historical_path, "rt") as stream:
            previous = {row["id"]: row for row in csv.DictReader(stream, delimiter="\t") if row["solver"] == "translated"}
        if set(previous) != {row["id"] for row in rows}:
            raise ValueError("different historical denominator")
        summary = {"schema": n.SCHEMA + "/summary", "product_commit": n.PRODUCT,
            "harness_commit": frozen["harness_commit"], "runtime_sha256": c.sha(work / "runtime.json"),
            "cases": 768, "families": len({row["family"] for row in rows}),
            "external_rows": sum(row["external_rows"] for row in rows),
            "technical_execution": "completed_with_all_attempts_retained", "entry_authorized": False,
            "independent_confirmation": False, "historical_qualification": "NOT_QUALIFIED",
            "observations_regenerated": False, "retried_started_cases": 0,
            "phase_status_counts": {name: dict(Counter(row[name] for row in rows)) for name in (
                "fit_process_status", "fit_status", "native_process_status", "author_process_status", "author_status")},
            "native_export_status": dict(Counter(row["native_export_status"] for row in rows)),
            "native_limitation_counts": dict(Counter(item for row in rows for item in row["native_limitations"])),
            "training_transport_counts": dict(Counter(str(row["training_transport_equal"]) for row in rows)),
            "log1p_selected_displays": sum("log1p(" in row["expression"] for row in rows),
            "numerical": summarize_rows(rows),
            "symbolic": {"recovery_known": sum(row["recovery"] in (0, 1) for row in rows),
                         "recovery_positive": sum(row["recovery"] == 1 for row in rows),
                         "recovery_unknown": sum(row["recovery"] == "UNKNOWN" for row in rows),
                         "relations": dict(Counter(row["relation"] for row in rows))},
            "historical_translated": {"path": str(historical_path.relative_to(ROOT)), "sha256": c.sha(historical_path),
                "native_strict": sum(int(row["numerical"]) for row in previous.values()),
                "current_native_gained_ids": [row["id"] for row in rows if row["native"]["numerical"] > int(previous[row["id"]]["numerical"])],
                "current_native_lost_ids": [row["id"] for row in rows if row["native"]["numerical"] < int(previous[row["id"]]["numerical"])],
                "missing_current_native_ids": [row["id"] for row in rows if row["native"]["missing_prediction"]]},
            "comparisons": {}}
        for name in ("display_ast", "submission_ast", "author"):
            comparable = [row["comparison"][name] for row in rows if name in row["comparison"]]
            summary["comparisons"][name] = {"comparable_cases": len(comparable),
                "unavailable_cases": 768 - len(comparable),
                "pointwise_tolerance_agreements": sum(value["within_historical_pointwise_tolerance"] for value in comparable),
                "strict_decision_agreements": sum(value["strict_decisions_agree"] for value in comparable),
                "statistics": {key: {"sum": sum(value[key] for value in comparable),
                                     "maximum": max((value[key] for value in comparable), default=None)}
                    for key in (comparable[0].keys() if comparable else [])
                    if key not in ("within_historical_pointwise_tolerance", "strict_decisions_agree")}}
        summary["implementation_checks"] = {
            "all_fits_successful": all(row["fit_status"] == "ok" for row in rows),
            "all_selected_native_programs_available": all(row["native_export_status"] == "available" for row in rows),
            "all_training_native_transports_equal": all(row["training_transport_equal"] is True for row in rows),
            "all_native_vectors_available": all(row["native"]["missing_prediction"] == 0 for row in rows),
            "all_actual_author_vectors_available": all(row["author"]["missing_prediction"] == 0 for row in rows),
            "all_author_recovery_calls_resolved": all(row["recovery"] in (0, 1) for row in rows)}
        output = work / "analysis"
        c.bytes_once(output / "cases.json.gz", gzip.compress(isolated_canonical(finite_json(rows)), mtime=0))
        c.json_once(output / "summary.json", finite_json(summary))
        c.receipt(work / "complete.json", {"schema": n.SCHEMA + "/complete", "cases": 768,
            "entry_authorized": False, "runtime_sha256": c.sha(work / "runtime.json"),
            "files": c.tracked_files(work, [work / name for name in (
                "prepared.json", "runtime.json", "pre-fit-review.json", "fits.complete.json",
                "evaluation.opened.json", "native.complete.json", "author.complete.json",
                "analysis/cases.json.gz", "analysis/summary.json")])})
        print((output / "summary.json").read_text())


def isolated_canonical(value):
    return c.isolated.canonical(value)


if __name__ == "__main__":
    main()
