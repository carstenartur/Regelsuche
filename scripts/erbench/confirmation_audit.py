"""Bounded post-freeze diagnostics for the predeclared two-arm confirmation.

The unchanged isolated_score worker owns parsing and official symbolic scoring.
An independently committed export component preserves its completed prediction
vector even if a subsequent symbolic operation exits or exceeds the hard cap.
"""
from concurrent.futures import ThreadPoolExecutor
import math
import os
from pathlib import Path
import resource
import signal
import struct
import subprocess
import sys
import time

import confirmation as c

UNKNOWN = c.isolated.UNKNOWN


def limits(request):
    memory = request["settings"]["memory_mib"] * 1024 * 1024
    resource.setrlimit(resource.RLIMIT_AS, (memory, memory))
    resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
    resource.setrlimit(resource.RLIMIT_FSIZE, (1024 * 1024, 1024 * 1024))
    cpu = math.ceil(request["settings"]["deadline_seconds"]) + 1
    resource.setrlimit(resource.RLIMIT_CPU, (cpu, cpu))


def check_inputs(request):
    c.isolated.verify_files(request["code_files"])
    for info in request["matrices"].values():
        if c.sha(info["path"]) != info["sha256"]:
            raise ValueError("diagnostic matrix changed")


def symbolic_child(request_path, result_path):
    request = c.read_json(request_path)
    limits(request)
    check_inputs(request)
    import numpy as np
    import score
    original = score.strict_extrapolation

    def captured(text, x, y):
        predict = score.predict
        captured_values = []

        def record(*args):
            values = predict(*args)
            captured_values.append(values)
            return values

        score.predict = record
        try:
            verdict = original(text, x, y)
        finally:
            score.predict = predict
        if len(captured_values) != 1:
            raise ValueError("unexpected export prediction count")
        values = np.asarray(captured_values[0])
        if values.shape != (len(y),):
            raise ValueError("unexpected export vector shape")
        real = bool(np.isrealobj(values))
        body = values.astype(">f8" if real else ">c16").tobytes()
        base = Path(request["export_directory"])
        vector = base / "prediction.bin"
        c.bytes_once(vector, struct.pack(">i", len(y)) + body)
        check_inputs(request)
        c.receipt(base / "complete.json", {"schema": c.SCHEMA + "/export-component",
            "request_sha256": c.digest(request), "expression": text, "numerical": int(verdict),
            "kind": "real" if real else "complex", "count": len(y), "vector_sha256": c.sha(vector)})
        return verdict

    score.strict_extrapolation = captured
    c.isolated.worker(request_path, result_path)


def replacement_child(request_path, result_path):
    request = c.read_json(request_path)
    limits(request)
    check_inputs(request)
    sys.path.insert(0, str(Path(request["source"]) / "src"))
    import numpy as np
    from utils import predict
    from external import matrix
    counts = {}
    for name, info in request["matrices"].items():
        x, _ = matrix(Path(info["path"]))
        with np.errstate(all="ignore"):
            raw = np.asarray(predict(request["entry"]["expression"], x))
        # The original generation audit counts the author's raw predictions;
        # it neither changes the targets nor substitutes another generator.
        counts[name] = {"source_nonfinite_points": int(np.sum(~np.isfinite(raw))),
                        "raw_prediction_size": int(raw.size), "matrix_rows": len(x)}
    check_inputs(request)
    c.receipt(result_path, {"request_sha256": c.digest(request),
                           "result": {"status": "ok", "counts": counts}})


def process(request, directory, mode):
    """One child, hard wall/space limits, explicit exit and no resubmission."""
    directory.mkdir(parents=True, exist_ok=True)
    request_path, result_path = directory / "request.json", directory / "result.json"
    c.json_once(request_path, request)
    command = [sys.executable, "-B", str(c.HERE / "confirmation.py"), mode, str(os.getpid()),
               str(request_path), str(result_path)]
    return bounded_process(command, request, result_path, directory / "worker.log", mode == "_symbolic")


def bounded_process(command, request, result_path, log_path, symbolic):
    began = time.monotonic()
    with log_path.open("xb") as log:
        child = subprocess.Popen(command, stdout=log, stderr=subprocess.STDOUT,
            env=dict(os.environ, **c.isolated.ENVIRONMENT), start_new_session=True)
        timed_out = False
        try:
            child.wait(timeout=request["settings"]["deadline_seconds"])
        except subprocess.TimeoutExpired:
            timed_out = True
            kill_group(child)
        except BaseException:
            kill_group(child)
            raise
        finally:
            # Also reap a descendant left behind by an abnormal worker exit.
            kill_group(child)
    diagnostic = log_path.read_bytes()[:65536].decode("utf-8", errors="replace")
    status = "hard_timeout" if timed_out else "worker_exit" if child.returncode else None
    if status is None and not result_path.is_file():
        status = "missing_worker_result"
    result = None
    if status is None:
        try:
            value = c.checked(result_path)
            if set(value) != {"request_sha256", "result"} or value["request_sha256"] != c.digest(request):
                raise ValueError("child request binding mismatch")
            result = value["result"]
            if symbolic:
                c.isolated.validate_result(result)
            elif result.get("status") != "ok" or set(result.get("counts", {})) != {"training", "external"}:
                raise ValueError("incomplete replacement audit")
        except (OSError, ValueError, TypeError, KeyError) as error:
            status, diagnostic = "invalid_worker_result", str(error)
    if status:
        result = c.isolated.unknown(status, diagnostic) if symbolic else {"status": status, "counts": UNKNOWN, "diagnostic": diagnostic}
    result.update(exit_code=child.returncode, signal=-child.returncode if child.returncode < 0 else None,
                  seconds=time.monotonic() - began)
    return result


def kill_group(child):
    try:
        os.killpg(child.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    child.wait()


def export_component(request):
    base = Path(request["export_directory"])
    if not (base / "complete.json").exists():
        return None
    value = c.checked(base / "complete.json")
    if value.get("schema") != c.SCHEMA + "/export-component" or value.get("request_sha256") != c.digest(request):
        raise ValueError("export component identity mismatch")
    if type(value.get("numerical")) is not int or value["numerical"] not in (0, 1):
        raise ValueError("invalid independent export decision")
    if value.get("kind") not in ("real", "complex") or type(value.get("count")) is not int or value["count"] < 1:
        raise ValueError("invalid export vector metadata")
    vector = base / "prediction.bin"
    if c.sha(vector) != value["vector_sha256"] or vector.stat().st_size != 4 + value["count"] * (8 if value["kind"] == "real" else 16):
        raise ValueError("changed export vector")
    if struct.unpack(">i", vector.read_bytes()[:4])[0] != value["count"]:
        raise ValueError("export vector header mismatch")
    return value


def code_files(frozen):
    source = Path(frozen["source"])
    paths = list((source / "src").glob("*.py"))
    paths += [c.HERE / name for name in ("confirmation.py", "confirmation_audit.py", "confirmation_metrics.py",
               "isolated_score.py", "score.py", "external.py", "equations.py", "prepare.py")]
    return {str(path.resolve()): c.sha(path) for path in paths}


def plan(work, run, frozen, symbolic):
    fits = c.verify_fits(work)
    c.verify_native(work)
    c.verify_complete(work, "numerical")
    _, entries = c.panel_and_entries(work)
    models = {arm: {r["id"]: r for r in c.isolated.table(work / (arm + ".tsv"))} for arm in c.ARMS}
    jobs, associations = {}, []
    phase = "symbolic" if symbolic else "replacements"
    files = code_files(frozen)
    for key in fits["ids"]:
        entry = entries[key]
        for arm in c.ARMS if symbolic else (None,):
            model = models[arm][key] if symbolic else None
            identity = {"id": key, "expression": model["expression"], "status": model["status"]} if symbolic else {"id": key}
            job_id = c.digest(identity)
            associations.append({"id": key, "arm": arm, "job": job_id})
            if job_id in jobs:
                continue
            matrices = {} if entry["generation_status"] != "ok" else {
                "external": {"path": str(work / "panel/scoring" / (key + ".bin")), "sha256": entry["external_sha256"]},
                "training": {"path": str(work / "panel/train" / (key + ".bin")), "sha256": entry["train_sha256"]}}
            request = c.request_identity(run, phase, job_id, fit_freeze_sha256=c.sha(work / "fits.complete.json"),
                numerical_sha256=c.sha(work / "native-results.tsv"), source=frozen["source"], code_files=files,
                draw_id=key, matrices=matrices, entry=entry, settings={"memory_mib": 768, "deadline_seconds": 30,
                    "official_recovery_seconds": 10, "identity_seconds": 4}, eligible=bool(matrices) and (not symbolic or model["status"] == "ok"))
            if symbolic:
                request.update(job={**identity, "entry": entry, "matrix": matrices.get("external")},
                               export_directory=str(work / "exports" / job_id))
            jobs[job_id] = request
    return {"schema": c.SCHEMA + "/" + phase + "-plan", "jobs": jobs, "associations": associations}


def diagnostic_inventory(work, phase):
    bases = [work / "receipts" / phase, work / "diagnostics" / phase]
    if phase == "symbolic":
        bases.append(work / "exports")
    return [p for base in bases for p in base.rglob("*") if p.is_file()] + [work / (phase + "-plan.json")]


def verify_diagnostics(work, phase):
    value = c.verify_complete(work, phase)
    if c.tracked_files(work, diagnostic_inventory(work, phase)) != value["files"]:
        raise ValueError("diagnostic evidence file set changed: " + phase)
    return value


def diagnostic_phase(args, symbolic):
    work = args.work.resolve()
    run, frozen = c.work_runtime(work)
    phase = "symbolic" if symbolic else "replacements"
    design = plan(work, run, frozen, symbolic)
    c.json_once(work / (phase + "-plan.json"), design)
    keys = list(design["jobs"])
    c.progress_inventory(work, phase, keys)
    if (work / (phase + ".complete.json")).exists():
        verify_diagnostics(work, phase)
        return
    if not args.resume and any((work / "receipts" / phase / "started").glob("*.json")):
        raise ValueError("existing diagnostic attempts require --resume")

    def one(key):
        request = design["jobs"][key]
        state, result = c.existing_attempt(work, phase, key, request)
        if state == "complete":
            if symbolic and result["export"] != export_component(request):
                raise ValueError("completed export component changed")
            return
        directory = work / "diagnostics" / phase / key
        verdict = c.isolated.unknown("not_scored", "interrupted attempt; no retry") if symbolic else {
            "status": "interrupted", "counts": UNKNOWN, "diagnostic": "interrupted attempt; no retry"}
        if state == "new":
            c.start_attempt(work, phase, key, request)
            if request["eligible"]:
                verdict = process(request, directory, "_symbolic" if symbolic else "_replacements")
            else:
                verdict = c.isolated.unknown("not_scored", "no successful frozen fit or generated draw") if symbolic else {
                    "status": "not_applicable", "counts": UNKNOWN, "diagnostic": "generation failed"}
        c.archive_unpublished(work, [directory] + ([Path(request["export_directory"])] if symbolic else []))
        paths = [p for p in directory.rglob("*") if p.is_file()]
        if symbolic:
            exported = export_component(request)
            if exported and verdict["export_extrapolation"] != UNKNOWN and exported["numerical"] != verdict["export_extrapolation"]:
                raise ValueError("independent export and scorer decision differ")
            result = {"symbolic": verdict, "export": exported}
            paths.extend(p for p in Path(request["export_directory"]).rglob("*") if p.is_file())
        else:
            result = verdict
        c.end_attempt(work, phase, key, request, result, paths)

    with ThreadPoolExecutor(max_workers=2) as pool:
        for count, _ in enumerate(pool.map(one, keys), 1):
            if count % 32 == 0:
                print(c.isolated.canonical({"phase": phase, "accounted_for": count, "jobs": len(keys)}).decode(), flush=True)
    c.progress_inventory(work, phase, keys, complete=True)
    c.verify_fits(work)
    c.verify_native(work)
    c.verify_runtime(Path(run["runtime_freeze"]))
    c.receipt(work / (phase + ".complete.json"), {"schema": c.SCHEMA + "/" + phase,
              "files": c.tracked_files(work, diagnostic_inventory(work, phase))})


def symbolic_rows(work):
    import numpy as np
    import confirmation_metrics as metrics
    from external import matrix
    design = c.read_json(work / "symbolic-plan.json")
    native = {(r["solver"], r["id"]): r for r in c.isolated.table(work / "native-results.tsv")}
    rows = []
    for association in design["associations"]:
        key, arm, job = association["id"], association["arm"], association["job"]
        request = design["jobs"][job]
        state, result = c.existing_attempt(work, "symbolic", job, request)
        if state != "complete":
            raise ValueError("incomplete symbolic association")
        value, component = result["symbolic"], result["export"]
        c.isolated.validate_result(value)
        if component != export_component(request):
            raise ValueError("export binding changed")
        original = native[(arm, key)]
        row = {"id": key, "solver": arm, "job": job, "raw_expression": request["job"]["expression"], **value,
               "fit_status": request["job"]["status"], "symbolic_applicable": int(request["eligible"]),
               "export_kind": UNKNOWN if component is None else component["kind"],
               "export_numerical": UNKNOWN if component is None else component["numerical"],
               "native_numerical": original["numerical"], "native_status": original["native_status"],
               "native_missing": original["missing_prediction"], "comparable": 0, "decision_disagreement": UNKNOWN,
               "finite_mask_disagreements": UNKNOWN, "vector_bytes_equal": UNKNOWN, "max_absolute_difference": UNKNOWN}
        available = original["missing_prediction"] == "0" and original["native_status"] in (
            "portable", "opaque_baseline_replay", "historical_training_replay")
        if component is not None and available:
            row.update(comparable=1, decision_disagreement=int(component["numerical"] != int(original["numerical"])))
            data = Path(request["export_directory"]) / "prediction.bin"
            if component["kind"] == "real":
                exported = metrics.vector(data, component["count"])
                native_path = work / "native" / arm / (key + ".selected.bin")
                values = metrics.vector(native_path, component["count"])
                mask = np.isfinite(values) & np.isfinite(exported)
                row.update(vector_bytes_equal=int(data.read_bytes() == native_path.read_bytes()),
                           finite_mask_disagreements=int(np.sum(np.isfinite(values) != np.isfinite(exported))),
                           max_absolute_difference=float(np.max(np.abs(values[mask].astype(np.longdouble) - exported[mask].astype(np.longdouble)))) if np.any(mask) else UNKNOWN)
        rows.append(row)
    if len(rows) != 1536 or len({(r["solver"], r["id"]) for r in rows}) != 1536:
        raise ValueError("incomplete symbolic association Cartesian product")
    return rows


def summarize(args):
    import confirmation_metrics as metrics
    work = args.work.resolve()
    run, _ = c.work_runtime(work)
    c.verify_fits(work)
    c.verify_native(work)
    c.verify_complete(work, "numerical")
    verify_diagnostics(work, "symbolic")
    verify_diagnostics(work, "replacements")
    rows = symbolic_rows(work)
    c.table_write(work / "symbolic-results.tsv", rows)
    summary = metrics.summarize_numerical(c.isolated.table(work / "native-results.tsv"))
    summary["symbolic"] = {}
    for arm in c.ARMS:
        group = [r for r in rows if r["solver"] == arm]
        summary["symbolic"][arm] = {"rows": len(group), "official_recovery": sum(r["recovery"] == 1 for r in group),
            "identity": sum(r["relation"] == "identity" for r in group), "recovery_unknown": sum(r["recovery"] == UNKNOWN for r in group),
            "identity_unknown": sum(r["relation"] == UNKNOWN for r in group), "export_numerical": sum(r["export_numerical"] == 1 for r in group),
            "export_unknown": sum(r["export_numerical"] == UNKNOWN for r in group), "comparable": sum(r["comparable"] for r in group),
            "not_applicable_failed_fits": sum(not r["symbolic_applicable"] for r in group),
            "applicable_recovery_unknown": sum(r["symbolic_applicable"] and r["recovery"] == UNKNOWN for r in group),
            "applicable_identity_unknown": sum(r["symbolic_applicable"] and r["relation"] == UNKNOWN for r in group),
            "applicable_export_unknown": sum(r["symbolic_applicable"] and r["export_numerical"] == UNKNOWN for r in group),
            "decision_disagreement_ids": [r["id"] for r in group if r["decision_disagreement"] == 1],
            "finite_mask_disagreement_ids": [r["id"] for r in group if r["finite_mask_disagreements"] not in (0, UNKNOWN)],
            "missing_native_ids": [r["id"] for r in group if r["native_missing"] == "1"]}
    design = c.read_json(work / "replacements-plan.json")
    replacements = []
    for key, request in design["jobs"].items():
        state, result = c.existing_attempt(work, "replacements", key, request)
        if state != "complete":
            raise ValueError("incomplete replacement accounting")
        replacements.append({"id": request["draw_id"], "task": request["entry"]["task"], "job": key, **result})
    c.json_once(work / "target-replacements.json", replacements)
    summary["target_replacement_audit"] = {"draws": len(replacements), "unknown": sum(r["status"] not in ("ok", "not_applicable") for r in replacements),
        "not_applicable_generation_failures": sum(r["status"] == "not_applicable" for r in replacements),
        "source_nonfinite_points": {name: sum(r["counts"][name]["source_nonfinite_points"] for r in replacements if r["status"] == "ok")
                                    for name in ("training", "external")}}
    summary["additional_gates"] = additional_gates(rows, summary["target_replacement_audit"]["unknown"])
    summary["qualification"] = "PASS" if summary["comparison"]["numerical_gates_pass"] and all(summary["additional_gates"].values()) else "NOT_QUALIFIED"
    summary["entry_authorized"] = False
    summary["limitations"] = ["Official recovery 0 is a failed bounded test, not a mathematical disproof; author-internal 2-second False timeouts are not distinguishable.",
        "Equal binary decisions do not establish bitwise vector or general domain equality; recorded per-draw vectors permit only the stated sample comparisons.",
        "Any unknown/failed additional condition prevents qualification; no submission is authorized by this report."]
    c.json_once(work / "summary.json", metrics.finite_json(summary))
    c.verify_runtime(Path(run["runtime_freeze"]))
    # Seal the entire work product, including interrupted raw artifacts. Locks
    # and this final seal are deliberately excluded to avoid self-reference.
    paths = final_paths(work)
    c.receipt(work / "complete.json", {"schema": c.SCHEMA + "/complete", "files": c.tracked_files(work, paths),
              "qualification": summary["qualification"], "entry_authorized": False})
    print(c.isolated.canonical({"qualification": summary["qualification"], "entry_authorized": False}).decode())


def verify_final(work):
    value = c.checked(work / "complete.json")
    paths = final_paths(work)
    if c.tracked_files(work, paths) != value["files"]:
        raise ValueError("final work product changed")
    c.verify_artifacts(work, value["files"])
    return value


def final_paths(work):
    return [p for p in work.rglob("*") if p.is_file() and p != work / "complete.json" and p.name != ".execution.lock"
            and work / "unpublished-atomic-artifacts" not in p.parents]


def additional_gates(rows, replacement_unknown):
    applicable = [r for r in rows if r["solver"] == "translated" and r["symbolic_applicable"]]
    return {"symbolic_complete": all(r["recovery"] != UNKNOWN and r["relation"] != UNKNOWN and r["export_numerical"] != UNKNOWN for r in applicable),
            "native_complete": all(r["native_missing"] == "0" for r in applicable),
            "export_decisions_agree": all(r["comparable"] == 1 and r["decision_disagreement"] == 0 for r in applicable),
            "export_real_and_finite_masks_agree": all(r["export_kind"] == "real" and r["finite_mask_disagreements"] == 0 for r in applicable),
            "target_replacement_audit_complete": replacement_unknown == 0}
