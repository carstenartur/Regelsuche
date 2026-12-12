"""Current-source technical replay of all 768 saved confirmation draws.

No observation generation, method choice, retry of a started case, or historical
qualification rewrite is supported. Evaluation files are restored only after
the complete fit-artifact inventory has been sealed.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import resource
import signal
import struct
import subprocess
import sys
import sysconfig
import time
import zipfile

import confirmation as c
import isolated_score as isolated

ROOT = Path(__file__).resolve().parents[2]
DOC = ROOT / "docs/research/erbench/native-author-followup-20261212"
SCHEMA = "erbench-current-native-author-followup/v1"
PRODUCT = "68012a87ed12bad781a6e95797434ddb3590461f"
ARCHIVE_SHA = "7143db7db4a00ef41c60eb288bb3a50b3850d72118991890fc107f63939af6b5"
MANIFEST_SHA = "0695d956d023ca12cc80106e21e83016846c7f8fa97e36d04afb1f2e6a943ad9"
LIMITS = {"fit_seconds": 45, "fit_heap_mib": 768, "fit_workers": 2,
          "native_seconds": 120, "native_workers": 1,
          "author_seconds": 30, "author_address_space_mib": 768,
          "author_workers": 2, "recovery_seconds": 10, "identity_seconds": 4,
          "cpus": [0, 1], "active_processors_per_jvm": 1}
AUTHOR_PREFIX = "runtime/inputs/source/author-data/"
SYMBOLIC_RESULT = "symbolic.json"


def archive_inventory(path):
    if c.sha(path) != ARCHIVE_SHA:
        raise ValueError("different confirmation archive")
    with zipfile.ZipFile(path) as archive:
        body = archive.read("checkpoint-manifest.json")
        if hashlib.sha256(body).hexdigest() != MANIFEST_SHA:
            raise ValueError("different checkpoint manifest")
        manifest = json.loads(body)
        files = {item["path"]: item for item in manifest["files"]}
        if len(files) != len(manifest["files"]):
            raise ValueError("duplicate inventory entries")
        if len(archive.namelist()) != len(set(archive.namelist())):
            raise ValueError("duplicate archive members")
        ids = sorted(case["id"] for case in c.member_data()["cases"])
        if {name.removeprefix("run/panel/train/").removesuffix(".bin") for name in files
                if name.startswith("run/panel/train/")} != set(ids):
            raise ValueError("training membership differs")
        if {name.removeprefix("run/panel/scoring/").removesuffix(".bin") for name in files
                if name.startswith("run/panel/scoring/") and name.endswith(".bin")} != set(ids):
            raise ValueError("evaluation membership differs")
        return files, ids


def extract_bound(archive, files, member, destination):
    info = files[member]
    data = archive.read(member)
    if len(data) != info["bytes"] or hashlib.sha256(data).hexdigest() != info["sha256"]:
        raise ValueError("changed archived bytes: " + member)
    c.bytes_once(destination, data)


def prepare(args):
    work = args.work.resolve()
    files, ids = archive_inventory(args.archive)
    if (work / "panel/scoring").exists():
        raise ValueError("preparation must precede evaluation restoration")
    with c.work_lock(work), zipfile.ZipFile(args.archive) as archive:
        for key in ids:
            extract_bound(archive, files, "run/panel/train/" + key + ".bin",
                          work / "panel/train" / (key + ".bin"))
        # Author implementation only: no source expressions, data or evaluation targets.
        author = {name: info for name, info in files.items()
                  if name.startswith(AUTHOR_PREFIX) and name.endswith(".py")}
        expected = c.read_json(c.LEGACY / "initial-source-manifest.json")["upstream_files"]
        if {name.removeprefix(AUTHOR_PREFIX) for name in author} != {
                name for name in expected if name.endswith(".py")}:
            raise ValueError("author Python inventory differs")
        for name, info in author.items():
            relative = name.removeprefix(AUTHOR_PREFIX)
            if expected[relative] != info["sha256"]:
                raise ValueError("author source differs from pinned revision")
            extract_bound(archive, files, name, work / "author" / relative)
        selected = {name: files[name] for key in ids for name in (
            "run/panel/train/" + key + ".bin", "run/panel/scoring/" + key + ".bin")}
        selected["run/panel/scoring/manifest.json"] = files["run/panel/scoring/manifest.json"]
        selected.update(author)
        c.receipt(work / "prepared.json", {"schema": SCHEMA + "/prepared", "ids": ids,
            "archive": str(args.archive.resolve()), "archive_sha256": ARCHIVE_SHA,
            "archive_manifest_sha256": MANIFEST_SHA, "archive_files": selected,
            "restored_files": c.tracked_files(work, list((work / "panel/train").glob("*.bin"))
                                                + list((work / "author").rglob("*.py"))),
            "evaluation_opened": False, "observations_regenerated": False})
        dependencies = {name: item for name, item in files.items() if name.startswith("runtime/analysis-deps/")}
        for name in dependencies:
            extract_bound(archive, files, name, work / "analysis-deps" / name.removeprefix("runtime/analysis-deps/"))
        c.receipt(work / "analysis-deps-restored.json", {"archive_sha256": ARCHIVE_SHA,
            "archive_files": dependencies, "files": c.tracked_files(work,
                [p for p in (work / "analysis-deps").rglob("*") if p.is_file()])})


def classpath_files(classpath):
    files = {}
    for entry in classpath.split(os.pathsep):
        path = Path(entry).resolve()
        if path.is_file():
            files[str(path)] = c.sha(path)
        elif path.is_dir():
            items = [item for item in sorted(path.rglob("*")) if item.is_file()]
            if not any(item.suffix == ".class" for item in items):
                raise ValueError("classpath directory has no classes")
            files.update({str(item): c.sha(item) for item in items})
        else:
            raise ValueError("invalid classpath entry: " + entry)
    return files


def source_files():
    result = {}
    names = c.git(ROOT, "ls-files", "-z").decode().split("\0")
    for name in names:
        if name and (name.endswith((".java", ".py", "pom.xml")) or name.startswith(str(DOC.relative_to(ROOT)))):
            result[str(ROOT / name)] = c.sha(ROOT / name)
    return result


def python_identity():
    value = c.runtime_identity()
    if {name: item["version"] for name, item in value["packages"].items()} != c.PACKAGES:
        raise ValueError("Python package versions differ from fixed confirmation versions")
    stdlib = Path(sysconfig.get_path("stdlib"))
    parts = [stdlib / name for name in ("multiprocessing", "ctypes")]
    files = [p for part in parts for p in sorted(part.rglob("*.py"))]
    files += [stdlib / name for name in ("subprocess.py", "signal.py", "queue.py", "threading.py")]
    value["process_stdlib"] = {str(path): c.sha(path) for path in files}
    return value


def freeze(args):
    work = args.work.resolve()
    prepared = c.checked(work / "prepared.json")
    c.verify_artifacts(work, prepared["restored_files"])
    if (work / "panel/scoring").exists() or (work / "attempts").exists():
        raise ValueError("runtime must be frozen before any execution/evaluation")
    if c.git(ROOT, "status", "--porcelain", "--untracked-files=normal"):
        raise ValueError("commit the complete harness before runtime freeze")
    changed = c.git(ROOT, "diff", "--name-only", PRODUCT, "HEAD").decode().splitlines()
    allowed = ("scripts/erbench/native_author_followup.py", "scripts/erbench/test_native_author_followup.py",
               "docs/research/native-export-20261212/README.md", "docs/research/strategies.md")
    if any(name not in allowed and not name.startswith(str(DOC.relative_to(ROOT)) + "/") for name in changed):
        raise ValueError("product source differs from the authorized base")
    build = c.checked(args.build)
    if build["product_commit"] != PRODUCT or build["exit_code"] != 0:
        raise ValueError("unsuccessful or unrelated current-source build")
    isolated.verify_files(build["files"])
    classpath = args.classpath.read_text().strip()
    java = args.java.resolve()
    runtime = python_identity()
    files = source_files()
    files.update(classpath_files(classpath))
    files.update(build["files"])
    files.update({str(args.build.resolve()): c.sha(args.build), str(args.classpath.resolve()): c.sha(args.classpath)})
    files[str(java)] = c.sha(java)
    for name in ("lib/modules", "lib/server/libjvm.so", "release"):
        path = java.parent.parent / name
        files[str(path)] = c.sha(path)
    files.update({str(work / name): sha for name, sha in prepared["restored_files"].items()})
    dependency_receipt = c.checked(work / "analysis-deps-restored.json")
    c.verify_artifacts(work, dependency_receipt["files"])
    files.update({str(work / name): sha for name, sha in dependency_receipt["files"].items()})
    files[str(work / "analysis-deps-restored.json")] = c.sha(work / "analysis-deps-restored.json")
    if not set(LIMITS["cpus"]) <= os.sched_getaffinity(0):
        raise ValueError("fixed CPU affinity unavailable")
    c.receipt(work / "runtime.json", {"schema": SCHEMA + "/runtime", "product_commit": PRODUCT,
        "harness_commit": c.git(ROOT, "rev-parse", "HEAD").decode().strip(),
        "prepared_sha256": c.sha(work / "prepared.json"), "files": files,
        "java": str(java), "classpath": classpath, "python": runtime, "limits": LIMITS,
        "java_version": subprocess.check_output([str(java), "-version"], stderr=subprocess.STDOUT).decode(),
        "entry_authorized": False, "purpose": "technical regression on already exposed saved draws"})


def verified(work, reviewed=True):
    frozen = c.checked(work / "runtime.json")
    if frozen["schema"] != SCHEMA + "/runtime" or frozen["limits"] != LIMITS or frozen["product_commit"] != PRODUCT:
        raise ValueError("runtime protocol differs")
    if c.sha(work / "prepared.json") != frozen["prepared_sha256"]:
        raise ValueError("prepared inputs changed")
    isolated.verify_files(frozen["files"])
    if python_identity() != frozen["python"]:
        raise ValueError("analysis runtime changed")
    if reviewed:
        review = c.read_json(work / "pre-fit-review.json")
        if (review.get("approved_to_execute") is not True
                or review.get("runtime_sha256") != c.sha(work / "runtime.json")
                or review.get("harness_commit") != frozen["harness_commit"]
                or review.get("reviewer") != "ci_diagnosis"):
            raise ValueError("missing independent pre-fit approval of this runtime")
    return frozen, c.checked(work / "prepared.json")


def attempt(work, phase, key, request, execute):
    directory = work / "attempts" / phase / key
    started, completed = directory / "started.json", directory / "completed.json"
    if completed.exists() and not started.exists():
        raise ValueError("completion without a start")
    if started.exists():
        if c.checked(started) != request:
            raise ValueError("changed attempt request")
        if completed.exists():
            result = c.checked(completed)
            if result["request_sha256"] != c.digest(request):
                raise ValueError("different completed attempt")
            c.verify_artifacts(directory, result["files"])
            return result["result"]
        # A begun case is never launched again, including after coordinator loss.
        result = {"status": "interrupted", "diagnostic": "started without a durable completion; no retry"}
    else:
        c.receipt(started, request)
        result = execute(directory)
    files = c.tracked_files(directory, [p for p in directory.rglob("*") if p.is_file() and p != completed])
    c.receipt(completed, {"request_sha256": c.digest(request), "result": result, "files": files})
    return result


def bounded(command, directory, seconds, payload=None):
    began = time.monotonic()
    with (directory / "worker.log").open("xb") as log:
        child = subprocess.Popen(command, stdin=subprocess.PIPE if payload is not None else subprocess.DEVNULL,
            stdout=subprocess.PIPE if payload is not None else log, stderr=log,
            env=dict(os.environ, **isolated.ENVIRONMENT), start_new_session=True)
        status, response = "ok", None
        try:
            response, _ = child.communicate(input=payload, timeout=seconds)
        except subprocess.TimeoutExpired:
            status = "timeout"
        finally:
            try:
                os.killpg(child.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            child.wait()
    if status == "ok" and child.returncode != 0:
        status = "worker_exit"
    return {"status": status, "exit_code": child.returncode, "seconds": time.monotonic() - began}, response


def java_command(frozen, core, main, *args):
    return [sys.executable, "-B", str(Path(__file__).resolve()), "_exec", str(os.getpid()), str(core),
            frozen["java"], "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp", frozen["classpath"], main,
            *map(str, args)]


def fit_phase(args):
    work = args.work.resolve()
    with c.work_lock(work):
        frozen, prepared = verified(work)
        if (work / "fits.complete.json").exists():
            c.verify_artifacts(work, c.checked(work / "fits.complete.json")["files"])
            return
        if (work / "panel/scoring").exists():
            raise ValueError("evaluation already restored before fit completion")

        def chunk(worker):
            for key in prepared["ids"][worker::LIMITS["fit_workers"]]:
                train = work / "panel/train" / (key + ".bin")
                request = {"runtime_sha256": c.sha(work / "runtime.json"), "phase": "fit", "id": key,
                           "training_sha256": c.sha(train), "cpu": LIMITS["cpus"][worker]}

                def execute(directory):
                    result, _ = bounded(java_command(frozen, request["cpu"],
                        "de.regelsuche.sdk.discovery.NativeAuthorFit", train, directory), directory, LIMITS["fit_seconds"])
                    if result["status"] == "ok":
                        if not (directory / "fit.json").is_file():
                            result["status"] = "missing_fit"
                        else:
                            fit = c.read_json(directory / "fit.json")
                            if fit["training_sha256"] != request["training_sha256"] or (
                                    fit["profile"], fit["provider"], fit["selection"]) != (
                                    "translated", "none", "parsimonious().or(best)"):
                                raise ValueError("fit identity differs")
                            result.update(fit_status=fit["status"], native_status=fit.get("native_status", "unavailable"))
                    return result

                outcome = attempt(work, "fit", key, request, execute)
                print(json.dumps({"phase": "fit", "id": key, **outcome}), flush=True)

        with ThreadPoolExecutor(max_workers=LIMITS["fit_workers"]) as pool:
            list(pool.map(chunk, range(LIMITS["fit_workers"])))
        expected = set(prepared["ids"])
        if {p.parent.name for p in (work / "attempts/fit").glob("*/completed.json")} != expected:
            raise ValueError("incomplete fit Cartesian product")
        c.verify_artifacts(work, prepared["restored_files"])
        c.receipt(work / "fits.complete.json", {"schema": SCHEMA + "/fits-complete",
            "runtime_sha256": c.sha(work / "runtime.json"), "cases": 768, "evaluation_opened": False,
            "files": c.tracked_files(work, [p for p in (work / "attempts/fit").rglob("*") if p.is_file()])})


def open_evaluation(work, prepared):
    fits = c.checked(work / "fits.complete.json")
    if fits["cases"] != 768 or fits["runtime_sha256"] != c.sha(work / "runtime.json"):
        raise ValueError("incomplete or unrelated fit freeze")
    verify_fit_inventory(work, prepared, fits)
    archive_path = Path(prepared["archive"])
    if c.sha(archive_path) != ARCHIVE_SHA:
        raise ValueError("changed sealed archive")
    with zipfile.ZipFile(archive_path) as archive:
        for name in prepared["archive_files"]:
            if name.startswith("run/panel/scoring/"):
                extract_bound(archive, prepared["archive_files"], name, work / name.removeprefix("run/"))
    entries = c.read_json(work / "panel/scoring/manifest.json")
    if set(entries) != set(prepared["ids"]):
        raise ValueError("evaluation membership differs")
    for key, entry in entries.items():
        if entry["train_sha256"] != c.sha(work / "panel/train" / (key + ".bin")):
            raise ValueError("evaluation/training association differs")
    c.receipt(work / "evaluation.opened.json", {"schema": SCHEMA + "/evaluation-opened",
        "fits_complete_sha256": c.sha(work / "fits.complete.json"),
        "files": c.tracked_files(work, list((work / "panel/scoring").glob("*")))})
    return entries


def verify_fit_inventory(work, prepared, fits):
    ids = prepared["ids"]
    if len(ids) != 768 or len(set(ids)) != 768 or any(not re.fullmatch(r"[0-9a-f]{24}", key) for key in ids):
        raise ValueError("incomplete fit membership")
    required = {"attempts/fit/" + key + "/" + name for key in ids
                for name in ("started.json", "completed.json")}
    actual = c.tracked_files(work, [p for p in (work / "attempts/fit").rglob("*") if p.is_file()])
    if not required <= fits["files"].keys() or actual != fits["files"]:
        raise ValueError("incomplete or changed fit receipt inventory")
    for name in ("started.json", "completed.json"):
        if {p.parent.name for p in (work / "attempts/fit").glob("*/" + name)} != set(ids):
            raise ValueError("unexpected fit receipt membership")
    c.verify_artifacts(work, fits["files"])
    for i, key in enumerate(ids):
        directory = work / "attempts/fit" / key
        started = c.checked(directory / "started.json")
        expected = {"runtime_sha256": c.sha(work / "runtime.json"), "phase": "fit", "id": key,
                    "training_sha256": prepared["restored_files"]["panel/train/" + key + ".bin"],
                    "cpu": LIMITS["cpus"][i % LIMITS["fit_workers"]]}
        completed = c.checked(directory / "completed.json")
        if started != expected or completed["request_sha256"] != c.digest(started):
            raise ValueError("fit receipt identity differs")
        c.verify_artifacts(directory, completed["files"])


def successful_fit(work, key):
    directory = work / "attempts/fit" / key
    process = c.checked(directory / "completed.json")["result"]
    if process["status"] != "ok" or process.get("fit_status") not in ("ok", "native_training_mismatch"):
        return None
    return c.read_json(directory / "fit.json")


def native_phase(args):
    work = args.work.resolve()
    with c.work_lock(work):
        frozen, prepared = verified(work)
        open_evaluation(work, prepared)
        from external import matrix
        import numpy as np
        for key in prepared["ids"]:
            request = {"runtime_sha256": c.sha(work / "runtime.json"), "phase": "native", "id": key,
                       "fits_complete_sha256": c.sha(work / "fits.complete.json")}

            def execute(directory):
                fit = successful_fit(work, key)
                if fit is None:
                    return {"status": "fit_unavailable"}
                if fit["status"] == "native_training_mismatch":
                    return {"status": "native_training_mismatch"}
                if fit.get("native_status") != "available":
                    return {"status": "native_unavailable", "limitations": fit.get("native_limitations", [])}
                program = (work / "attempts/fit" / key / "predictor.rnp").read_bytes()
                x, _ = matrix(work / "panel/scoring" / (key + ".bin"))
                payload = (struct.pack(">ii", 0x514E5031, len(program)) + program
                           + struct.pack(">ii", *x.shape) + np.asarray(x, dtype=">f8").tobytes())
                result, response = bounded(java_command(frozen, LIMITS["cpus"][0],
                    "de.regelsuche.sdk.discovery.cli.EquationPredictCli"), directory, LIMITS["native_seconds"], payload)
                if result["status"] == "ok":
                    if len(response) != 8 + len(x) * 8 or struct.unpack(">ii", response[:8]) != (0x514E5231, len(x)):
                        result["status"] = "invalid_native_response"
                    else:
                        c.bytes_once(directory / "prediction.bin", response[4:])
                        result.update(count=len(x), vector_sha256=c.sha(directory / "prediction.bin"))
                return result

            outcome = attempt(work, "native", key, request, execute)
            print(json.dumps({"phase": "native", "id": key, **outcome}), flush=True)
        phase_complete(work, "native", prepared)


def phase_complete(work, phase, prepared):
    directories = work / "attempts" / phase
    if {p.parent.name for p in directories.glob("*/completed.json")} != set(prepared["ids"]):
        raise ValueError("incomplete phase Cartesian product")
    c.receipt(work / (phase + ".complete.json"), {"schema": SCHEMA + "/" + phase + "-complete",
        "cases": 768, "runtime_sha256": c.sha(work / "runtime.json"),
        "fits_complete_sha256": c.sha(work / "fits.complete.json"),
        "files": c.tracked_files(work, [p for p in directories.rglob("*") if p.is_file()])})


def author_phase(args):
    work = args.work.resolve()
    with c.work_lock(work):
        frozen, prepared = verified(work)
        entries = open_evaluation(work, prepared)

        def chunk(worker):
            for key in prepared["ids"][worker::LIMITS["author_workers"]]:
                fit = successful_fit(work, key)
                request = {"runtime_sha256": c.sha(work / "runtime.json"), "phase": "author", "id": key,
                    "fit": fit, "entry": entries[key], "source": str(work / "author/src"),
                    "training": str(work / "panel/train" / (key + ".bin")),
                    "evaluation": str(work / "panel/scoring" / (key + ".bin")),
                    "training_sha256": c.sha(work / "panel/train" / (key + ".bin")),
                    "evaluation_sha256": c.sha(work / "panel/scoring" / (key + ".bin")),
                    "cpu": LIMITS["cpus"][worker], "limits": LIMITS}

                def execute(directory):
                    if fit is None:
                        return {"status": "fit_unavailable"}
                    c.json_once(directory / "request.json", request)
                    command = [sys.executable, "-B", str(Path(__file__).resolve()), "_author", str(os.getpid()),
                               str(request["cpu"]), str(directory / "request.json")]
                    result, _ = bounded(command, directory, LIMITS["author_seconds"])
                    if result["status"] == "ok":
                        path = directory / SYMBOLIC_RESULT
                        if not path.is_file():
                            result["status"] = "missing_author_result"
                        else:
                            author = c.checked(path)
                            if author.get("request_sha256") != c.digest(request):
                                raise ValueError("different author result request")
                            result["author"] = author
                    return result

                outcome = attempt(work, "author", key, request, execute)
                print(json.dumps({"phase": "author", "id": key, **outcome}), flush=True)

        with ThreadPoolExecutor(max_workers=LIMITS["author_workers"]) as pool:
            list(pool.map(chunk, range(LIMITS["author_workers"])))
        phase_complete(work, "author", prepared)


def normalized_raw(value):
    return re.sub(r"\bx([0-9]+)\b", r"x_\1", value).replace("^", "**")


def author_child(request_path):
    request = c.read_json(request_path)
    directory = request_path.parent
    if request["limits"] != LIMITS:
        raise ValueError("changed child limits")
    memory = LIMITS["author_address_space_mib"] * 1024 * 1024
    resource.setrlimit(resource.RLIMIT_AS, (memory, memory))
    resource.setrlimit(resource.RLIMIT_CORE, (0, 0))
    resource.setrlimit(resource.RLIMIT_FSIZE, (1024 * 1024, 1024 * 1024))
    resource.setrlimit(resource.RLIMIT_CPU, (31, 31))
    for name in ("training", "evaluation"):
        if c.sha(request[name]) != request[name + "_sha256"]:
            raise ValueError("changed child matrix")
    sys.path.insert(0, request["source"])
    import numpy as np
    import sympy as sp
    import utils
    import metrics
    import score
    from equations import expression, predict, submission_expression
    from external import matrix
    from confirmation_metrics import measured_vector, finite_json
    x, y = matrix(Path(request["evaluation"]))
    _, train = matrix(Path(request["training"]))
    output = {"request_sha256": c.digest(request), "recovery": "UNKNOWN", "relation": "UNKNOWN",
              "status": "ok", "components": {}, "diagnostics": {}}
    signal.signal(signal.SIGALRM, score.timeout)
    raw = normalized_raw(request["fit"]["expression"])
    text = submission_expression(raw, x.shape[1])
    pred = sp.sympify(text)
    output.update(raw_expression=raw, submission_expression=text, parsed_author_expression=str(pred))
    # Preserve each numerical component before the subsequent symbolic operations.
    for name, operation in (("display_ast", lambda: predict(raw, x)),
                            ("submission_ast", lambda: predict(text, x)),
                            ("author", lambda: utils.predict(pred, x))):
        try:
            with np.errstate(all="ignore"):
                values = np.asarray(operation())
            original_shape = list(values.shape)
            if values.ndim == 0 and values.dtype.kind in "fciu":
                values = np.full(len(x), values.item())  # standard scalar function broadcasting
            if values.shape != (len(x),) or values.dtype.kind not in "fciu":
                raise ValueError("invalid prediction shape or type")
            real = bool(np.isrealobj(values))
            dtype = ">f8" if real else ">c16"
            c.bytes_once(directory / (name + ".bin"), struct.pack(">i", len(x)) + values.astype(dtype).tobytes())
            measurement = measured_vector(values, y, train) if real else {
                "numerical": 0, "scaled_rmse": "Infinity", "complex_predictions": True,
                "observed_nonfinite_points": int(np.sum(~np.isfinite(values)))}
            component = {"status": "ok", "kind": "real" if real else "complex", "count": len(x),
                "raw_shape": original_shape, "vector_sha256": c.sha(directory / (name + ".bin")),
                "measurement": finite_json(measurement)}
        except Exception as error:
            component = {"status": "error", "diagnostic": type(error).__name__ + ": " + str(error)}
            output["status"] = "partial"
        c.receipt(directory / (name + ".json"), {"request_sha256": c.digest(request), **component})
        output["components"][name] = component
    try:
        signal.alarm(LIMITS["recovery_seconds"])
        output["recovery"] = int(bool(metrics.recovery(expression(request["entry"]["expression"], x.shape[1]), pred, x)))
    except Exception as error:
        output["diagnostics"]["recovery"] = type(error).__name__ + ": " + str(error)
        output["status"] = "partial"
    finally:
        signal.alarm(0)
    try:
        signal.alarm(LIMITS["identity_seconds"])
        output["relation"] = score.classify(expression(request["entry"]["expression"], x.shape[1], True),
                                             expression(text, x.shape[1], True))
    except Exception as error:
        output["diagnostics"]["identity"] = type(error).__name__ + ": " + str(error)
        output["status"] = "partial"
    finally:
        signal.alarm(0)
    c.receipt(directory / SYMBOLIC_RESULT, output)


def main():
    if len(sys.argv) > 1 and sys.argv[1] in ("_exec", "_author"):
        mode = sys.argv[1]
        c.parent_guard(int(sys.argv[2]), group_cleanup=mode == "_author")
        os.sched_setaffinity(0, {int(sys.argv[3])})
        if mode == "_exec":
            os.execv(sys.argv[4], sys.argv[4:])
        else:
            author_child(Path(sys.argv[4]))
        return
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    for name in ("prepare", "freeze", "fit", "native", "author", "verify"):
        sub = commands.add_parser(name)
        sub.add_argument("work", type=Path)
        if name == "prepare":
            sub.add_argument("archive", type=Path)
        elif name == "freeze":
            sub.add_argument("--java", type=Path, required=True)
            sub.add_argument("--classpath", type=Path, required=True)
            sub.add_argument("--build", type=Path, required=True)
    args = parser.parse_args()
    {"prepare": prepare, "freeze": freeze, "fit": fit_phase, "native": native_phase,
     "author": author_phase, "verify": lambda a: verified(a.work.resolve())}[args.command](args)


if __name__ == "__main__":
    main()
