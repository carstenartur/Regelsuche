"""Execute the predeclared two-arm ERBench confirmation with durable single attempts.

No public observations may be generated before a reviewed runtime freeze exists.
The original five-arm runner and the original isolated scorer remain unchanged.
"""
import argparse
import ast
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
import csv
import ctypes
import fcntl
import gzip
import hashlib
import io
import json
import math
import os
from pathlib import Path
import queue
import re
import shutil
import signal
import struct
import subprocess
import sys
import tempfile
import time

import isolated_score as isolated

os.environ.update(isolated.ENVIRONMENT)
HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
DOC = ROOT / "docs/research/erbench/confirmation-20261212"
PRIOR = ROOT / "docs/research/erbench/continuation-20261211"
LEGACY = ROOT / "docs/research/hybridsr/erbench-prequalification"
ARMS = ("submitted-joint", "translated")
CANDIDATE = "d6187057d41058ffcc3994156e245424524ca775"
HISTORICAL = "b5b450ace959abe4892fc4694d846d8ddae694df"
PUBLISHED_BASE = "54c51590552f132647f90fb6ed9358de8107092c"
MEMBERSHIP_SHA = "113a2d5aaf8f0732ee8a87c0fb2a23d50d91ca89276f4067de23f6f39f2f6942"
MEMBERSHIP_GZIP_SHA = "27e895880db24e02a63308eae817ea631cb3f896d72923b3136c4daaa73a4bec"
SEEDS = (2026121201, 2026121202, 2026121203)
SCHEMA = "erbench-translated-confirmation/v1"
PACKAGES = {"numpy": "2.3.5", "scipy": "1.17.0", "pandas": "2.2.3",
            "scikit-learn": "1.8.0", "sympy": "1.14.0", "tqdm": "4.67.1",
            "zss": "1.2.0", "six": "1.17.0"}
FIELDS = ("id", "train_sha256", "solver", "status", "startup_seconds", "fit_seconds",
          "expression", "selected_rank", "ranked", "complexity", "parameters",
          "nonportable_candidates", "termination", "fallback", "exit_code", "diagnostic")
sha, digest = isolated.sha, isolated.digest
read_json, checked = isolated.read_json, isolated.checked_envelope
JAVA_INJECTIONS = ("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS", "LD_PRELOAD")


def git(root, *args):
    environment = dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_OPTIONAL_LOCKS="0",
                       GIT_NO_REPLACE_OBJECTS="1")
    return subprocess.check_output(["git", "--no-replace-objects", "-C", str(root), *args], env=environment)


def bytes_once(path, data):
    path = Path(path)
    if path.exists():
        if path.is_symlink() or path.read_bytes() != data:
            raise ValueError("different existing artifact: " + str(path))
        return
    path.parent.mkdir(parents=True, exist_ok=True)
    descriptor, temporary = tempfile.mkstemp(prefix=".pending-" + path.name + "-", dir=path.parent)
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


def json_once(path, value):
    bytes_once(path, isolated.canonical(value) + b"\n")


def receipt(path, value):
    json_once(path, isolated.envelope(value))


def tracked_files(root, paths):
    result = {}
    for path in sorted(set(Path(p).resolve() for p in paths)):
        path.relative_to(root.resolve())
        result[str(path.relative_to(root.resolve()))] = sha(path)
    return result


def verify_artifacts(root, files):
    for name, expected in files.items():
        path = root / name
        if Path(name).is_absolute() or ".." in Path(name).parts or sha(path) != expected:
            raise ValueError("changed artifact: " + name)


def table_write(path, rows, fields=None):
    rows = list(rows)
    fields = fields or list(dict.fromkeys(key for row in rows for key in row))
    stream = io.StringIO(newline="")
    writer = csv.DictWriter(stream, fieldnames=fields, delimiter="\t", lineterminator="\n")
    writer.writeheader()
    for row in rows:
        writer.writerow({key: row.get(key, "") for key in fields})
    bytes_once(path, stream.getvalue().encode())


def member_data():
    path = PRIOR / "confirmation-membership.json.gz"
    if sha(path) != MEMBERSHIP_GZIP_SHA:
        raise ValueError("membership gzip changed")
    content = gzip.decompress(path.read_bytes())
    if hashlib.sha256(content).hexdigest() != MEMBERSHIP_SHA:
        raise ValueError("membership changed")
    value = json.loads(content)
    cases = value["cases"]
    if (value["candidate_product"], value["reference_product"], value["candidate_profile"],
            value["candidate_provider"], value["candidate_selection"]) != (
            CANDIDATE, HISTORICAL, "translated", "none", "parsimonious().or(best)"):
        raise ValueError("membership method changed")
    if len(cases) != 768 or len({c["id"] for c in cases}) != 768 or len({c["family"] for c in cases}) != 256:
        raise ValueError("incomplete membership")
    if tuple(value["seeds"]) != SEEDS or any(c["seed"] not in SEEDS for c in cases):
        raise ValueError("confirmation seeds changed")
    return value


def source_rows(source, membership, prior_manifest):
    from prepare import shape, digest as text_digest
    rows = list(csv.DictReader((source / "train.csv").open(encoding="utf-8", newline="")))
    groups = {}
    for row in rows:
        family = text_digest("erbench-family-v1:" + shape(ast.parse(
            row["expression"].replace("^", "**"), mode="eval").body))
        if int(family, 16) % 5 == 0:
            groups.setdefault(family, []).append(row)
    old = read_json(prior_manifest)
    excluded = {entry["family"] for entry in old.values()}
    expected_old = set(sorted(groups, key=lambda x: (text_digest("erbench-prequalification-20261211:" + x), x))[:256])
    if len(groups) != 1065 or len(old) != 768 or excluded != expected_old:
        raise ValueError("original panel/corpus changed")
    salt = "erbench-translated-confirmation-20261211:"
    remaining = set(groups) - excluded
    selected = sorted(remaining, key=lambda x: (text_digest(salt + x), x))[:256]
    expected, representatives = [], {}
    for family in selected:
        row = min(groups[family], key=lambda x: text_digest(x["task_ID"]))
        representatives[family] = row
        for seed in SEEDS:
            expected.append({"id": text_digest(salt + row["task_ID"] + "/" + str(seed))[:24],
                             "family": family, "task": row["task_ID"], "seed": seed})
    if len(remaining) != 809 or membership["cases"] != expected:
        raise ValueError("fixed confirmation membership differs from corpus")
    if sha(prior_manifest) != membership["prior_manifest_sha256"]:
        raise ValueError("prior manifest bytes changed")
    return representatives


def directory_files(path):
    return {str(p.relative_to(path)): sha(p) for p in sorted(path.rglob("*")) if p.is_file()}


def runtime_identity():
    if any(os.environ.get(name) for name in JAVA_INJECTIONS):
        raise ValueError("Java/native injection variables must be empty")
    if sys.flags.hash_randomization != 0 or os.environ.get("PYTHONHASHSEED") != "0":
        raise ValueError("start this coordinator with PYTHONHASHSEED=0")
    value = isolated.runtime_identity()
    value["python_hash_randomization"] = sys.flags.hash_randomization
    value["java_injection_environment"] = {name: "" for name in JAVA_INJECTIONS}
    return value


def freeze_source(args):
    membership = member_data()
    current = git(ROOT, "rev-parse", "HEAD").decode().strip()
    review = read_json(args.review)
    if review.get("approved_to_freeze") is not True or review.get("harness_commit") != current:
        raise ValueError("independent review does not approve this committed harness")
    if git(ROOT, "status", "--porcelain", "--untracked-files=normal"):
        raise ValueError("commit the complete harness before runtime freeze")
    files = isolated.upstream_files(args.source.resolve(), LEGACY / "initial-source-manifest.json")
    source_rows(args.source.resolve(), membership, args.prior_manifest.resolve())
    files[str(args.prior_manifest.resolve())] = sha(args.prior_manifest)
    files[str(args.review.resolve())] = sha(args.review)
    isolated.verify_files(review.get("files", {}))
    files.update(review.get("files", {}))
    files[str(args.analysis_deps_manifest.resolve())] = sha(args.analysis_deps_manifest)
    build = read_json(args.build)
    if build.get("candidate") != CANDIDATE or build.get("historical") != HISTORICAL or build.get("builds_passed") is not True:
        raise ValueError("missing successful source-bound build receipt")
    isolated.verify_files(build["files"])
    files.update(build["files"])
    files[str(args.build.resolve())] = sha(args.build)
    files[str(PRIOR / "confirmation-membership.json.gz")] = sha(PRIOR / "confirmation-membership.json.gz")
    for path in (PRIOR / "CONFIRMATION.md", DOC / "EXECUTION.md", LEGACY / "initial-source-manifest.json",
                 LEGACY / "SubmittedErbenchReplay.java"):
        files[str(path)] = sha(path)
    repositories = {str(ROOT): current, str(args.candidate.resolve()): CANDIDATE,
                    str(args.historical.resolve()): HISTORICAL}
    for root, revision in repositories.items():
        root = Path(root)
        if git(root, "rev-parse", "HEAD").decode().strip() != revision or git(
                root, "status", "--porcelain", "--untracked-files=normal"):
            raise ValueError("source checkout is not clean at its fixed revision: " + str(root))
        for name in git(root, "ls-files", "-z").split(b"\0"):
            if name:
                path = root / name.decode()
                if path.suffix in (".java", ".py", ".xml"):
                    files[str(path)] = sha(path)
    directories, classpaths = {}, {}
    for arm, cp_file in (("translated", args.classpath), ("submitted-joint", args.submitted_classpath)):
        cp_file = cp_file.resolve()
        entries = cp_file.read_text().strip().split(os.pathsep)
        if not entries or any(not entry for entry in entries):
            raise ValueError("empty classpath entry would silently include the working directory")
        classpaths[arm] = os.pathsep.join(str(Path(p).resolve()) for p in entries)
        files[str(cp_file)] = sha(cp_file)
        for name in classpaths[arm].split(os.pathsep):
            path = Path(name)
            if path.is_dir():
                inventory = directory_files(path)
                if not inventory:
                    raise ValueError("empty classpath directory: " + name)
                directories[name] = inventory
                files.update({str(path / relative): value for relative, value in inventory.items()})
            else:
                files[name] = sha(path)
    if build.get("classpaths") != classpaths:
        raise ValueError("runtime classpaths do not match the source-bound build receipt")
    runtime = runtime_identity()
    if {name: data["version"] for name, data in runtime["packages"].items()} != PACKAGES:
        raise ValueError("analysis package versions differ from the fixed environment")
    java = Path(args.java).resolve()
    for path in (java, java.parent / "javac", java.parents[1] / "release",
                 java.parents[1] / "lib/modules", java.parents[1] / "lib/server/libjvm.so"):
        files[str(path)] = sha(path)
    version = subprocess.check_output([str(java), "-version"], stderr=subprocess.STDOUT, text=True)
    if 'version "25.0.5.1"' not in version:
        raise ValueError("expected the retained Java 25.0.5.1 runtime")
    cpus = sorted(os.sched_getaffinity(0))[:2]
    if len(cpus) != 2:
        raise ValueError("two fixed logical CPUs required")
    frozen = {"schema": SCHEMA + "/runtime", "harness_commit": current, "repositories": repositories,
              "source": str(args.source.resolve()), "prior_manifest": str(args.prior_manifest.resolve()),
              "membership": membership, "membership_sha256": MEMBERSHIP_SHA, "arms": list(ARMS),
              "java": str(java), "java_version": version, "classpaths": classpaths, "cpus": cpus,
              "files": files, "directories": directories, "runtime": runtime,
              "settings": {"fit_seconds": 45, "native_seconds": 120, "heap_mib": 768,
                           "fit_workers": 2, "symbolic_workers": 2, "symbolic_seconds": 30,
                           "symbolic_memory_mib": 768, "bootstrap_replicates": 20000,
                           "bootstrap_seed": 2026121299},
              "new_observations_generated": False, "models_fitted": False, "entry_authorized": False}
    changed = git(ROOT, "diff", "--name-only", "--diff-filter=ACMRT", PUBLISHED_BASE, current, "--").decode().splitlines()
    frozen["publication_code"] = {name: sha(ROOT / name) for name in changed}
    if not {"scripts/erbench/confirmation.py", "scripts/erbench/confirmation_audit.py",
            "scripts/erbench/confirmation_metrics.py", "scripts/erbench/test_confirmation.py",
            "docs/research/erbench/confirmation-20261212/EXECUTION.md"} <= set(frozen["publication_code"]):
        raise ValueError("complete reviewed continuation is not committed")
    receipt(args.output, frozen)
    print(json.dumps({"runtime_freeze": str(args.output.resolve()), "sha256": sha(args.output)}))


def verify_runtime(path):
    value = checked(path)
    if value["schema"] != SCHEMA + "/runtime" or value["arms"] != list(ARMS):
        raise ValueError("wrong runtime design")
    isolated.verify_files(value["files"])
    for name, expected in value["directories"].items():
        if directory_files(Path(name)) != expected:
            raise ValueError("classpath directory inventory changed")
    for root, revision in value["repositories"].items():
        if git(root, "rev-parse", "HEAD").decode().strip() != revision or git(
                root, "status", "--porcelain", "--untracked-files=normal"):
            raise ValueError("source checkout changed")
    if runtime_identity() != value["runtime"]:
        raise ValueError("Python/runtime identity changed")
    if not set(value["cpus"]) <= os.sched_getaffinity(0):
        raise ValueError("fixed CPUs no longer available")
    return value


@contextmanager
def work_lock(work):
    work.mkdir(parents=True, exist_ok=True)
    with (work / ".execution.lock").open("a+b") as stream:
        fcntl.flock(stream, fcntl.LOCK_EX | fcntl.LOCK_NB)
        archive_unpublished(work)
        yield


def archive_unpublished(work, roots=None):
    """Keep crashed atomic-write bytes, but never treat them as receipts."""
    archive = work / "unpublished-atomic-artifacts"
    for base in roots or (work,):
        for path in sorted(base.rglob(".pending-*")):
            if archive in path.parents:
                continue
            fingerprint = sha(path)
            target = archive / fingerprint / path.relative_to(work)
            target.parent.mkdir(parents=True, exist_ok=True)
            if target.exists():
                if sha(target) != fingerprint:
                    raise ValueError("changed unpublished atomic artifact")
                path.unlink()
            else:
                path.rename(target)


def work_runtime(work):
    run = checked(work / "run.json")
    path = Path(run["runtime_freeze"])
    if sha(path) != run["runtime_sha256"]:
        raise ValueError("runtime freeze changed")
    frozen = verify_runtime(path)
    publication = Path(run["publication"])
    if sha(publication) != run["publication_sha256"]:
        raise ValueError("publication attestation changed")
    verify_publication(publication, path, frozen)
    return run, frozen


def verify_publication(path, runtime_path, frozen):
    """Require the coordinator's independent, post-publication read-back receipt.

    This is an evidence gate, not an API credential or a substitute for remote
    verification. The publisher must actually read back all listed file bytes.
    """
    value = checked(path)
    if (value.get("schema"), value.get("repository"), value.get("pull_request"), value.get("verified_remote")) != (
            SCHEMA + "/publication", "carstenartur/Regelsuche", 1667, True):
        raise ValueError("missing verified publication of the pre-observation freeze")
    if not re.fullmatch("[0-9a-f]{40}", value.get("published_commit", "")):
        raise ValueError("invalid published commit")
    if value.get("harness_commit") != frozen["harness_commit"] or value.get("runtime_sha256") != sha(runtime_path):
        raise ValueError("published runtime/harness identity mismatch")
    if value.get("code_files") != frozen["publication_code"]:
        raise ValueError("published code file set differs from reviewed freeze")
    if not value.get("runtime_repository_path") or not value.get("verified_at_utc"):
        raise ValueError("missing publication read-back provenance")
    return value


def attempt_paths(work, phase, key):
    base = work / "receipts" / phase
    return base / "started" / (key + ".json"), base / "completed" / (key + ".json")


def existing_attempt(work, phase, key, request):
    started, completed = attempt_paths(work, phase, key)
    if completed.exists() and not started.exists():
        raise ValueError("completed receipt has no start receipt")
    if started.exists():
        intent = checked(started)
        if intent != {"schema": SCHEMA + "/attempt", "request": request}:
            raise ValueError("start receipt belongs to a different request")
    if completed.exists():
        value = checked(completed)
        if value["request_sha256"] != digest(request) or value["schema"] != SCHEMA + "/result":
            raise ValueError("completed receipt identity mismatch")
        verify_artifacts(work, value["files"])
        return "complete", value["result"]
    return ("interrupted", None) if started.exists() else ("new", None)


def start_attempt(work, phase, key, request):
    path, _ = attempt_paths(work, phase, key)
    receipt(path, {"schema": SCHEMA + "/attempt", "request": request})


def end_attempt(work, phase, key, request, result, paths):
    _, path = attempt_paths(work, phase, key)
    receipt(path, {"schema": SCHEMA + "/result", "request_sha256": digest(request),
                   "result": result, "files": tracked_files(work, paths)})
    return result


def request_identity(run, phase, key, **extra):
    return {"runtime_sha256": run["runtime_sha256"], "phase": phase, "id": key, **extra}


def preserve_partial(work, phase, key, paths):
    archive = work / "interrupted-artifacts" / phase / key
    for path in paths:
        if path.exists():
            fingerprint = sha(path)
            target = archive / fingerprint / path.relative_to(work)
            target.parent.mkdir(parents=True, exist_ok=True)
            if target.exists():
                if sha(target) != fingerprint:
                    raise ValueError("changed previously preserved partial artifact")
                path.unlink()
            else:
                path.rename(target)
    return sorted(p for p in archive.rglob("*") if p.is_file())


def prepare_panel(args):
    work = args.work.resolve()
    frozen = verify_runtime(args.source_freeze.resolve())
    publication = verify_publication(args.publication.resolve(), args.source_freeze.resolve(), frozen)
    if work.exists() and any(p.name not in (".execution.lock", "unpublished-atomic-artifacts") for p in work.iterdir()):
        if not args.resume:
            raise ValueError("existing work requires --resume")
    run = {"schema": SCHEMA + "/run", "runtime_freeze": str(args.source_freeze.resolve()),
           "runtime_sha256": sha(args.source_freeze), "membership_sha256": MEMBERSHIP_SHA,
           "publication": str(args.publication.resolve()), "publication_sha256": sha(args.publication),
           "published_commit": publication["published_commit"]}
    receipt(work / "run.json", run)
    source = Path(frozen["source"])
    rows = source_rows(source, frozen["membership"], Path(frozen["prior_manifest"]))
    sys.path.insert(0, str(source / "src"))
    from benchmark import generate_problems
    from prepare import save_matrix
    import numpy as np
    entries, segments = {}, [[] for _ in range(8)]
    progress_inventory(work, "generation", [c["id"] for c in frozen["membership"]["cases"]])
    for index, case in enumerate(frozen["membership"]["cases"]):
        key = case["id"]
        segments[index // 96].append(key)
        request = request_identity(run, "generation", key, case=case)
        state, result = existing_attempt(work, "generation", key, request)
        train = work / "panel/train" / (key + ".bin")
        external = work / "sealed-scoring" / (key + ".bin")
        if state != "complete":
            result = {k: case[k] for k in ("task", "family", "seed")}
            result.update(expression=None, train_sha256="", external_sha256="", generation_status="error",
                          generation_diagnostic="interrupted attempt; no retry")
            paths = []
            if state == "new":
                start_attempt(work, "generation", key, request)
                row = rows[case["family"]]
                try:
                    np.random.seed((int(case["family"][:8], 16) + case["seed"]) % 2**32)
                    spec = dict(expression=row["expression"], support=ast.literal_eval(row["support"]), dtype=row["dtype"])
                    problem, = generate_problems([spec], [64], 0., [.5], verbose=False)
                    train.parent.mkdir(parents=True, exist_ok=True)
                    external.parent.mkdir(parents=True, exist_ok=True)
                    save_matrix(train, problem["X"], problem["y"])
                    save_matrix(external, problem["X_eval"], problem["y_eval"])
                    result.update(expression=problem["expression"], train_sha256=sha(train),
                                  external_sha256=sha(external), generation_status="ok", generation_diagnostic="")
                    paths = [train, external]
                except Exception as error:
                    result["generation_diagnostic"] = type(error).__name__ + ": " + str(error)
            if result["generation_status"] != "ok":
                paths = preserve_partial(work, "generation", key, [train, external])
            end_attempt(work, "generation", key, request, result, paths)
        entries[key] = result
    (work / "sealed-scoring").mkdir(exist_ok=True)
    json_once(work / "sealed-scoring/manifest.json", entries)
    panel = {"ids": sorted(entries), "segments": segments, "runtime_sha256": run["runtime_sha256"],
             "generation": [{"id": key, "status": entry["generation_status"]} for key, entry in sorted(entries.items())]}
    json_once(work / "panel.json", panel)
    progress_inventory(work, "generation", panel["ids"], complete=True)
    verify_runtime(args.source_freeze)
    receipt(work / "generation.complete.json", {"files": tracked_files(work, [work / "panel.json",
        *sorted((work / "panel/train").glob("*.bin")), *sorted((work / "sealed-scoring").glob("*")),
        *sorted((work / "receipts/generation").rglob("*.json"))])})
    print(json.dumps({"planned": len(entries), "generated": sum(x["generation_status"] == "ok" for x in entries.values())}))


def progress_inventory(work, phase, keys, complete=False):
    expected = {key + ".json" for key in keys}
    start = work / "receipts" / phase / "started"
    end = work / "receipts" / phase / "completed"
    a = {p.name for p in start.glob("*")}
    b = {p.name for p in end.glob("*")}
    if not b <= a <= expected or (complete and (a != expected or b != expected)):
        raise ValueError("missing/extra phase receipts: " + phase)


def verify_complete(work, name):
    value = checked(work / (name + ".complete.json"))
    verify_artifacts(work, value["files"])
    return value


def panel_and_entries(work):
    verify_complete(work, "generation")
    panel = read_json(work / "panel.json")
    entries = read_json(work / "sealed-scoring/manifest.json")
    if sorted(entries) != panel["ids"] or len(entries) != 768 or len(panel["segments"]) != 8:
        raise ValueError("incomplete generated design")
    if sorted(key for block in panel["segments"] for key in block) != panel["ids"]:
        raise ValueError("wrong family-block assignment")
    progress_inventory(work, "generation", panel["ids"], complete=True)
    expected_train = {key + ".bin" for key, row in entries.items() if row["generation_status"] == "ok"}
    if {p.name for p in (work / "panel/train").glob("*")} != expected_train:
        raise ValueError("changed training file set")
    if {p.name for p in (work / "sealed-scoring").glob("*")} != expected_train | {"manifest.json"}:
        raise ValueError("changed sealed scoring file set")
    return panel, entries


def parent_guard(expected_parent, group_cleanup=False):
    """Linux child cleanup also covers an abruptly killed parent coordinator."""
    requested = signal.SIGTERM if group_cleanup else signal.SIGKILL
    if group_cleanup:
        guard_pid = os.getpid()

        def terminate_guard_or_child(signum, _frame):
            if os.getpid() == guard_pid:
                os.killpg(os.getpgrp(), signal.SIGKILL)
            else:
                # A forked author child retains its own ordinary SIGTERM exit.
                signal.signal(signum, signal.SIG_DFL)
                os.kill(os.getpid(), signum)

        signal.signal(signal.SIGTERM, terminate_guard_or_child)
    libc = ctypes.CDLL(None, use_errno=True)
    if libc.prctl(1, int(requested), 0, 0, 0) != 0:
        raise OSError(ctypes.get_errno(), "cannot install parent-death signal")
    if os.getppid() != expected_parent:
        os.killpg(os.getpgrp(), signal.SIGKILL) if group_cleanup else os._exit(125)


def java_worker_command(frozen, mode, arm, directory, core):
    driver = ("de.regelsuche.sdk.discovery.SubmittedErbenchReplay" if arm == "submitted-joint"
              else "de.regelsuche.sdk.discovery.AdaptiveErbenchStudy")
    return [sys.executable, str(Path(__file__).resolve()), "_java", str(os.getpid()), str(core),
            frozen["java"], "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp",
            frozen["classpaths"][arm], driver, mode, arm, str(directory.resolve())]


def worker_type():
    sys.path.insert(0, str(ROOT / "docs/research/adaptive-erbench"))
    from run import Worker
    return Worker


def warmup_matrix(path):
    data = bytearray(struct.pack(">ii", 64, 2))
    for i in range(64):
        a, b = i / 63, ((17 * i) % 64) / 63
        data.extend(struct.pack(">ddd", a, b, a + b))
    bytes_once(path, bytes(data))


def model_paths(work, arm, key):
    return [work / arm / "portfolio" / (key + ".tsv.gz"), work / arm / "trace" / (key + ".json")]


def portfolio_rows(work, arm, key):
    path = model_paths(work, arm, key)[0]
    if not path.is_file():
        return []
    with gzip.open(path, "rt", encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def validate_model(work, arm, key, row, training_hash):
    paths = model_paths(work, arm, key)
    if row["status"] != "ok":
        if paths[0].exists():
            raise ValueError("unsuccessful fit has an active portfolio")
        return
    rows = portfolio_rows(work, arm, key)
    selected = [(rank, item) for rank, item in enumerate(rows, 1) if item["selected"] == "1"]
    if len(rows) != int(row["ranked"]) or len(selected) != 1:
        raise ValueError("incomplete ranking or ambiguous selection")
    rank, item = selected[0]
    if rank != int(row["selected_rank"]) or item["expression"] != row["expression"] or not row["expression"]:
        raise ValueError("selected expression or rank changed")
    if int(item["complexity"]) != int(row["complexity"]) or int(item["parameters"]) != int(row["parameters"]):
        raise ValueError("selected model identity changed")
    trace = read_json(paths[1])
    if (trace["id"], trace["solver"], trace["training_sha256"]) != (key, arm, training_hash):
        raise ValueError("model trace belongs to different training inputs")
    for item in rows:
        if len(item["train_prediction_sha256"]) != 64:
            raise ValueError("missing prediction fingerprint")


def fit_request(run, work, arm, key, entry):
    return request_identity(run, "fit", key, arm=arm, panel_sha256=sha(work / "panel.json"),
                            train_sha256=entry["train_sha256"], generation_status=entry["generation_status"])


def failed_fit(key, arm, training_hash, status, diagnostic):
    row = {name: "" for name in FIELDS}
    row.update(id=key, solver=arm, train_sha256=training_hash, status=status, diagnostic=diagnostic,
               selected_rank=0, ranked=0, complexity=0, parameters=0, nonportable_candidates=0,
               startup_seconds=None, fit_seconds=None)
    return row


def fit_block(work, run, frozen, segment, keys, entries, core):
    Worker = worker_type()
    warm = work / "warmup-inputs" / f"warmup-{segment}.bin"
    warmup_matrix(warm)
    (work / "logs").mkdir(exist_ok=True)
    for arm in ARMS if segment % 2 == 0 else tuple(reversed(ARMS)):
        worker = None
        generation = len(list((work / "logs").glob(f"fit-{arm}-{segment}-*.stderr")))
        try:
            for key in sorted(keys):
                entry = entries[key]
                request = fit_request(run, work, arm, key, entry)
                receipt_key = arm + "--" + key
                state, row = existing_attempt(work, "fit", receipt_key, request)
                if state == "complete":
                    validate_model(work, arm, key, row, entry["train_sha256"])
                    continue
                paths = model_paths(work, arm, key)
                row = failed_fit(key, arm, entry["train_sha256"], "error", "interrupted attempt; no retry")
                if state == "new":
                    start_attempt(work, "fit", receipt_key, request)
                    if entry["generation_status"] != "ok":
                        row.update(status="generation_error", diagnostic="registered upstream generation failure")
                    else:
                        began = time.monotonic()
                        startup = 0.0
                        fitting = False
                        startup_began = began
                        try:
                            if worker is None:
                                generation += 1
                                worker = Worker(java_worker_command(frozen, "fit", arm, work / arm, core),
                                                work / "logs" / f"fit-{arm}-{segment}-{generation}.stderr")
                                warm_paths = model_paths(work, arm, warm.stem)
                                preserve_partial(work, "warmup-before", f"{arm}-{segment}-{generation}", warm_paths)
                                initialized = worker.request(warm, 120)
                                if initialized.get("status") != "ok":
                                    raise RuntimeError("initialization failed: " + str(initialized))
                                startup = time.monotonic() - worker.started
                                preserve_partial(work, "warmup-complete", f"{arm}-{segment}-{generation}", warm_paths)
                            train = work / "panel/train" / (key + ".bin")
                            if sha(train) != entry["train_sha256"]:
                                raise ValueError("training input changed before fit")
                            began = time.monotonic()
                            fitting = True
                            result = worker.request(train, 45)
                            elapsed = time.monotonic() - began
                            if result.get("status") not in ("ok", "error", "abstain"):
                                raise ValueError("invalid worker fit status")
                            row.update({name: result.get(name, "") for name in FIELDS if name not in
                                        ("id", "solver", "train_sha256", "startup_seconds", "fit_seconds", "exit_code")})
                            row.update(startup_seconds=startup, fit_seconds=elapsed)
                            if row["status"] == "ok":
                                validate_model(work, arm, key, row, entry["train_sha256"])
                            if sha(train) != entry["train_sha256"]:
                                raise ValueError("training input changed during fit")
                        except (Exception, ) as error:
                            row = failed_fit(key, arm, entry["train_sha256"],
                                             "timeout" if isinstance(error, queue.Empty) else "error",
                                             type(error).__name__ + ": " + str(error))
                            row.update(startup_seconds=startup if fitting else time.monotonic() - startup_began,
                                       fit_seconds=time.monotonic() - began if fitting else None)
                            if worker is not None:
                                worker.close()
                                row["exit_code"] = worker.process.returncode
                                worker = None
                retained = []
                if row["status"] != "ok":
                    retained = preserve_partial(work, "fit", receipt_key, paths)
                    json_once(paths[1], {"id": key, "solver": arm, "status": row["status"],
                              "training_sha256": entry["train_sha256"], "diagnostic": row["diagnostic"]})
                    paths = [paths[1]]
                end_attempt(work, "fit", receipt_key, request, row, [*paths, *retained])
            print(json.dumps({"fit_block": segment, "arm": arm, "accounted_for": len(keys)}), flush=True)
        finally:
            if worker is not None:
                worker.close()


def fit_panel(args):
    work = args.work.resolve()
    run, frozen = work_runtime(work)
    panel, entries = panel_and_entries(work)
    keys = [arm + "--" + key for arm in ARMS for key in panel["ids"]]
    progress_inventory(work, "fit", keys)
    if (work / "fits.complete.json").exists():
        verify_fits(work)
        return
    if not args.resume and any((work / "receipts/fit/started").glob("*.json")):
        raise ValueError("existing fitting attempts require --resume")
    def group(index):
        for segment in range(index, 8, 2):
            fit_block(work, run, frozen, segment, panel["segments"][segment], entries, frozen["cpus"][index])
    with ThreadPoolExecutor(max_workers=2) as pool:
        list(pool.map(group, range(2)))
    progress_inventory(work, "fit", keys, complete=True)
    verify_runtime(Path(run["runtime_freeze"]))


def fit_artifacts(work):
    paths = [work / "run.json", work / "panel.json", work / "generation.complete.json"]
    for prefix in ("receipts/generation", "receipts/fit", "panel/train", "sealed-scoring",
                   "warmup-inputs", "interrupted-artifacts/generation", "interrupted-artifacts/fit",
                   "interrupted-artifacts/warmup-before", "interrupted-artifacts/warmup-complete", *ARMS):
        paths.extend(p for p in (work / prefix).rglob("*") if p.is_file())
    paths.extend((work / "logs").glob("fit-*.stderr"))
    paths.extend(work / (arm + ".tsv") for arm in ARMS)
    return sorted(set(paths))


def freeze_fits(args):
    work = args.work.resolve()
    run, _ = work_runtime(work)
    panel, entries = panel_and_entries(work)
    progress_inventory(work, "fit", [arm + "--" + key for arm in ARMS for key in panel["ids"]], complete=True)
    for arm in ARMS:
        rows = []
        for key in panel["ids"]:
            state, row = existing_attempt(work, "fit", arm + "--" + key, fit_request(run, work, arm, key, entries[key]))
            if state != "complete":
                raise ValueError("incomplete fit")
            validate_model(work, arm, key, row, entries[key]["train_sha256"])
            rows.append(row)
        table_write(work / (arm + ".tsv"), rows, FIELDS)
    receipt(work / "fits.complete.json", {"schema": SCHEMA + "/fits", "arms": list(ARMS),
            "ids": panel["ids"], "runtime_sha256": run["runtime_sha256"], "files": tracked_files(work, fit_artifacts(work))})
    print(json.dumps({"fits_frozen": len(panel["ids"]) * len(ARMS), "sha256": sha(work / "fits.complete.json")}))


def verify_fits(work):
    value = verify_complete(work, "fits")
    if value["arms"] != list(ARMS) or len(value["ids"]) != 768:
        raise ValueError("wrong fit freeze design")
    if tracked_files(work, fit_artifacts(work)) != value["files"]:
        raise ValueError("fit evidence file set changed")
    return value


def native_paths(work, arm, key):
    base = work / "native" / arm
    return [base / (key + ".tsv"), base / (key + ".selected.bin")]


def native_request(run, work, arm, key):
    return request_identity(run, "native", key, arm=arm, fit_freeze_sha256=sha(work / "fits.complete.json"))


def native_panel(args):
    work = args.work.resolve()
    run, frozen = work_runtime(work)
    fits = verify_fits(work)
    panel, _ = panel_and_entries(work)
    expected = {p.name: sha(p) for p in (work / "sealed-scoring").glob("*")}
    scoring = work / "panel/scoring"
    scoring.mkdir(exist_ok=True)
    for name in expected:
        target = scoring / name
        if not target.exists():
            target.hardlink_to(work / "sealed-scoring" / name)
    if {p.name: sha(p) for p in scoring.glob("*")} != expected:
        raise ValueError("external aliases changed")
    keys = [arm + "--" + key for arm in ARMS for key in panel["ids"]]
    progress_inventory(work, "native", keys)
    if (work / "native.complete.json").exists():
        verify_native(work)
        return
    if not args.resume and any((work / "receipts/native/started").glob("*.json")):
        raise ValueError("existing native attempts require --resume")
    Worker = worker_type()
    for arm in ARMS:
        rows = {row["id"]: row for row in isolated.table(work / (arm + ".tsv"))}
        worker = None
        generation = len(list((work / "logs").glob(f"native-{arm}-*.stderr")))
        try:
            for key in panel["ids"]:
                request = native_request(run, work, arm, key)
                receipt_key = arm + "--" + key
                state, result = existing_attempt(work, "native", receipt_key, request)
                if state == "complete":
                    continue
                paths = native_paths(work, arm, key)
                result = {"status": "error", "diagnostic": "interrupted attempt; no retry", "exit_code": None}
                if state == "new":
                    start_attempt(work, "native", receipt_key, request)
                    if rows[key]["status"] != "ok":
                        result = {"status": "not_applicable", "diagnostic": "no successful frozen fit", "exit_code": None}
                    else:
                        began = time.monotonic()
                        try:
                            if worker is None:
                                generation += 1
                                worker = Worker(java_worker_command(frozen, "native", arm, work, frozen["cpus"][0]),
                                                work / "logs" / f"native-{arm}-{generation}.stderr")
                            result = worker.request(key, 120)
                            if result.get("status") != "ok":
                                raise RuntimeError("native worker did not complete: " + str(result))
                            if not all(path.is_file() for path in paths):
                                raise ValueError("native worker has incomplete outputs")
                            result["exit_code"] = None
                        except Exception as error:
                            result = {"status": "timeout" if isinstance(error, queue.Empty) else "error",
                                      "diagnostic": type(error).__name__ + ": " + str(error), "exit_code": None}
                            if worker is not None:
                                worker.close()
                                result["exit_code"] = worker.process.returncode
                                worker = None
                        result["seconds"] = time.monotonic() - began
                if result["status"] != "ok":
                    paths = preserve_partial(work, "native", receipt_key, paths)
                end_attempt(work, "native", receipt_key, request, result, paths)
            print(json.dumps({"native_arm": arm, "accounted_for": len(panel["ids"])}), flush=True)
        finally:
            if worker is not None:
                worker.close()
    progress_inventory(work, "native", keys, complete=True)
    verify_fits(work)
    verify_runtime(Path(run["runtime_freeze"]))
    paths = [p for base in (work / "native", work / "receipts/native", work / "interrupted-artifacts/native", scoring)
             for p in base.rglob("*") if p.is_file()]
    paths.extend((work / "logs").glob("native-*.stderr"))
    receipt(work / "native.complete.json", {"schema": SCHEMA + "/native", "files": tracked_files(work, paths)})


def verify_native(work):
    value = verify_complete(work, "native")
    paths = [p for base in (work / "native", work / "receipts/native", work / "interrupted-artifacts/native", work / "panel/scoring")
             for p in base.rglob("*") if p.is_file()]
    paths.extend((work / "logs").glob("native-*.stderr"))
    if tracked_files(work, paths) != value["files"]:
        raise ValueError("native evidence file set changed")
    return value


def score_native(args):
    import confirmation_metrics as metrics
    work = args.work.resolve()
    run, _ = work_runtime(work)
    fits = verify_fits(work)
    verify_native(work)
    _, entries = panel_and_entries(work)
    rows, availability = [], []
    for arm in ARMS:
        models = {row["id"]: row for row in isolated.table(work / (arm + ".tsv"))}
        for key in fits["ids"]:
            state, process = existing_attempt(work, "native", arm + "--" + key, native_request(run, work, arm, key))
            if state != "complete":
                raise ValueError("incomplete native attempt")
            native_file = native_paths(work, arm, key)[0]
            candidates = isolated.table(native_file) if process["status"] == "ok" else []
            row, present = metrics.native_case(work, arm, key, entries[key], models[key],
                                               portfolio_rows(work, arm, key), process, candidates)
            rows.append(row)
            availability.append(present)
    table_write(work / "native-results.tsv", rows)
    table_write(work / "availability.tsv", availability)
    verify_fits(work)
    verify_native(work)
    verify_runtime(Path(run["runtime_freeze"]))
    receipt(work / "numerical.complete.json", {"schema": SCHEMA + "/numerical", "files": tracked_files(work,
            [work / "native-results.tsv", work / "availability.tsv"])})
    print(json.dumps({"native_rows": len(rows), "source": "frozen Java vectors; no symbolic evaluation"}))


def main():
    if len(sys.argv) > 1 and sys.argv[1] in ("_java", "_symbolic", "_replacements"):
        mode = sys.argv[1]
        parent_guard(int(sys.argv[2]), group_cleanup=mode != "_java")
        if mode == "_java":
            if any(os.environ.get(name) for name in JAVA_INJECTIONS):
                raise ValueError("Java/native injection variables must be empty")
            os.sched_setaffinity(0, {int(sys.argv[3])})
            os.execv(sys.argv[4], sys.argv[4:])
        else:
            import confirmation_audit as audit
            function = audit.symbolic_child if mode == "_symbolic" else audit.replacement_child
            function(Path(sys.argv[3]), Path(sys.argv[4]))
        return
    if sys.flags.hash_randomization != 0 or not sys.dont_write_bytecode:
        os.execv(sys.executable, [sys.executable, "-B", str(Path(__file__).resolve()), *sys.argv[1:]])
    p = argparse.ArgumentParser(description=__doc__)
    sub = p.add_subparsers(dest="command", required=True)
    frozen = sub.add_parser("freeze-source", help="bind reviewed source, compiled runtime and original inputs")
    for name in ("candidate", "historical", "source", "prior-manifest", "classpath", "submitted-classpath", "java", "review", "build", "analysis-deps-manifest", "output"):
        frozen.add_argument("--" + name, type=Path, required=True)
    prepared = sub.add_parser("prepare", help="generate the fixed public panel only after verified freeze publication")
    prepared.add_argument("work", type=Path)
    prepared.add_argument("--source-freeze", type=Path, required=True)
    prepared.add_argument("--publication", type=Path, required=True)
    prepared.add_argument("--resume", action="store_true")
    for name in ("fit", "freeze-fits", "native", "score-native", "symbolic", "audit-targets", "summarize", "verify"):
        command = sub.add_parser(name)
        command.add_argument("work", type=Path)
        command.add_argument("--resume", action="store_true")
    args = p.parse_args()
    if args.command == "freeze-source":
        freeze_source(args)
        return
    import confirmation_audit as audit
    actions = {"prepare": prepare_panel, "fit": fit_panel, "freeze-fits": freeze_fits,
               "native": native_panel, "score-native": score_native,
               "symbolic": lambda a: audit.diagnostic_phase(a, True),
               "audit-targets": lambda a: audit.diagnostic_phase(a, False), "summarize": audit.summarize}
    work = args.work.resolve()
    with work_lock(work):
        if args.command == "verify" or (work / "complete.json").exists():
            work_runtime(work)
            value = audit.verify_final(work)
            print(json.dumps({"verified": True, "qualification": value["qualification"], "no_workers_started": True}))
            return
        actions[args.command](args)


if __name__ == "__main__":
    main()
