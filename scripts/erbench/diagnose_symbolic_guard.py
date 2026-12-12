"""Diagnose every frozen symbolic job separately; never change original results."""
import argparse
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
import copy
import os
from pathlib import Path
import re
import sys

import confirmation as c
import confirmation_audit as audit

SCHEMA = "erbench-symbolic-guard-diagnostic/v1"
PHASE = "guard-diagnostic"
PROTOCOL = c.ROOT / "docs/research/erbench/symbolic-signal-guard-20261212/DIAGNOSTIC_PLAN.md"
SETTINGS = {"deadline_seconds": 30, "memory_mib": 768,
            "official_recovery_seconds": 10, "identity_seconds": 4}


def original_state(original):
    seal = audit.verify_final(original)
    summary = c.read_json(original / "summary.json")
    if seal.get("qualification") != "NOT_QUALIFIED" or summary.get("qualification") != "NOT_QUALIFIED":
        raise ValueError("diagnostic requires the preserved unqualified original completion")
    design = c.read_json(original / "symbolic-plan.json")
    jobs, associations = design["jobs"], design["associations"]
    if design.get("schema") != c.SCHEMA + "/symbolic-plan" or not jobs:
        raise ValueError("wrong or empty original symbolic plan")
    if (set(a["job"] for a in associations) != set(jobs)
            or len({(a["arm"], a["id"]) for a in associations}) != len(associations)
            or len(associations) != sum(a["rows"] for a in summary["symbolic"].values())):
        raise ValueError("incomplete original job associations")
    files, results, sources = {}, {}, set()
    for key, request in jobs.items():
        if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,127}", key) or request["id"] != key:
            raise ValueError("invalid original job identity")
        if request["settings"] != SETTINGS:
            raise ValueError("original diagnostic limits differ")
        sources.add(request["source"])
        for path, digest in request["code_files"].items():
            if path in files and files[path] != digest:
                raise ValueError("inconsistent original source identity")
            files[path] = digest
        state, result = c.existing_attempt(original, "symbolic", key, request)
        if state != "complete" or result["export"] != audit.export_component(request):
            raise ValueError("incomplete original symbolic job or export")
        results[key] = result
    if len(sources) != 1:
        raise ValueError("original jobs must share one author source")
    c.isolated.verify_files(files)
    run = c.checked(original / "run.json")
    frozen_path = Path(run["runtime_freeze"])
    if c.sha(frozen_path) != run["runtime_sha256"]:
        raise ValueError("original runtime freeze changed")
    frozen = c.checked(frozen_path)
    return design, results, frozen, sources.pop()


def code_files(source):
    result = audit.code_files({"source": source})
    for path in (Path(__file__), c.HERE / "test_diagnose_symbolic_guard.py", PROTOCOL):
        result[str(path.resolve())] = c.sha(path)
    return result


def requests(design, binding, output):
    result = {}
    for key, original in design["jobs"].items():
        request = copy.deepcopy(original)
        request.update(phase=PHASE, runtime_sha256=c.digest(binding),
                       original_request_sha256=c.digest(original), code_files=binding["code_files"],
                       export_directory=str(output / "exports" / key))
        result[key] = request
    return result


def plan(original, output):
    original, output = original.resolve(), output.resolve()
    if output.is_relative_to(original) or original.is_relative_to(output):
        raise ValueError("original and diagnostic directories must be disjoint")
    if output.exists():
        raise ValueError("diagnostic output must be new")
    design, _, frozen, source = original_state(original)
    runtime = c.runtime_identity()
    if runtime != frozen["runtime"]:
        raise ValueError("use the unchanged original Python runtime and package implementations")
    cpus = frozen["cpus"]
    if len(cpus) != 2 or not set(cpus) <= os.sched_getaffinity(0):
        raise ValueError("both original CPUs must be available")
    binding = {"schema": SCHEMA + "/binding", "original": str(original),
        "original_completion_sha256": c.sha(original / "complete.json"),
        "original_plan_sha256": c.sha(original / "symbolic-plan.json"),
        "original_summary_sha256": c.sha(original / "summary.json"),
        "code_files": code_files(source), "runtime": runtime, "cpus": cpus,
        "workers": 2, "diagnostic_only": True, "output": str(output)}
    output.mkdir(parents=True, exist_ok=False)
    c.receipt(output / "plan.json", {"schema": SCHEMA + "/plan", "binding": binding,
        "jobs": requests(design, binding, output), "associations": design["associations"]})
    return {"unique_jobs": len(design["jobs"]), "associations": len(design["associations"]),
            "plan_sha256": c.sha(output / "plan.json"), "diagnostic_only": True}


def verify_plan(output):
    value = c.checked(output / "plan.json")
    binding = value["binding"]
    if (value.get("schema") != SCHEMA + "/plan" or binding.get("schema") != SCHEMA + "/binding"
            or binding.get("diagnostic_only") is not True or binding.get("workers") != 2
            or binding.get("output") != str(output)):
        raise ValueError("wrong diagnostic plan")
    original = Path(binding["original"])
    if output.is_relative_to(original) or original.is_relative_to(output):
        raise ValueError("original and diagnostic directories overlap")
    for name, field in (("complete.json", "original_completion_sha256"),
                        ("symbolic-plan.json", "original_plan_sha256"),
                        ("summary.json", "original_summary_sha256")):
        if c.sha(original / name) != binding[field]:
            raise ValueError("original completion changed")
    design, original_results, frozen, source = original_state(original)
    c.isolated.verify_files(binding["code_files"])
    if binding["code_files"] != code_files(source) or c.runtime_identity() != binding["runtime"]:
        raise ValueError("diagnostic code or runtime changed")
    if binding["runtime"] != frozen["runtime"] or binding["cpus"] != frozen["cpus"]:
        raise ValueError("diagnostic must retain the original runtime and CPUs")
    if value["jobs"] != requests(design, binding, output) or value["associations"] != design["associations"]:
        raise ValueError("diagnostic job requests or associations changed")
    return value, original_results


def finish(output, design, originals):
    rows, jobs = [], {}
    for key, request in design["jobs"].items():
        state, result = c.existing_attempt(output, PHASE, key, request)
        if state != "complete" or result["export"] != audit.export_component(request):
            raise ValueError("incomplete diagnostic job or export")
        old, new = originals[key], result
        old_export, new_export = old["export"], new["export"]
        row = {"job": key, "original_status": old["symbolic"]["status"],
            "diagnostic_status": new["symbolic"]["status"],
            "original_recovery": old["symbolic"]["recovery"],
            "diagnostic_recovery": new["symbolic"]["recovery"],
            "original_relation": old["symbolic"]["relation"],
            "diagnostic_relation": new["symbolic"]["relation"],
            "original_signal": old["symbolic"].get("signal"),
            "diagnostic_signal": new["symbolic"].get("signal"),
            "export_bytes_equal": c.isolated.UNKNOWN if old_export is None or new_export is None
                else int(old_export["vector_sha256"] == new_export["vector_sha256"]),
            "original_export": c.isolated.UNKNOWN if old_export is None else old_export["numerical"],
            "diagnostic_export": c.isolated.UNKNOWN if new_export is None else new_export["numerical"]}
        jobs[key] = row
    for association in design["associations"]:
        rows.append({**association, **jobs[association["job"]]})
    c.table_write(output / "jobs.tsv", jobs.values())
    c.table_write(output / "associations.tsv", rows)
    summary = {"schema": SCHEMA + "/summary", "diagnostic_only": True,
        "original_qualification": "NOT_QUALIFIED", "entry_authorized": False,
        "unique_jobs": len(jobs), "associations": len(rows),
        "job_status_transitions": dict(sorted(Counter(
            r["original_status"] + " -> " + r["diagnostic_status"] for r in jobs.values()).items())),
        "export_byte_disagreement_jobs": [key for key, r in jobs.items() if r["export_bytes_equal"] == 0],
        "export_comparison_unknown_jobs": [key for key, r in jobs.items() if r["export_bytes_equal"] == c.isolated.UNKNOWN],
        "arms": {}}
    for arm in sorted({r["arm"] for r in rows}):
        group = [r for r in rows if r["arm"] == arm]
        counts = {"rows": len(group)}
        for prefix in ("original", "diagnostic"):
            counts[prefix + "_bounded_recovery"] = sum(r[prefix + "_recovery"] == 1 for r in group)
            counts[prefix + "_recovery_unknown"] = sum(r[prefix + "_recovery"] == c.isolated.UNKNOWN for r in group)
            counts[prefix + "_identity"] = sum(r[prefix + "_relation"] == "identity" for r in group)
            counts[prefix + "_identity_unknown"] = sum(r[prefix + "_relation"] == c.isolated.UNKNOWN for r in group)
        summary["arms"][arm] = counts
    c.json_once(output / "summary.json", summary)
    verify_plan(output)
    c.receipt(output / "complete.json", {"schema": SCHEMA + "/complete", "qualification": "DIAGNOSTIC_ONLY",
        "files": c.tracked_files(output, audit.final_paths(output))})
    return summary


def run(output, resume=False):
    output = output.resolve()
    design, originals = verify_plan(output)
    cpus = set(design["binding"]["cpus"])
    previous_affinity = os.sched_getaffinity(0)
    if not cpus <= previous_affinity:
        raise ValueError("original CPUs no longer available")
    with c.work_lock(output):
        if (output / "complete.json").exists():
            audit.verify_final(output)
            return c.read_json(output / "summary.json")
        if not resume and any((output / "receipts" / PHASE / "started").glob("*.json")):
            raise ValueError("existing diagnostic attempts require --resume")
        keys = sorted(design["jobs"])
        c.progress_inventory(output, PHASE, keys)

        def one(key):
            request = design["jobs"][key]
            state, result = c.existing_attempt(output, PHASE, key, request)
            if state == "complete":
                if result["export"] != audit.export_component(request):
                    raise ValueError("completed diagnostic export changed")
                return
            directory = output / "diagnostics" / key
            verdict = c.isolated.unknown("not_scored", "interrupted diagnostic attempt; no retry")
            if state == "new":
                c.start_attempt(output, PHASE, key, request)
                if request["eligible"]:
                    verdict = audit.process(request, directory, "_symbolic")
                else:
                    verdict = c.isolated.unknown("not_scored", "original job has no successful frozen fit")
            c.archive_unpublished(output, [directory, Path(request["export_directory"])])
            paths = [p for base in (directory, Path(request["export_directory"])) for p in base.rglob("*") if p.is_file()]
            c.end_attempt(output, PHASE, key, request,
                {"symbolic": verdict, "export": audit.export_component(request)}, paths)

        try:
            os.sched_setaffinity(0, cpus)
            with ThreadPoolExecutor(max_workers=2) as pool:
                for count, _ in enumerate(pool.map(one, keys), 1):
                    if count % 32 == 0:
                        print(c.isolated.canonical({"diagnostic_accounted_for": count, "jobs": len(keys)}).decode(), flush=True)
        finally:
            os.sched_setaffinity(0, previous_affinity)
        c.progress_inventory(output, PHASE, keys, complete=True)
        return finish(output, design, originals)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    prepare = commands.add_parser("plan")
    prepare.add_argument("original", type=Path)
    prepare.add_argument("output", type=Path)
    execute = commands.add_parser("run")
    execute.add_argument("output", type=Path)
    execute.add_argument("--resume", action="store_true")
    args = parser.parse_args()
    if not sys.dont_write_bytecode:
        raise ValueError("start the diagnostic with python -B")
    result = plan(args.original, args.output) if args.command == "plan" else run(args.output, args.resume)
    print(c.isolated.canonical(result).decode())


if __name__ == "__main__":
    main()
