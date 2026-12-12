"""A separate, restartable audit of frozen ERBench exports; never refit a model.

Each distinct raw selected expression is scored once per draw in a disposable
process. The existing author recovery and strict-identity time limits stay at
10 and 4 seconds. Infrastructure failures are UNKNOWN, not failed identities.
Native Java evidence, when supplied, is copied unchanged and never recomputed.
"""
import argparse
from collections import Counter
from concurrent.futures import FIRST_COMPLETED, ThreadPoolExecutor, wait
import csv
import hashlib
import importlib.metadata
import json
import math
import os
from pathlib import Path
import re
import resource
import signal
import struct
import subprocess
import sys
import tempfile
import time


SCHEMA = "erbench-isolated-symbolic-audit/v1"
REVISION = "95bf15c27de68c3f170ca6140d2e4a811c60344f"
HERE = Path(__file__).resolve().parent
DEFAULT_UPSTREAM_MANIFEST = HERE.parents[1] / "docs/research/hybridsr/erbench-prequalification/initial-source-manifest.json"
DEFAULT_PROTOCOL = HERE.parents[1] / "docs/research/erbench/continuation-20261211/PROTOCOL.md"
ARMS = ("submitted-joint", "joint", "translated", "forward", "bidirectional")
UNKNOWN = "UNKNOWN"
ENVIRONMENT = {"SYMPY_GROUND_TYPES": "python", "OPENBLAS_NUM_THREADS": "1",
               "OMP_NUM_THREADS": "1", "MKL_NUM_THREADS": "1",
               "PYTHONHASHSEED": "0", "PYTHONDONTWRITEBYTECODE": "1"}


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), ensure_ascii=False,
                      allow_nan=False).encode("utf-8")


def digest(value):
    return hashlib.sha256(canonical(value)).hexdigest()


def sha(path):
    path = Path(path)
    if path.is_symlink() or not path.is_file():
        raise ValueError("expected a regular file: " + str(path))
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError("duplicate JSON key: " + key)
        result[key] = value
    return result


def read_json(path):
    sha(path)
    return json.loads(Path(path).read_text(encoding="utf-8"), object_pairs_hook=unique_object,
                      parse_constant=lambda value: (_ for _ in ()).throw(ValueError(value)))


def atomic_json(path, value):
    """Publish a whole JSON file once, without replacing an earlier receipt."""
    path = Path(path)
    data = canonical(value) + b"\n"
    descriptor, temporary = tempfile.mkstemp(prefix=".pending-", dir=path.parent)
    try:
        with os.fdopen(descriptor, "wb") as stream:
            stream.write(data)
            stream.flush()
            os.fsync(stream.fileno())
        os.link(temporary, path)
        directory = os.open(path.parent, os.O_RDONLY | os.O_DIRECTORY)
        try:
            os.fsync(directory)
        finally:
            os.close(directory)
    finally:
        Path(temporary).unlink(missing_ok=True)


def envelope(payload):
    return {"payload": payload, "sha256": digest(payload)}


def checked_envelope(path):
    value = read_json(path)
    if set(value) != {"payload", "sha256"} or value["sha256"] != digest(value["payload"]):
        raise ValueError("corrupt receipt: " + str(path))
    return value["payload"]


def publish_identical(path, value):
    """Resume interrupted final publication only when existing bytes are exact."""
    if path.exists():
        if sha(path) != hashlib.sha256(canonical(value) + b"\n").hexdigest():
            raise ValueError("final output differs from retained checkpoints: " + str(path))
    else:
        atomic_json(path, value)


def table(path):
    sha(path)
    with Path(path).open(encoding="utf-8", newline="") as stream:
        reader = csv.DictReader(stream, delimiter="\t")
        if not reader.fieldnames or len(set(reader.fieldnames)) != len(reader.fieldnames):
            raise ValueError("missing or duplicate TSV header")
        rows = list(reader)
    if any(None in row or any(value is None for value in row.values()) for row in rows):
        raise ValueError("malformed TSV row")
    return rows


def verify_files(files):
    for name, expected in files.items():
        if sha(name) != expected:
            raise ValueError("bound file changed: " + name)


def upstream_files(source, manifest_path):
    """Accept the archived author bytes without inventing a Git checkout."""
    manifest = read_json(manifest_path)
    if manifest.get("upstream_revision") != REVISION:
        raise ValueError("wrong pinned author revision")
    expected = manifest["upstream_files"]
    if not {"src/metrics.py", "src/utils.py", "train.csv"} <= expected.keys():
        raise ValueError("incomplete author manifest")
    files = {}
    for relative, expected_sha in expected.items():
        if Path(relative).is_absolute() or ".." in Path(relative).parts:
            raise ValueError("unsafe author manifest path")
        item = source / relative
        if sha(item) != expected_sha:
            raise ValueError("author bytes differ from pinned manifest: " + relative)
        files[str(item)] = expected_sha
    python_files = {str(path.relative_to(source)) for path in source.rglob("*.py")}
    if python_files != {name for name in expected if name.endswith(".py")}:
        raise ValueError("unexpected or missing author Python source")
    return files


def distribution_identity(distribution):
    implementations = []
    if distribution.files is None:
        raise ValueError("analysis package lacks an implementation inventory")
    for item in sorted(distribution.files, key=str):
        name = str(item)
        if name.endswith((".py", ".pyd")) or ".so" in Path(name).name:
            path = Path(distribution.locate_file(item)).resolve()
            implementations.append([name, sha(path)])
    if not implementations:
        raise ValueError("analysis package has no inventoried implementation files")
    return {"version": distribution.version,
            "metadata": hashlib.sha256((distribution.read_text("METADATA") or "").encode()).hexdigest(),
            "implementation_sha256": digest(implementations), "implementation_files": len(implementations)}


def runtime_identity():
    packages = {}
    for name in ("numpy", "scipy", "pandas", "scikit-learn", "sympy", "tqdm", "zss", "six"):
        try:
            distribution = importlib.metadata.distribution(name)
            packages[name] = distribution_identity(distribution)
        except importlib.metadata.PackageNotFoundError:
            packages[name] = {"version": "MISSING"}
    return {"python": sys.version, "executable": str(Path(sys.executable).resolve()),
            "executable_sha256": sha(Path(sys.executable).resolve()), "packages": packages,
            "pythonpath": os.environ.get("PYTHONPATH", ""), "environment": ENVIRONMENT}


def build_plan(args):
    source, scoring = args.source.resolve(), args.scoring.resolve()
    if not math.isfinite(args.deadline_seconds) or args.deadline_seconds < 1 or args.memory_mib < 128:
        raise ValueError("deadline must be at least one second and memory at least 128 MiB")
    if args.workers not in (1, 2):
        raise ValueError("one or two isolated subprocesses are supported")
    manifest_path = scoring / "manifest.json"
    entries = read_json(manifest_path)
    if not entries or any(not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.-]{0,127}", key) or key in (".", "..") for key in entries):
        raise ValueError("empty manifest or invalid case ID")
    files = upstream_files(source, args.upstream_manifest.resolve())
    files[str(args.upstream_manifest.resolve())] = sha(args.upstream_manifest.resolve())
    files[str(args.protocol.resolve())] = sha(args.protocol.resolve())
    files[str(manifest_path)] = sha(manifest_path)
    scorer = {str(HERE / name): sha(HERE / name) for name in
              ("isolated_score.py", "score.py", "equations.py", "external.py", "prepare.py")}
    files.update(scorer)
    matrices = {}
    for key, entry in entries.items():
        if not {"task", "family", "seed", "expression", "train_sha256"} <= entry.keys():
            raise ValueError("incomplete scoring entry")
        if entry.get("generation_status", "ok") != "ok":
            matrices[key] = None
            continue
        path = scoring / (key + ".bin")
        content_hash = sha(path)
        if entry.get("external_sha256", content_hash) != content_hash:
            raise ValueError("external matrix differs from manifest")
        with path.open("rb") as stream:
            header = stream.read(8)
        if len(header) != 8:
            raise ValueError("truncated scoring matrix")
        count, width = struct.unpack(">ii", header)
        if count <= 0 or width <= 0 or path.stat().st_size != 8 + count * (width + 1) * 8:
            raise ValueError("invalid scoring matrix dimensions")
        files[str(path)] = content_hash
        matrices[key] = {"path": str(path), "sha256": content_hash}
    if {path.name for path in scoring.glob("*.bin")} != {key + ".bin" for key, value in matrices.items() if value}:
        raise ValueError("unexpected scoring matrix set")
    indexed = {}
    for specification in args.models:
        arm, separator, filename = specification.partition("=")
        if not separator or arm not in ARMS or arm in indexed:
            raise ValueError("models must specify every distinct arm as ARM=TSV")
        path = Path(filename).resolve()
        rows = table(path)
        by_id = {row["id"]: row for row in rows}
        if len(rows) != len(by_id) or set(by_id) != set(entries):
            raise ValueError("incomplete or duplicate model rows: " + arm)
        for key, row in by_id.items():
            if not {"status", "expression", "train_sha256"} <= row.keys():
                raise ValueError("incomplete model row")
            if row.get("solver", arm) != arm or row["train_sha256"] != entries[key]["train_sha256"]:
                raise ValueError("model arm or training hash mismatch")
            if row["status"] == "ok" and not row["expression"].strip():
                raise ValueError("empty successful model")
        indexed[arm] = by_id
        files[str(path)] = sha(path)
    if set(indexed) != set(ARMS):
        raise ValueError("all five frozen arms are required")
    native = {}
    if args.native_results:
        native_path = args.native_results.resolve()
        rows = table(native_path)
        native_fields = {"id", "solver", "expression", "numerical", "scaled_rmse", "native_status", "missing_prediction"}
        if any(not native_fields <= row.keys() for row in rows):
            raise ValueError("incomplete native evidence fields")
        native = {(row["solver"], row["id"]): row for row in rows}
        if len(native) != len(rows) or set(native) != {(arm, key) for arm in ARMS for key in entries}:
            raise ValueError("incomplete or duplicate native rows")
        if any(row["expression"] != indexed[arm][key]["expression"] for (arm, key), row in native.items()):
            raise ValueError("native result belongs to a different selected model")
        for (arm, key), row in native.items():
            if row["numerical"] not in ("0", "1") or row["missing_prediction"] not in ("0", "1"):
                raise ValueError("invalid native outcome flag")
            if row["native_status"] not in ("portable", "opaque_baseline_replay", "historical_training_replay", "unavailable"):
                raise ValueError("unknown native evidence status")
            if (row["native_status"] == "unavailable") != (row["missing_prediction"] == "1"):
                raise ValueError("contradictory native availability")
            error = float(row["scaled_rmse"])
            if math.isnan(error) or error < 0 or (row["numerical"] == "1" and (row["missing_prediction"] == "1" or not math.isfinite(error))):
                raise ValueError("contradictory native numerical outcome")
            if "train_sha256" in row and row["train_sha256"] != indexed[arm][key]["train_sha256"]:
                raise ValueError("native training hash mismatch")
        files[str(native_path)] = sha(native_path)
    jobs = {}
    associations = []
    for key in sorted(entries):
        for arm in ARMS:
            row = indexed[arm][key]
            identity = {"id": key, "status": row["status"], "expression": row["expression"]}
            job_id = digest(identity)
            jobs[job_id] = dict(identity, entry=entries[key], matrix=matrices[key])
            associations.append({"id": key, "arm": arm, "job": job_id})
    plan = {"schema": SCHEMA, "upstream_revision": REVISION, "source": str(source), "files": files,
            "runtime": runtime_identity(), "arms": list(ARMS), "draws": len(entries),
            "settings": {"deadline_seconds": args.deadline_seconds, "memory_mib": args.memory_mib,
                         "official_recovery_seconds": 10, "identity_seconds": 4,
                         "concurrency": args.workers, "reuse": "same draw and exact raw selected expression only"},
            "jobs": jobs, "associations": associations,
            "native_results": str(args.native_results.resolve()) if args.native_results else None}
    return plan


def unknown(status, diagnostic=""):
    return {"status": status, "recovery": UNKNOWN, "relation": UNKNOWN,
            "export_extrapolation": UNKNOWN, "converted_expression": "", "diagnostic": diagnostic}


def worker(request_path, output_path):
    request = read_json(request_path)
    memory = request["settings"]["memory_mib"] * 1024 * 1024
    resource.setrlimit(resource.RLIMIT_AS, (memory, memory))
    resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
    resource.setrlimit(resource.RLIMIT_FSIZE, (1024 * 1024, 1024 * 1024))
    cpu = math.ceil(request["settings"]["deadline_seconds"]) + 1
    resource.setrlimit(resource.RLIMIT_CPU, (cpu, cpu))
    os.environ.update(ENVIRONMENT)
    verify_files(request["code_files"])
    matrix_info = request["job"]["matrix"]
    if sha(matrix_info["path"]) != matrix_info["sha256"]:
        raise ValueError("worker matrix changed")
    sys.path.insert(0, str(Path(request["source"]) / "src"))
    from metrics import recovery
    import score as scorer
    from external import matrix
    signal.signal(signal.SIGALRM, scorer.timeout)
    x, y = matrix(Path(matrix_info["path"]))
    completed = {}

    def tracked(name, function):
        def call(*arguments):
            result = function(*arguments)
            completed[name] = result
            return result
        return call

    scorer.classify = tracked("relation", scorer.classify)
    scorer.strict_extrapolation = tracked("export_extrapolation", scorer.strict_extrapolation)
    row = {"status": "ok", "expression": request["job"]["expression"]}
    result = scorer.score(row, request["job"]["entry"], x, y, tracked("recovery", recovery))
    value = {"status": "ok" if len(completed) == 3 else "partial",
             "recovery": int(bool(completed["recovery"])) if "recovery" in completed else UNKNOWN,
             "relation": completed.get("relation", UNKNOWN),
             "export_extrapolation": int(bool(completed["export_extrapolation"])) if "export_extrapolation" in completed else UNKNOWN,
             "converted_expression": result.get("expression", ""), "diagnostic": result["diagnostic"]}
    if result["status"] == "invalid":
        value["status"] = "invalid_export"
    verify_files(request["code_files"])
    if sha(matrix_info["path"]) != matrix_info["sha256"]:
        raise ValueError("worker matrix changed during scoring")
    atomic_json(output_path, envelope({"request_sha256": digest(request), "result": value}))


def worker_command(request, result):
    return [sys.executable, str(Path(__file__).resolve()), "--worker", str(request), str(result)]


def launch_worker(request, work):
    start = time.monotonic()
    with tempfile.TemporaryDirectory(prefix="worker-", dir=work) as temporary:
        temporary = Path(temporary)
        request_path, result_path = temporary / "request.json", temporary / "result.json"
        atomic_json(request_path, request)
        environment = dict(os.environ, **ENVIRONMENT)
        with (temporary / "worker.log").open("w+b") as log:
            process = subprocess.Popen(worker_command(request_path, result_path), stdout=log,
                                       stderr=subprocess.STDOUT, env=environment, start_new_session=True)
            hard_timeout = False
            try:
                process.wait(timeout=request["settings"]["deadline_seconds"])
            except subprocess.TimeoutExpired:
                hard_timeout = True
                try:
                    os.killpg(process.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
                process.wait()
            except BaseException:
                try:
                    os.killpg(process.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
                process.wait()
                raise
            log.seek(0)
            diagnostic = log.read(65536).decode("utf-8", errors="replace")
        if hard_timeout:
            result = unknown("hard_timeout", diagnostic)
        elif process.returncode:
            result = unknown("worker_exit", diagnostic)
        elif not result_path.is_file():
            result = unknown("missing_worker_result", diagnostic)
        else:
            try:
                value = checked_envelope(result_path)
                if set(value) != {"request_sha256", "result"} or value["request_sha256"] != digest(request):
                    raise ValueError("worker result request mismatch")
                result = value["result"]
                validate_result(result)
            except (OSError, ValueError, TypeError, KeyError) as error:
                result = unknown("invalid_worker_result", str(error))
        result.update(exit_code=process.returncode,
                      signal=-process.returncode if process.returncode < 0 else None,
                      seconds=time.monotonic() - start)
        return result


def validate_result(value):
    required = {"status", "recovery", "relation", "export_extrapolation", "converted_expression", "diagnostic"}
    if not isinstance(value, dict) or not required <= value.keys():
        raise ValueError("incomplete worker result")
    for field in ("recovery", "export_extrapolation"):
        if not (type(value[field]) is int and value[field] in (0, 1)) and value[field] != UNKNOWN:
            raise ValueError("invalid symbolic result")
    if value["relation"] not in ("identity", "offset", "scale", "unconfirmed", UNKNOWN):
        raise ValueError("invalid identity result")
    if value["status"] not in ("ok", "partial", "invalid_export", "hard_timeout", "worker_exit",
                                "missing_worker_result", "invalid_worker_result", "not_scored"):
        raise ValueError("invalid worker status")
    if not isinstance(value["diagnostic"], str) or not isinstance(value["converted_expression"], str):
        raise ValueError("invalid worker text")
    if value["status"] == "ok" and any(value[field] == UNKNOWN for field in ("recovery", "relation", "export_extrapolation")):
        raise ValueError("successful worker with missing result")
    if value["status"] not in ("ok", "partial") and any(value[field] != UNKNOWN for field in ("recovery", "relation", "export_extrapolation")):
        raise ValueError("failed worker cannot assert a symbolic verdict")
    if "seconds" in value and (type(value["seconds"]) not in (int, float) or not math.isfinite(value["seconds"]) or value["seconds"] < 0):
        raise ValueError("invalid elapsed time")


def load_checkpoint(path, binding_sha, job_id, request_sha):
    value = checked_envelope(path)
    if set(value) != {"schema", "binding_sha256", "job", "request_sha256", "result"} or (
            value["schema"], value["binding_sha256"], value["job"], value["request_sha256"]) != (
            SCHEMA, binding_sha, job_id, request_sha):
        raise ValueError("checkpoint identity mismatch: " + str(path))
    validate_result(value["result"])
    return value["result"]


def request_for(plan, job_id):
    return {"schema": SCHEMA, "source": plan["source"], "settings": plan["settings"],
            "code_files": {name: value for name, value in plan["files"].items() if name.endswith(".py")},
            "job": plan["jobs"][job_id]}


def finish(output, plan, binding_sha, results):
    rows = [dict(association, **results[association["job"]]) for association in plan["associations"]]
    if plan["native_results"]:
        native = {(row["solver"], row["id"]): row for row in table(plan["native_results"])}
        for row in rows:
            original = native[row["arm"], row["id"]]
            for field in ("numerical", "scaled_rmse", "native_status", "missing_prediction"):
                row[field if field == "native_status" else "native_" + field] = original[field]
            available = original["missing_prediction"] == "0" and original["native_status"] != "unavailable"
            comparable = available and row["export_extrapolation"] != UNKNOWN
            row["export_native_comparable"] = comparable
            row["export_native_disagreement"] = int(row["export_extrapolation"] != int(original["numerical"])) if comparable else UNKNOWN
    summary = {"schema": SCHEMA, "binding_sha256": binding_sha, "draws": plan["draws"],
               "planned_rows": len(rows), "checkpointed_unique_expressions": len(results),
               "all_jobs_accounted_for": True, "entry_authorized": False,
               "original_study_completed": False, "native_results_recomputed": False,
               "native_results_sha256": plan["files"][plan["native_results"]] if plan["native_results"] else None,
               "arms": {}}
    for arm in ARMS:
        group = [row for row in rows if row["arm"] == arm]
        summary["arms"][arm] = {"rows": len(group), "recovery": sum(row["recovery"] == 1 for row in group),
                                "identity": sum(row["relation"] == "identity" for row in group),
                                "recovery_unknown": sum(row["recovery"] == UNKNOWN for row in group),
                                "identity_unknown": sum(row["relation"] == UNKNOWN for row in group),
                                "export_unknown": sum(row["export_extrapolation"] == UNKNOWN for row in group),
                                "export_numerical_success": sum(row["export_extrapolation"] == 1 for row in group),
                                "export_native_comparable": sum(row.get("export_native_comparable", False) for row in group),
                                "export_native_disagreements": sum(row.get("export_native_disagreement") == 1 for row in group),
                                "statuses": dict(Counter(row["status"] for row in group))}
    summary["symbolic_complete"] = all(value["recovery_unknown"] == 0 and value["identity_unknown"] == 0
                                        for value in summary["arms"].values())
    summary["export_complete"] = all(value["export_unknown"] == 0 for value in summary["arms"].values())
    publish_identical(output / "results.json", {"schema": SCHEMA, "binding_sha256": binding_sha, "rows": rows})
    publish_identical(output / "summary.json", summary)
    outputs = {str(path.relative_to(output)): sha(path) for path in (output / "results.json", output / "summary.json")}
    if plan["native_results"]:
        outputs["native-results.tsv"] = sha(output / "native-results.tsv")
    checkpoints = {path.name: sha(path) for path in sorted((output / "checkpoints").glob("*.json"))}
    atomic_json(output / "complete.json", envelope({"schema": SCHEMA, "binding_sha256": binding_sha,
                                                   "outputs": outputs, "checkpoints": checkpoints}))
    return summary


def checkpoint_job(output, plan, binding_sha, job_id):
    request = request_for(plan, job_id)
    checkpoint = output / "checkpoints" / (job_id + ".json")
    if checkpoint.exists():
        return load_checkpoint(checkpoint, binding_sha, job_id, digest(request))
    job = plan["jobs"][job_id]
    if job["status"] != "ok" or job["matrix"] is None or job["entry"]["expression"] is None:
        result = unknown("not_scored", "fit/input/reference unavailable: " + job["status"])
        result.update(exit_code=None, signal=None, seconds=0.)
    else:
        result = launch_worker(request, output / "work")
    validate_result(result)
    atomic_json(checkpoint, envelope({"schema": SCHEMA, "binding_sha256": binding_sha,
                                     "job": job_id, "request_sha256": digest(request), "result": result}))
    return result


def audit(args):
    plan = build_plan(args)
    binding_sha = digest(plan)
    output = args.output.resolve()
    # An audit cannot create outputs inside the original scoring/native evidence.
    evidence_roots = [args.scoring.resolve(), args.source.resolve(), *(Path(value.partition("=")[2]).resolve().parent for value in args.models)]
    if any(output == root or root in output.parents for root in evidence_roots):
        raise ValueError("output must be separate from input evidence")
    if args.resume:
        if checked_envelope(output / "binding.json") != plan:
            raise ValueError("resume inputs, settings, scorer or runtime changed")
    else:
        output.mkdir(parents=True, exist_ok=False)
        (output / "checkpoints").mkdir()
        (output / "work").mkdir()
        atomic_json(output / "binding.json", envelope(plan))
        if plan["native_results"]:
            with (output / "native-results.tsv").open("xb") as stream:
                stream.write(Path(plan["native_results"]).read_bytes())
    if plan["native_results"] and sha(output / "native-results.tsv") != plan["files"][plan["native_results"]]:
        raise ValueError("copied native evidence changed")
    checkpoints = output / "checkpoints"
    expected_names = {key + ".json" for key in plan["jobs"]}
    actual_names = {path.name for path in checkpoints.iterdir() if not path.name.startswith(".pending-")}
    if not actual_names <= expected_names:
        raise ValueError("unexpected checkpoint files")
    complete_path = output / "complete.json"
    if complete_path.exists():
        complete = checked_envelope(complete_path)
        if set(complete) != {"schema", "binding_sha256", "outputs", "checkpoints"} or complete.get("schema") != SCHEMA or complete.get("binding_sha256") != binding_sha or actual_names != expected_names:
            raise ValueError("completed audit is missing or mismatches checkpoints")
        if set(complete["checkpoints"]) != expected_names:
            raise ValueError("incomplete completion receipt")
        expected_outputs = {"results.json", "summary.json"} | ({"native-results.tsv"} if plan["native_results"] else set())
        if set(complete["outputs"]) != expected_outputs:
            raise ValueError("completion receipt has unexpected outputs")
        verify_files({str(checkpoints / name): value for name, value in complete["checkpoints"].items()})
        verify_files({str(output / name): value for name, value in complete["outputs"].items()})
        for job_id in plan["jobs"]:
            load_checkpoint(checkpoints / (job_id + ".json"), binding_sha, job_id, digest(request_for(plan, job_id)))
        return read_json(output / "summary.json")
    results = {}
    for job_id in plan["jobs"]:
        if (checkpoints / (job_id + ".json")).exists():
            results[job_id] = checkpoint_job(output, plan, binding_sha, job_id)
    pending_jobs = iter(job_id for job_id in plan["jobs"] if job_id not in results)
    with ThreadPoolExecutor(max_workers=args.workers) as executor:
        running = {}
        def submit_next():
            job_id = next(pending_jobs, None)
            if job_id is not None:
                running[executor.submit(checkpoint_job, output, plan, binding_sha, job_id)] = job_id
        for _ in range(args.workers):
            submit_next()
        while running:
            done, _ = wait(running, return_when=FIRST_COMPLETED)
            for future in done:
                job_id = running.pop(future)
                results[job_id] = future.result()
                if len(results) % 25 == 0:
                    print(json.dumps({"checkpointed": len(results), "unique_expressions": len(plan["jobs"])}), flush=True)
                submit_next()
    verify_files(plan["files"])
    if runtime_identity() != plan["runtime"]:
        raise ValueError("analysis runtime changed")
    return finish(output, plan, binding_sha, results)


def main():
    if len(sys.argv) == 4 and sys.argv[1] == "--worker":
        worker(Path(sys.argv[2]), Path(sys.argv[3]))
        return
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True, help="unaltered pinned author snapshot, no Git metadata required")
    parser.add_argument("--upstream-manifest", type=Path, default=DEFAULT_UPSTREAM_MANIFEST)
    parser.add_argument("--protocol", type=Path, default=DEFAULT_PROTOCOL)
    parser.add_argument("--scoring", type=Path, required=True)
    parser.add_argument("--models", action="append", required=True, metavar="ARM=TSV")
    parser.add_argument("--native-results", type=Path, help="optional original numerical-only TSV; copied byte-for-byte")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--resume", action="store_true", help="reuse only matching receipts, including failed cases; never retry a completed case")
    parser.add_argument("--deadline-seconds", type=float, default=30.)
    parser.add_argument("--memory-mib", type=int, default=768)
    parser.add_argument("--workers", type=int, choices=(1, 2), default=1)
    args = parser.parse_args()
    print(json.dumps(audit(args), sort_keys=True, indent=2))


if __name__ == "__main__":
    main()
