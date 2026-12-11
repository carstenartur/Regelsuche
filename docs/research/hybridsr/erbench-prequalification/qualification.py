"""Frozen five-arm public qualification; reuse existing ERBench workers and scorer."""
import argparse
import ast
from concurrent.futures import ProcessPoolExecutor
import csv
import gzip
import hashlib
import importlib.metadata
import json
import math
import os
from pathlib import Path
import queue
import shutil
import struct
import subprocess
import sys
import time
import zipfile

for _name in ("OPENBLAS_NUM_THREADS", "OMP_NUM_THREADS", "MKL_NUM_THREADS"):
    os.environ[_name] = "1"
os.environ["SYMPY_GROUND_TYPES"] = "python"
import numpy as np

ROOT = Path(__file__).resolve().parents[4]
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / "docs/research/adaptive-erbench"))
from study import sha, read_table, write_json, write_table
from run import Worker, FIELDS
import evaluate as adaptive
from prepare import shape, digest, save_matrix, upstream
from external import matrix
from equations import predict

ARMS = ("submitted-joint", "joint", "translated", "forward", "bidirectional")
SEEDS = (2026121101, 2026121102, 2026121103)
SALT = "erbench-prequalification-20261211:"
CURRENT = "de.regelsuche.sdk.discovery.AdaptiveErbenchStudy"
HISTORICAL = "de.regelsuche.sdk.discovery.SubmittedErbenchReplay"
adaptive.ARMS = ARMS


def git(root, *arguments):
    return subprocess.check_output(["git", "-C", str(root), *arguments], text=True).strip()


def verify_source(path):
    frozen = json.loads(Path(path).read_text())
    if frozen["arms"] != list(ARMS) or frozen["seeds"] != list(SEEDS):
        raise ValueError("frozen design changed")
    for filename, expected in frozen["files"].items():
        if sha(filename) != expected:
            raise ValueError("frozen source/runtime changed: " + filename)
    return frozen


def freeze_source(args):
    if git(ROOT, "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("commit all source changes before executable freeze")
    upstream(args.source)
    if git(args.historical, "rev-parse", "HEAD") != "b5b450ace959abe4892fc4694d846d8ddae694df" or git(
            args.historical, "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("historical product source must be unchanged")
    classpaths = {"current": args.classpath.read_text().strip(), "submitted": args.submitted_classpath.read_text().strip()}
    files = {}
    for source_root in (ROOT, args.historical, args.source):
        for name in git(source_root, "ls-files").splitlines():
            item = source_root / name
            if item.is_file() and (name.endswith((".java", ".py", ".xml")) or item == HERE / "PROTOCOL.md"
                                   or source_root == args.source):
                files[str(item.resolve())] = sha(item)
    for cp in classpaths.values():
        for name in cp.split(os.pathsep):
            path = Path(name).resolve()
            if path.is_file():
                files[str(path)] = sha(path)
            elif path.is_dir():
                for item in sorted(path.rglob("*.class")):
                    files[str(item)] = sha(item)
            else:
                raise ValueError("missing classpath entry: " + name)
    packages = {}
    for name in ("numpy", "scipy", "pandas", "scikit-learn", "sympy", "tqdm", "zss", "six"):
        distribution = importlib.metadata.distribution(name)
        packages[name] = distribution.version
        for item in distribution.files or ():
            path = Path(distribution.locate_file(item)).resolve()
            if path.is_file() and (path.suffix == ".py" or ".so" in path.name or path.name in ("METADATA", "RECORD")):
                files[str(path)] = sha(path)
    java = shutil.which("java")
    if java is None:
        raise ValueError("Java must be on PATH")
    files[str(Path(java).resolve())] = sha(java)
    for path in (Path(java).resolve().parents[1] / "lib/modules", Path(java).resolve().parents[1] / "lib/server/libjvm.so"):
        files[str(path)] = sha(path)
    frozen = dict(schema="erbench-prequalification-source/v1", revision=git(ROOT, "rev-parse", "HEAD"),
                  current_product="52fb159bf73cb649e34798516cee9e086c851f1e",
                  submitted_product=git(args.historical, "rev-parse", "HEAD"), upstream=git(args.source, "rev-parse", "HEAD"),
                  arms=list(ARMS), seeds=list(SEEDS), family_count=256, classpaths=classpaths, files=files,
                  python=sys.version, python_packages=packages, fit_concurrency=2, java=subprocess.check_output([java, "-version"],
                  stderr=subprocess.STDOUT, text=True), cpu_count=1, heap_mib=768, process_seconds=45,
                  protocol_sha256=sha(HERE / "PROTOCOL.md"))
    write_json(args.output, frozen)
    print(json.dumps({"source_frozen": str(args.output), "revision": frozen["revision"], "hashed_files": len(files)}))


def prepare_panel(args):
    verify_source(args.source_freeze)
    upstream(args.source)
    from benchmark import generate_problems
    groups = {}
    with (args.source / "train.csv").open() as stream:
        for row in csv.DictReader(stream):
            family = digest("erbench-family-v1:" + shape(ast.parse(row["expression"].replace("^", "**"), mode="eval").body))
            if int(family, 16) % 5 == 0:
                groups.setdefault(family, []).append(row)
    if len(groups) != 1065:
        raise ValueError("frozen holdout family population changed")
    families = sorted(groups, key=lambda key: (digest(SALT + key), key))[:256]
    work = args.work.resolve()
    (work / "panel/train").mkdir(parents=True, exist_ok=False)
    sealed = work / "sealed-scoring"
    sealed.mkdir()
    manifest, generations, segments = {}, [], [[] for _ in range(8)]
    for index, family in enumerate(families):
        row = min(groups[family], key=lambda value: digest(value["task_ID"]))
        for seed in SEEDS:
            key = digest(SALT + row["task_ID"] + "/" + str(seed))[:24]
            segments[index // 32].append(key)
            entry = dict(task=row["task_ID"], family=family, seed=seed, expression=None, train_sha256="",
                         external_sha256="", generation_status="error", generation_diagnostic="")
            try:
                np.random.seed((int(family[:8], 16) + seed) % 2**32)
                specification = dict(expression=row["expression"], support=ast.literal_eval(row["support"]), dtype=row["dtype"])
                problem, = generate_problems([specification], [64], 0., [.5], verbose=False)
                save_matrix(work / "panel/train" / (key + ".bin"), problem["X"], problem["y"])
                save_matrix(sealed / (key + ".bin"), problem["X_eval"], problem["y_eval"])
                entry.update(expression=problem["expression"], train_sha256=sha(work / "panel/train" / (key + ".bin")),
                             external_sha256=sha(sealed / (key + ".bin")), generation_status="ok")
            except Exception as error:
                entry["generation_diagnostic"] = type(error).__name__ + ": " + str(error)
                for partial in (work / "panel/train" / (key + ".bin"), sealed / (key + ".bin")):
                    if partial.exists():
                        retained = work / "failed-generation" / partial.parent.name / partial.name
                        retained.parent.mkdir(parents=True, exist_ok=True)
                        partial.rename(retained)
            manifest[key] = entry
            # The fitting plan excludes family labels, expressions and external information.
            generations.append(dict(id=key, status=entry["generation_status"], diagnostic=entry["generation_diagnostic"]))
    write_json(sealed / "manifest.json", manifest)
    write_json(work / "panel.json", dict(panel="public-familiar-families-fresh-draws", ids=sorted(manifest),
              segments=segments, generation=generations, source_freeze=str(args.source_freeze.resolve()),
              source_freeze_sha256=sha(args.source_freeze)))
    print(json.dumps({"planned": len(manifest), "generated": sum(r["status"] == "ok" for r in generations), "scoring_opened": False}))


def command(frozen, mode, arm, directory):
    historical = arm == "submitted-joint"
    return ["java", "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp", frozen["classpaths"]["submitted" if historical else "current"],
            HISTORICAL if historical else CURRENT, mode, arm, str(directory.resolve())]


def warmup(path):
    with path.open("xb") as stream:
        stream.write(struct.pack(">ii", 64, 2))
        for i in range(64):
            a, b = i / 63, ((17 * i) % 64) / 63
            stream.write(struct.pack(">ddd", a, b, a + b))


def fit_group(job):
    work, frozen, segments, core = job
    os.sched_setaffinity(0, {core})
    for segment, keys in segments:
        fit_segment(work, frozen, segment, keys)


def fit_segment(work, frozen, segment, keys):
    warm = work / f"warmup-{segment}.bin"
    part = work / "fit-segments" / str(segment)
    part.mkdir(parents=True)
    outputs = {}
    try:
        for arm in ARMS:
            stream = (part / (arm + ".tsv")).open("x", newline="")
            writer = csv.DictWriter(stream, fieldnames=FIELDS, delimiter="\t", lineterminator="\n")
            writer.writeheader()
            outputs[arm] = stream, writer
        for arm in ARMS if segment % 2 == 0 else tuple(reversed(ARMS)):
            worker, generation = None, 0
            try:
                for key in sorted(keys):
                    path = work / "panel/train" / (key + ".bin")
                    startup = 0
                    if path.is_file() and worker is None:
                        generation += 1
                        worker = Worker(command(frozen, "fit", arm, work / arm), work / "logs" / f"fit-{arm}-{segment}-{generation}.stderr")
                        initialized = worker.request(warm, 120)
                        if initialized["status"] != "ok":
                            raise RuntimeError("initialization failed: " + str(initialized))
                        startup = time.monotonic() - worker.started
                        for suffix in (f"portfolio/warmup-{segment}.tsv.gz", f"trace/warmup-{segment}.json"):
                            (work / arm / suffix).unlink()
                    start = time.monotonic()
                    exit_code, diagnostic = "", ""
                    if not path.is_file():
                        result = dict(status="generation_error", diagnostic="registered upstream generation failure")
                    else:
                        try:
                            result = worker.request(path, 45)
                        except (queue.Empty, BrokenPipeError, RuntimeError) as error:
                            result = dict(status="timeout" if isinstance(error, queue.Empty) else "error")
                            diagnostic = type(error).__name__ + ": " + str(error)
                            worker.close()
                            exit_code = worker.process.returncode
                            worker = None
                    elapsed = time.monotonic() - start
                    if result["status"] != "ok":
                        for suffix in (f"portfolio/{key}.tsv.gz", f"trace/{key}.json"):
                            partial = work / arm / suffix
                            if partial.exists():
                                retained = work / "failed" / arm / suffix
                                retained.parent.mkdir(parents=True, exist_ok=True)
                                partial.rename(retained)
                        trace = work / arm / "trace" / (key + ".json")
                        trace.parent.mkdir(parents=True, exist_ok=True)
                        write_json(trace, dict(id=key, status=result["status"], diagnostic=diagnostic or result.get("diagnostic", ""),
                                              train_sha256=sha(path) if path.is_file() else "", exit_code=exit_code))
                    row = {field: result.get(field, "") for field in FIELDS}
                    row.update(id=key, train_sha256=sha(path) if path.is_file() else "", solver=arm,
                               startup_seconds=startup, fit_seconds=elapsed, exit_code=exit_code,
                               diagnostic=diagnostic or result.get("diagnostic", ""))
                    outputs[arm][1].writerow(row)
                    outputs[arm][0].flush()
                print(json.dumps(dict(segment=segment, arm=arm, completed=len(keys))), flush=True)
            finally:
                if worker is not None:
                    worker.close()
    finally:
        for stream, _ in outputs.values():
            stream.close()


def fit_panel(args):
    work = args.work.resolve()
    plan = json.loads((work / "panel.json").read_text())
    frozen = verify_source(plan["source_freeze"])
    cpus = sorted(os.sched_getaffinity(0))[:2]
    if len(cpus) != 2:
        raise ValueError("two separate logical CPUs are required by the execution freeze")
    (work / "logs").mkdir(exist_ok=True)
    for arm in ARMS:
        (work / arm).mkdir()
    for segment in range(8):
        warmup(work / f"warmup-{segment}.bin")
    write_json(work / "execution.json", dict(fit_concurrency=2, cores=cpus, cpu_per_fit=1, heap_mib=768))
    jobs = [(work, frozen, [(i, plan["segments"][i]) for i in range(group, 8, 2)], core)
            for group, core in enumerate(cpus)]
    with ProcessPoolExecutor(2) as pool:
        list(pool.map(fit_group, jobs))
    for arm in ARMS:
        rows = [row for segment in range(8) for row in read_table(work / "fit-segments" / str(segment) / (arm + ".tsv"))]
        write_table(work / (arm + ".tsv"), rows)
    for segment in range(8):
        (work / f"warmup-{segment}.bin").unlink()
    verify_source(plan["source_freeze"])


def evidence(work):
    return sorted([work / "panel.json", work / "execution.json", *[work / (arm + ".tsv") for arm in ARMS],
                   *[p for arm in ARMS for p in (work / arm).rglob("*") if p.is_file()],
                   *[p for p in (work / "fit-segments").rglob("*.tsv")],
                   *[p for p in (work / "logs").glob("fit-*.stderr")],
                   *[p for p in (work / "failed-generation").rglob("*") if p.is_file()],
                   *[p for p in (work / "failed").rglob("*") if p.is_file()]])


def freeze_fits(args):
    work = args.work.resolve()
    plan = json.loads((work / "panel.json").read_text())
    verify_source(plan["source_freeze"])
    value = dict(schema="erbench-prequalification-fits/v1", arms=list(ARMS), ids=plan["ids"],
                 source_freeze=plan["source_freeze"], source_freeze_sha256=plan["source_freeze_sha256"],
                 evidence={str(p.relative_to(work)): sha(p) for p in evidence(work)},
                 training={str(p.relative_to(work)): sha(p) for p in sorted((work / "panel/train").glob("*.bin"))},
                 sealed_scoring={str(p.relative_to(work)): sha(p) for p in sorted((work / "sealed-scoring").glob("*"))})
    write_json(work / "frozen.json", value)
    verify(work)
    print(json.dumps({"fits_frozen": len(plan["ids"]) * len(ARMS), "sha256": sha(work / "frozen.json")}))


def verify(work):
    manifest = json.loads((work / "frozen.json").read_text())
    verify_source(manifest["source_freeze"])
    if sha(manifest["source_freeze"]) != manifest["source_freeze_sha256"]:
        raise ValueError("source manifest changed")
    if manifest["arms"] != list(ARMS) or len(manifest["ids"]) != 768:
        raise ValueError("incomplete frozen design")
    if set(manifest["evidence"]) != {str(p.relative_to(work)) for p in evidence(work)}:
        raise ValueError("fit evidence file set changed")
    for group in ("evidence", "training", "sealed_scoring"):
        for name, expected in manifest[group].items():
            if sha(work / name) != expected:
                raise ValueError("frozen artifact changed: " + name)
    fits = {}
    for arm in ARMS:
        rows = read_table(work / (arm + ".tsv"))
        if sorted(row["id"] for row in rows) != manifest["ids"]:
            raise ValueError("missing, extra or duplicate fit")
        fits[arm] = {row["id"]: row for row in rows}
        for key, row in fits[arm].items():
            if row["solver"] != arm or row["train_sha256"] != manifest["training"].get(f"panel/train/{key}.bin", ""):
                raise ValueError("fit identity mismatch")
            if row["status"] == "ok" and any(f"{arm}/{suffix}/{key}.{extension}" not in manifest["evidence"]
                    for suffix, extension in (("portfolio", "tsv.gz"), ("trace", "json"))):
                raise ValueError("successful fit lacks frozen evidence")
    return manifest, fits


def native_panel(args):
    work = args.work.resolve()
    frozen, _ = verify(work)
    source = verify_source(frozen["source_freeze"])
    score = work / "panel/scoring"
    score.mkdir()
    for path in (work / "sealed-scoring").iterdir():
        (score / path.name).hardlink_to(path)
    verify_external(work)
    statuses = {key: dict(id=key, status="ok", arm_status={}, diagnostic={}) for key in frozen["ids"]}
    os.sched_setaffinity(0, {min(os.sched_getaffinity(0))})
    for arm in ARMS:
        worker, generation = None, 0
        try:
            for index, key in enumerate(frozen["ids"]):
                if f"panel/train/{key}.bin" not in frozen["training"]:
                    value = dict(status="generation_error", diagnostic="no generated input")
                else:
                    if worker is None:
                        generation += 1
                        worker = Worker(command(source, "native", arm, work), work / "logs" / f"native-{arm}-{generation}.stderr")
                    try:
                        value = worker.request(key, 120)
                    except (queue.Empty, BrokenPipeError, RuntimeError) as error:
                        value = dict(status="error", diagnostic=type(error).__name__ + ": " + str(error))
                        worker.close()
                        worker = None
                statuses[key]["arm_status"][arm] = value["status"]
                statuses[key]["diagnostic"][arm] = value.get("diagnostic", "")
                if (index + 1) % 96 == 0:
                    print(json.dumps(dict(native=arm, completed=index + 1)), flush=True)
        finally:
            if worker is not None:
                worker.close()
    write_json(work / "native-status.json", statuses)
    verify_external(work)
    verify(work)
    write_json(work / "native-frozen.json", {str(p.relative_to(work)): sha(p) for p in
               [work / "native-status.json", *sorted((work / "native").rglob("*"))] if p.is_file()})
    verify_native(work)


def verify_exact_files(work, expected, paths):
    actual = {str(path.relative_to(work)) for path in paths if path.is_file()}
    if actual != set(expected):
        raise ValueError("frozen consumed file set changed")
    for name, value in expected.items():
        if sha(work / name) != value:
            raise ValueError("frozen consumed artifact changed: " + name)


def verify_external(work):
    frozen = json.loads((work / "frozen.json").read_text())
    expected = {name.replace("sealed-scoring/", "panel/scoring/", 1): value for name, value in frozen["sealed_scoring"].items()}
    verify_exact_files(work, expected, (work / "panel/scoring").rglob("*"))


def verify_native(work):
    expected = json.loads((work / "native-frozen.json").read_text())
    verify_exact_files(work, expected, [work / "native-status.json", *(work / "native").rglob("*")])


def verify_scoring(work):
    expected = json.loads((work / "scoring-frozen.json").read_text())
    verify_exact_files(work, expected, [work / "scores.tsv", work / "availability.tsv", work / "target-replacements.tsv",
                                     *(work / "export-vectors").rglob("*")])


def initialize_score(source):
    adaptive.ARMS = ARMS
    adaptive.initialize(source)


def evaluate_draw(job):
    work, key, entry, fits, native_status = job
    if entry["generation_status"] != "ok":
        rows = [dict(id=key, solver=arm, family=entry["family"], task=entry["task"], seed=entry["seed"],
                fit_status="generation_error", status="generation_error", numerical=0, recovery=0, relation="unconfirmed",
                native_status="unavailable", scaled_rmse=float("inf"), extreme=1, nonfinite=1, fit_seconds=0,
                invalid_points=0, passing_candidates=0, availability=0, ranked=0, java_complexity=0,
                diagnostic=entry["generation_diagnostic"], failure_classes="input_generation_failure") for arm in ARMS]
        candidates = [dict(id=key, arm=arm, family=entry["family"], seed=entry["seed"],
                           passing_ranks="", unavailable_ranks="") for arm in ARMS]
        return rows, candidates, dict(id=key, generation_status="error", training_replacements="", external_replacements="")
    rows, candidates = adaptive.evaluate_draw(job)
    x, y = matrix(work / "panel/scoring" / (key + ".bin"))
    xt, yt = matrix(work / "panel/train" / (key + ".bin"))
    import utils as upstream_utils
    with np.errstate(all="ignore"):
        original_training = np.asarray(upstream_utils.predict(entry["expression"], xt))
        original_external = np.asarray(upstream_utils.predict(entry["expression"], x))
    repairs = dict(id=key, generation_status="ok", training_replacements=int(np.sum(~np.isfinite(original_training))),
                   external_replacements=int(np.sum(~np.isfinite(original_external))), training_rows=len(yt), external_rows=len(y))
    for row in rows:
        row["family"] = entry["family"]
        if row["scaled_rmse"] == "":
            row.update(numerical=0, scaled_rmse=float("inf"), extreme=1, nonfinite=1, invalid_points=len(y))
            row["failure_classes"] += ",missing_prediction_conservative_infinity"
        row["export_native_finite_disagreements"] = ""
        row["export_native_max_scaled_difference"] = ""
        if row["native_status"] != "unavailable" and row.get("expression"):
            try:
                exported = np.broadcast_to(np.asarray(predict(row["expression"], x), dtype=float), y.shape).copy()
                native = adaptive.vector(work / "native" / row["solver"] / (key + ".selected.bin"), len(y))
                scale = max(np.longdouble("1e-12"), np.max(np.abs(yt.astype(np.longdouble) - np.median(yt.astype(np.longdouble)))))
                finite = np.isfinite(native) & np.isfinite(exported)
                row["export_native_finite_disagreements"] = int(np.sum(np.isfinite(native) != np.isfinite(exported)))
                differences = np.abs(native[finite].astype(np.longdouble) - exported[finite].astype(np.longdouble)) / scale
                row["export_native_max_scaled_difference"] = float(np.max(differences)) if len(differences) else ""
                path = work / "export-vectors" / row["solver"] / (key + ".bin")
                path.parent.mkdir(parents=True, exist_ok=True)
                with path.open("xb") as stream:
                    stream.write(struct.pack(">i", len(exported)))
                    stream.write(exported.astype(">f8").tobytes())
            except (ArithmeticError, ValueError, TypeError) as error:
                row["diagnostic"] += " export audit: " + type(error).__name__
    return rows, candidates, repairs


def score_panel(args):
    work = args.work.resolve()
    frozen, fits = verify(work)
    verify_external(work)
    verify_native(work)
    entries = json.loads((work / "panel/scoring/manifest.json").read_text())
    statuses = json.loads((work / "native-status.json").read_text())
    jobs = ((work, key, entries[key], {arm: fits[arm][key] for arm in ARMS}, statuses[key]) for key in frozen["ids"])
    results, candidates, replacements = [], [], []
    # Existing bounded evaluator and symbolic cache are reused without method tuning.
    with ProcessPoolExecutor(args.workers, initializer=initialize_score, initargs=(args.source,)) as pool:
        for index, (rows, availability, repair) in enumerate(pool.map(evaluate_draw, jobs)):
            results.extend(rows)
            candidates.extend(availability)
            replacements.append(repair)
            if (index + 1) % 32 == 0:
                print(json.dumps(dict(scored=index + 1, total=768)), flush=True)
    fields = list(dict.fromkeys(key for row in results for key in row))
    write_table(work / "scores.tsv", [{field: row.get(field, "") for field in fields} for row in results])
    write_table(work / "availability.tsv", candidates)
    fields = list(dict.fromkeys(key for row in replacements for key in row))
    write_table(work / "target-replacements.tsv", [{field: row.get(field, "") for field in fields} for row in replacements])
    verify_external(work)
    verify_native(work)
    verify(work)
    write_json(work / "scoring-frozen.json", {str(p.relative_to(work)): sha(p) for p in
              [work / "scores.tsv", work / "availability.tsv", work / "target-replacements.tsv",
               *sorted((work / "export-vectors").rglob("*"))] if p.is_file()})


def quantile(values, p):
    return sorted(values)[max(0, math.ceil(len(values) * p) - 1)]


def tail_gate(baseline, candidate):
    if math.isinf(baseline):
        return "inconclusive" if math.isinf(candidate) else "pass"
    return "pass" if candidate <= max(1.1 * baseline, baseline + 1e-8) else "fail"


def paired(before, after):
    families = sorted({row["family"] for row in before.values()})
    differences = np.array([np.mean([int(after[key]["numerical"]) - int(before[key]["numerical"])
                                   for key in before if before[key]["family"] == family]) for family in families])
    bootstrap = np.random.default_rng(2026121199).choice(differences, (20000, len(families)), replace=True).mean(axis=1)
    rng = np.random.default_rng(2026121198)
    extreme = 0
    for _ in range(100):
        permuted = (rng.choice((-1, 1), (1000, len(families))) * differences).mean(axis=1)
        extreme += int(np.sum(np.abs(permuted) >= abs(differences.mean()) - 1e-15))
    baseline = sum(int(row["numerical"]) for row in before.values()) / len(before)
    gain = float(differences.mean())
    lower, upper = [float(value) for value in np.quantile(bootstrap, (.025, .975))]
    return dict(families=len(families), draws=len(before), absolute_gain=gain,
                relative_gain=gain / baseline if baseline else (float("inf") if gain > 0 else 0),
                cluster_ci95=[lower, upper], cluster_sign_permutation_p=(extreme + 1) / 100001,
                gained_draws=sum(int(after[key]["numerical"]) > int(before[key]["numerical"]) for key in before),
                lost_draws=sum(int(after[key]["numerical"]) < int(before[key]["numerical"]) for key in before),
                practical_gain_pass=bool(gain >= .05 and baseline > 0 and gain / baseline >= .20 and lower > 0))


def summarize(args):
    work = args.work.resolve()
    verify(work)
    verify_external(work)
    verify_native(work)
    verify_scoring(work)
    rows = read_table(work / "scores.tsv")
    by_arm = {arm: {row["id"]: row for row in rows if row["solver"] == arm} for arm in ARMS}
    if any(len(indexed) != 768 or len({r["family"] for r in indexed.values()}) != 256 for indexed in by_arm.values()):
        raise ValueError("incomplete scored family panel")
    summary = dict(schema="erbench-prequalification-summary/v1", families=256, draws=768, arms={}, comparisons={})
    for arm, indexed in by_arm.items():
        group = list(indexed.values())
        errors = [float(row["scaled_rmse"]) for row in group]
        fit = [float(row["fit_seconds"]) for row in group]
        work_counts = dict(optional_candidates=0, fitting_nodes=0, generation_units=0, validation_predictions=0,
                           proposals=0, refits=0, stage_evaluations=0, ranked_candidates=0)
        for key in indexed:
            trace = json.loads((work / arm / "trace" / (key + ".json")).read_text())
            optional = trace.get("optional_work") or {}
            work_counts["optional_candidates"] += optional.get("candidates", 0)
            work_counts["fitting_nodes"] += optional.get("fittingEvaluations", 0)
            work_counts["generation_units"] += optional.get("generationEvaluations", 0)
            for stage in trace.get("stages", []):
                work_counts["validation_predictions"] += stage.get("validationPredictions", 0)
                diagnostic = stage.get("diagnostics", {})
                work_counts["proposals"] += diagnostic.get("proposed", 0)
                work_counts["refits"] += diagnostic.get("refits", 0)
                work_counts["stage_evaluations"] += diagnostic.get("evaluations", 0)
            work_counts["ranked_candidates"] += int(indexed[key]["ranked"])
        summary["arms"][arm] = dict(numerical=sum(int(r["numerical"]) for r in group), recovery=sum(int(r["recovery"] or 0) for r in group),
                identity=sum(r["relation"] == "identity" for r in group), availability=sum(int(r["availability"]) for r in group),
                failures=sum(r["fit_status"] != "ok" or r["native_status"] == "unavailable" for r in group),
                process_failures=sum(r["fit_status"] in ("error", "timeout") for r in group),
                timeouts=sum(r["fit_status"] == "timeout" for r in group), nonfinite=sum(int(r["nonfinite"]) for r in group),
                extreme=sum(int(r["extreme"]) for r in group), errors={name: quantile(errors, p) for name, p in (("median", .5), ("p95", .95), ("p99", .99), ("max", 1))},
                fit_seconds={name: quantile(fit, p) for name, p in (("median", .5), ("p95", .95), ("max", 1))},
                fit_seconds_total=sum(fit), work=work_counts if arm != "submitted-joint" else dict(available=False, ranked_candidates=work_counts["ranked_candidates"]),
                complexity_median=quantile([int(r["java_complexity"]) for r in group], .5),
                symbolic_timeouts=sum("TimeoutError" in r["diagnostic"] for r in group),
                export_native_recovery_disagreements=sum(r.get("export_extrapolation", "") != r["numerical"] for r in group if r.get("export_extrapolation", "") != ""))
    for baseline, candidate in (("submitted-joint", "bidirectional"), ("translated", "bidirectional"),
                                ("forward", "bidirectional"), ("submitted-joint", "translated"), ("submitted-joint", "joint")):
        result = paired(by_arm[baseline], by_arm[candidate])
        b, c = summary["arms"][baseline], summary["arms"][candidate]
        result["risk_gates"] = {key: "pass" if (c[key] - b[key]) / 768 <= .005 else "fail" for key in ("process_failures", "nonfinite", "extreme")}
        result["risk_gates"].update({p: tail_gate(b["errors"][p], c["errors"][p]) for p in ("p95", "p99")})
        result["introduced_extreme_ids"] = [key for key in by_arm[baseline] if int(by_arm[candidate][key]["extreme"]) and not int(by_arm[baseline][key]["extreme"])]
        result["gate_pass"] = result["practical_gain_pass"] and all(value == "pass" for value in result["risk_gates"].values())
        summary["comparisons"][candidate + "_vs_" + baseline] = result
    summary["numerical_prequalification_pass"] = all(summary["comparisons"]["bidirectional_vs_" + b]["gate_pass"] for b in ("submitted-joint", "translated"))
    summary["entry_authorized"] = False
    write_json(work / "summary.json", adaptive.finite_json(summary))
    print(json.dumps(adaptive.finite_json(summary), indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    subs = parser.add_subparsers(dest="action", required=True)
    freeze = subs.add_parser("freeze-source")
    for name in ("source", "historical", "classpath", "submitted-classpath", "output"):
        freeze.add_argument("--" + name, type=Path, required=True)
    prepare = subs.add_parser("prepare")
    prepare.add_argument("work", type=Path)
    prepare.add_argument("--source", type=Path, required=True)
    prepare.add_argument("--source-freeze", type=Path, required=True)
    for action in ("fit", "freeze-fits", "native", "score", "summarize"):
        sub = subs.add_parser(action)
        sub.add_argument("work", type=Path)
        if action == "score":
            sub.add_argument("--source", type=Path, required=True)
            sub.add_argument("--workers", type=int, default=2)
    args = parser.parse_args()
    {"freeze-source": freeze_source, "prepare": prepare_panel, "fit": fit_panel, "freeze-fits": freeze_fits,
     "native": native_panel, "score": score_panel, "summarize": summarize}[args.action](args)


if __name__ == "__main__":
    main()
