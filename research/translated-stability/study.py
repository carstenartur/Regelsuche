#!/usr/bin/env python3
"""Frozen, target-separated 2x2 stability diagnostic; uses only the Python standard library."""

import argparse
import concurrent.futures
import csv
import datetime
import gzip
import hashlib
import json
import math
import os
from pathlib import Path
import random
import selectors
import statistics
import struct
import subprocess
import time

HERE = Path(__file__).resolve().parent
ARMS = ("translated", "translated-stable", "underflow", "underflow-stable")
LOST = {"bc57a709763e8fe3fee99123", "bcefe9bca08eb723d801fef4", "e1b60fdd6edc0e8ac4f9ec6c"}
PREFIX = "stable-formulas-diagnostic-20261212:"
ORIGINAL_SOURCE = "d6187057d41058ffcc3994156e245424524ca775"
MAIN_SOURCE = "dad307a37ccc36ccc7e904ea98b4241779931c9e"


def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def load(path):
    return json.loads(Path(path).read_text())


def dump(path, value):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("x") as output:
        json.dump(value, output, indent=2, allow_nan=False)
        output.write("\n")


def digest_path(path):
    path = Path(path)
    if path.is_file():
        return {"sha256": sha(path), "files": 1}
    if not path.is_dir():
        raise FileNotFoundError(path)
    files = sorted(p for p in path.rglob("*") if p.is_file())
    h = hashlib.sha256()
    for file in files:
        h.update(str(file.relative_to(path)).encode() + b"\0" + bytes.fromhex(sha(file)))
    return {"sha256": h.hexdigest(), "files": len(files)}


def matrix(path):
    raw = Path(path).read_bytes()
    n, d = struct.unpack_from(">ii", raw)
    if len(raw) != 8 + 8*n*(d+1):
        raise ValueError(f"bad matrix {path}")
    x, y = [], []
    for row in struct.iter_unpack(">" + "d"*(d+1), raw[8:]):
        x.append(list(row[:-1]))
        y.append(row[-1])
    return x, y


def write_matrix(path, x, y=None):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("xb") as output:
        output.write(struct.pack(">ii", len(x), len(x[0])))
        for i, row in enumerate(x):
            values = list(row) + ([] if y is None else [y[i]])
            output.write(struct.pack(">"+"d"*len(values), *values))


def constructed(family, seed, external):
    rng = random.Random(seed + (100000 if external else 0))
    x, y = [], []
    for _ in range(192 if external else 128):
        if family == "log-product":
            u = rng.uniform(0.23, 2.4)
            v = rng.uniform(760, 1200) if external else rng.uniform(2, 50)
            v *= 1 if rng.random() < 0.5 else -1
            row, target = [u, v], (v + math.log(math.sin(u)))/v
        elif family == "root-ratio":
            u = math.exp(rng.uniform(0.2, 2))
            if external:
                interval = (-200, -160) if rng.random() < 0.5 else (160, 200)
                v = 10**rng.uniform(*interval)
            else:
                v = rng.uniform(0.5, 4)
            v *= 1 if rng.random() < 0.5 else -1
            row, target = [u, v], math.sqrt(math.log(u))/abs(v)
        elif family == "affine-control":
            u = rng.uniform(-8, 8) if external else rng.uniform(-3, 3)
            row, target = [u], -1.375*u+2.25
        elif family == "noise-control":
            row, target = [rng.uniform(-2, 2), rng.uniform(-2, 2)], rng.uniform(-1, 1)
        else:
            raise ValueError(family)
        x.append(row)
        y.append(target)
    return x, y


def prepare(args):
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=False)
    original = args.original.resolve()
    runtime = load(args.runtime_freeze)["payload"]
    cp = [p for p in runtime["classpaths"]["translated"].split(os.pathsep) if "/target/test-classes" not in p]
    marker = "/candidate/"
    # Isolate the intervention even when current main contains unrelated changes in other modules.
    underflow_cp = [str(args.underflow.resolve()/p.split(marker, 1)[1])
                    if marker in p and "/regelsuche-math-algorithms/target/classes" in p else p for p in cp]
    for p in cp + underflow_cp:
        if not Path(p).exists():
            raise FileNotFoundError(p)
    java = str(args.java_home.resolve()/"bin/java")
    javac = str(args.java_home.resolve()/"bin/javac")
    classes = out/"driver-classes"
    classes.mkdir()
    sources = [HERE/"StableSelectionStudy.java", HERE/"StableMechanismStudy.java"]
    command = [javac, "-Xlint:all", "-Werror", "-cp", os.pathsep.join(cp), "-d", str(classes), *map(str, sources)]
    compiled = subprocess.run(command, capture_output=True, text=True, timeout=60)
    (out/"javac.log").write_text(compiled.stdout+compiled.stderr)
    if compiled.returncode:
        raise RuntimeError(f"driver compilation failed: {compiled.stderr}")
    with (original/"native-results.tsv").open() as source:
        previous = {r["id"]: r for r in csv.DictReader(source, delimiter="\t") if r["solver"] == "translated"}
    mandatory = {i for i, r in previous.items() if r["extreme"] == "1"} | LOST
    key = lambda i: (hashlib.sha256((PREFIX+i).encode()).hexdigest(), i)
    positives = sorted((i for i, r in previous.items() if i not in mandatory and r["numerical"] == "1"), key=key)[:27]
    failures = sorted((i for i, r in previous.items() if i not in mandatory and r["numerical"] == "0" and r["extreme"] == "0"), key=key)[:27]
    assert len(previous) == 768 and len(mandatory) == 42 and len(positives) == len(failures) == 27
    panel = []
    for case_id in sorted(mandatory | set(positives) | set(failures)):
        old = previous[case_id]
        training = original/"panel/train"/(case_id+".bin")
        external = original/"sealed-scoring"/(case_id+".bin")
        x, _ = matrix(external)
        probe = out/"probes"/(case_id+".bin")
        write_matrix(probe, x)
        with gzip.open(original/"translated/portfolio"/(case_id+".tsv.gz"), "rt") as archive:
            selected = [r for r in csv.DictReader(archive, delimiter="\t") if r["selected"] == "1"]
        assert len(selected) == 1
        reason = "extreme-or-lost" if case_id in mandatory else "success-control" if case_id in positives else "failure-control"
        panel.append({"id": case_id, "stratum": "development", "reason": reason,
                      "task": old["task"], "family": old["family"], "seed": int(old["seed"]),
                      "training": str(training), "external": str(external), "probes": str(probe),
                      "original": old, "original_selected": selected[0]})
    for family in ("log-product", "root-ratio", "affine-control", "noise-control"):
        for seed in (2026121211, 2026121212, 2026121213):
            case_id = hashlib.sha256(f"constructed:{family}:{seed}".encode()).hexdigest()[:24]
            training = out/"constructed/train"/(case_id+".bin")
            external = out/"constructed/scoring"/(case_id+".bin")
            probe = out/"probes"/(case_id+".bin")
            write_matrix(training, *constructed(family, seed, False))
            x, y = constructed(family, seed, True)
            write_matrix(external, x, y)
            write_matrix(probe, x)
            panel.append({"id": case_id, "stratum": "constructed", "reason": family,
                          "task": family, "family": family, "seed": seed,
                          "training": str(training), "external": str(external), "probes": str(probe)})
    for row in panel:
        row["hashes"] = {key: sha(row[key]) for key in ("training", "external", "probes")}
    dump(out/"panel.json", panel)
    version = subprocess.run([java, "-version"], capture_output=True, text=True, check=True).stderr
    source_changes = []
    original_root = Path(next(p for p in cp if marker in p and p.endswith("/target/classes"))).parents[2]
    source_modules = ["regelsuche-math-algorithms"]
    for module in source_modules:
        for source in sorted((original_root/module/"src/main/java").rglob("*.java")):
            rel = source.relative_to(original_root)
            revised = args.underflow.resolve()/rel
            if not revised.exists() or sha(source) != sha(revised):
                source_changes.append({"path": str(rel), "original_sha256": sha(source), "underflow_sha256": sha(revised) if revised.exists() else None})
    bindings = {"original": {p: digest_path(p) for p in cp},
                "underflow": {p: digest_path(p) for p in underflow_cp}}
    freeze = {"schema": "translated-stability-2x2-v1", "frozen_at": now(), "models_fitted": 0,
              "original_product_commit": ORIGINAL_SOURCE, "main_commit": MAIN_SOURCE,
              "original_runtime_freeze_sha256": sha(args.runtime_freeze),
              "original_native_results_sha256": sha(original/"native-results.tsv"),
              "protocol_sha256": sha(HERE/"PROTOCOL.md"),
              "source_hashes": {p.name: sha(p) for p in [*sources, HERE/"study.py"]},
              "driver_classes": digest_path(classes), "driver_classes_path": str(classes),
              "underflow_source_changes": source_changes, "classpath_bindings": bindings,
              "classpaths": {"original": os.pathsep.join(cp), "underflow": os.pathsep.join(underflow_cp)},
              "java": java, "java_version": version, "panel_sha256": sha(out/"panel.json"),
              "cases": {"development": 96, "constructed": 12}, "arms": list(ARMS),
              "timeout_seconds": {"startup": 30, "fit_and_freeze": 45, "prediction": 30},
              "maximum_parallel_cases": 2, "heap": "768m", "processors_per_worker": 1}
    dump(out/"freeze.json", freeze)
    print(json.dumps({"status": "frozen", "path": str(out), "sha256": sha(out/"freeze.json"), "cases": len(panel), "source_changes": source_changes}), flush=True)


def expect(process, token, timeout, log):
    deadline = time.monotonic()+timeout
    with selectors.DefaultSelector() as selector:
        selector.register(process.stdout, selectors.EVENT_READ)
        while time.monotonic() < deadline:
            if not selector.select(max(0, deadline-time.monotonic())):
                break
            line = process.stdout.readline()
            if not line:
                raise RuntimeError(f"worker exited {process.poll()} before {token}")
            log.append(line.rstrip())
            if line.rstrip() == "STABILITY\t"+token:
                return
    raise TimeoutError(token)


def verify_freeze(out):
    freeze = load(out/"freeze.json")
    if sha(HERE/"PROTOCOL.md") != freeze["protocol_sha256"]:
        raise RuntimeError("protocol changed after freeze")
    for name, expected in freeze["source_hashes"].items():
        if sha(HERE/name) != expected:
            raise RuntimeError(f"driver changed after freeze: {name}")
    if sha(out/"panel.json") != freeze["panel_sha256"]:
        raise RuntimeError("panel changed after freeze")
    for bindings in freeze["classpath_bindings"].values():
        for path, expected in bindings.items():
            if digest_path(path) != expected:
                raise RuntimeError(f"classpath changed after freeze: {path}")
    if digest_path(freeze["driver_classes_path"]) != freeze["driver_classes"]:
        raise RuntimeError("compiled driver changed after freeze")
    return freeze


def run_arm(out, freeze, row, arm):
    folder = out/"runs"/arm/row["id"]
    if folder.exists():
        if (folder/"status.json").exists():
            return load(folder/"status.json")
        raise RuntimeError(f"partial attempt must remain a failure, refusing retry: {folder}")
    folder.mkdir(parents=True)
    runtime = "underflow" if arm.startswith("underflow") else "original"
    cp = freeze["driver_classes_path"] + os.pathsep + freeze["classpaths"][runtime]
    command = [freeze["java"], "-Xmx768m", "-XX:ActiveProcessorCount=1", "-cp", cp,
               "de.regelsuche.sdk.discovery.StableSelectionStudy", arm, row["training"], str(folder)]
    result = {"id": row["id"], "arm": arm, "started_at": now(), "status": "error"}
    log, process = [], None
    start = time.monotonic()
    with (folder/"stderr.log").open("x") as errors:
        try:
            process = subprocess.Popen(command, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                       stderr=errors, text=True, bufsize=1)
            expect(process, "READY", 30, log)
            result["startup_seconds"] = time.monotonic()-start
            process.stdin.write("FIT\n")
            process.stdin.flush()
            fitting = time.monotonic()
            expect(process, "FIT_FROZEN", 45, log)
            result["fit_and_freeze_wall_seconds"] = time.monotonic()-fitting
            result["selection_frozen_at"] = now()
            result["selection_sha256"] = sha(folder/"selection.json")
            # Only input columns are provided, after model selection has been frozen.
            process.stdin.write(row["probes"]+"\n")
            process.stdin.flush()
            expect(process, "PREDICTED", 30, log)
            process.stdin.close()
            result["exit_code"] = process.wait(timeout=10)
            result["status"] = "ok" if result["exit_code"] == 0 else "error"
        except (RuntimeError, TimeoutError, subprocess.TimeoutExpired, BrokenPipeError) as error:
            result["status"] = "timeout" if isinstance(error, (TimeoutError, subprocess.TimeoutExpired)) else "error"
            result["diagnostic"] = str(error)
        finally:
            if process is not None and process.poll() is None:
                process.kill()
                process.wait(timeout=10)
    result["elapsed_seconds"] = time.monotonic()-start
    result["ended_at"] = now()
    (folder/"stdout.log").write_text("\n".join(log)+"\n")
    dump(folder/"status.json", result)
    return result


def run(args):
    out = args.out.resolve()
    freeze = verify_freeze(out)
    panel = load(out/"panel.json")
    arms = tuple(args.arms.split(","))
    if not set(arms) <= set(ARMS) or args.workers not in (1, 2):
        raise ValueError("unknown arm or excessive workers")
    for row in panel:
        for key, expected in row["hashes"].items():
            if sha(row[key]) != expected:
                raise RuntimeError(f"changed {key} {row['id']}")
    def case(index_row):
        index, row = index_row
        order = arms if index % 2 == 0 else tuple(reversed(arms))
        results = [run_arm(out, freeze, row, arm) for arm in order]
        print(json.dumps({"finished_case": index+1, "id": row["id"], "states": {r["arm"]: r["status"] for r in results}}), flush=True)
        return results
    with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as executor:
        list(executor.map(case, enumerate(panel)))
    dump(out/("complete-"+"_".join(arms)+".json"), {"finished_at": now(), "arms": arms, "cases": len(panel)})


def scale(observations):
    ordered = sorted(observations)
    median = ordered[(len(ordered)-1)//2]*0.5+ordered[len(ordered)//2]*0.5
    magnitude = max(1e-12, max(abs(value-median) for value in observations))
    if math.isfinite(magnitude):
        return magnitude, False
    return max(5e-13, max(abs(value*0.5-median*0.5) for value in observations)), True


def metrics(values, targets, training_y):
    magnitude, half = scale(training_y)
    strict, nonfinite, error_scale, sum_squares = True, 0, 0.0, 1.0
    for value, target in zip(values, targets, strict=True):
        if not math.isfinite(value):
            strict = False
            nonfinite += 1
            continue
        difference = value-target
        strict &= abs(difference) <= 1e-8 + 1e-6*abs(target)
        if half:
            residual = abs((difference/magnitude)*0.5 if math.isfinite(difference) else (value*0.5-target*0.5)/magnitude)
        else:
            residual = abs(difference/magnitude if math.isfinite(difference) else value/magnitude-target/magnitude)
        if residual != 0:
            if error_scale < residual:
                sum_squares = 1 + sum_squares*(error_scale/residual)**2
                error_scale = residual
            else:
                sum_squares += (residual/error_scale)**2
    rmse = error_scale*math.sqrt(sum_squares/len(values)) if nonfinite == 0 else math.inf
    if not math.isfinite(rmse):
        rmse = math.inf
    return {"numerical": int(strict), "nonfinite": int(nonfinite > 0), "nonfinite_points": nonfinite,
            "extreme": int(not math.isfinite(rmse) or rmse > 1e6),
            "scaled_rmse": rmse if math.isfinite(rmse) else "Infinity", "external_rows": len(targets)}


def mechanisms(args):
    out = args.out.resolve()
    freeze = verify_freeze(out)
    for runtime in ("original", "underflow"):
        destination = out/("mechanisms-"+runtime+".json")
        cp = freeze["driver_classes_path"]+os.pathsep+freeze["classpaths"][runtime]
        command = [freeze["java"], "-Xmx768m", "-XX:ActiveProcessorCount=1", "-cp", cp,
                   "de.regelsuche.math.algorithms.scientific.StableMechanismStudy", str(destination)]
        result = subprocess.run(command, capture_output=True, text=True, timeout=45)
        (out/("mechanisms-"+runtime+".log")).write_text(result.stdout+result.stderr)
        if result.returncode:
            raise RuntimeError(result.stderr)
        print(result.stdout.strip(), flush=True)


def score(args):
    out = args.out.resolve()
    freeze = verify_freeze(out)
    panel = load(out/"panel.json")
    # Refuse to reveal target-scored results until every prespecified SDK attempt has ended.
    if any(not (out/"runs"/arm/row["id"]/"status.json").exists() for row in panel for arm in ARMS):
        raise RuntimeError("all four arms must finish before target scoring")
    scores = []
    for row in panel:
        _, training_y = matrix(row["training"])
        _, target = matrix(row["external"])
        for arm in ARMS:
            folder = out/"runs"/arm/row["id"]
            status = load(folder/"status.json")
            selected = None
            selection = load(folder/"selection.json") if (folder/"selection.json").exists() else {}
            predictions = []
            if status["status"] == "ok":
                with gzip.open(folder/"predictions.json.gz", "rt") as source:
                    predictions = json.load(source)
                selected = next((p for p in predictions if p["selected"]), None)
            values = list(map(float, selected["values"])) if selected else [math.nan]*len(target)
            chosen = selection.get("selected") or {}
            scored = {"id": row["id"], "stratum": row["stratum"], "reason": row["reason"],
                      "task": row["task"], "seed": row["seed"], "arm": arm,
                      "fit_status": status["status"], "family": chosen.get("family", ""),
                      "expression": chosen.get("expression", ""), "ranked": selection.get("ranked", 0),
                      "stable_ranked": selection.get("stable_ranked", 0),
                      "selected_stable": int(chosen.get("family", "").startswith("stable_")),
                      "fit_seconds": selection.get("fit_nanos", 0)/1e9,
                      "fit_and_freeze_seconds": status.get("fit_and_freeze_wall_seconds", ""),
                      **metrics(values, target, training_y)}
            scored["passing_stable_candidates"] = sum(metrics(list(map(float, p["values"])), target, training_y)["numerical"]
                                                       for p in predictions if p["family"].startswith("stable_"))
            if row["stratum"] == "development" and arm == "translated":
                old = row["original_selected"]
                scored["baseline_expression_matches"] = int(chosen.get("expression") == old["expression"])
                scored["baseline_training_fingerprint_matches"] = int(chosen.get("training_prediction_sha256") == old["train_prediction_sha256"])
                scored["baseline_endpoints_match"] = int(all(int(row["original"][key]) == scored[key] for key in ("numerical", "nonfinite", "extreme")))
            else:
                scored.update(baseline_expression_matches="", baseline_training_fingerprint_matches="", baseline_endpoints_match="")
            scores.append(scored)
    with (out/"scores.tsv").open("x") as target_file:
        writer = csv.DictWriter(target_file, fieldnames=list(scores[0]), delimiter="\t")
        writer.writeheader()
        writer.writerows(scores)
    summary = {"scored_at": now(), "freeze_sha256": sha(out/"freeze.json"), "scores_sha256": sha(out/"scores.tsv"),
               "groups": {}, "comparisons": {}, "mechanisms": {}}
    for stratum in ("development", "constructed"):
        summary["groups"][stratum] = {}
        for arm in ARMS:
            selected = [r for r in scores if r["stratum"] == stratum and r["arm"] == arm]
            summary["groups"][stratum][arm] = {"cases": len(selected), **{key: sum(r[key] for r in selected)
                for key in ("numerical", "nonfinite", "nonfinite_points", "extreme", "selected_stable")},
                "cases_with_stable_candidates": sum(r["stable_ranked"] > 0 for r in selected),
                "cases_with_passing_stable_candidates": sum(r["passing_stable_candidates"] > 0 for r in selected),
                "fit_failures": sum(r["fit_status"] != "ok" for r in selected),
                "median_fit_seconds": statistics.median(r["fit_seconds"] for r in selected),
                "maximum_fit_seconds": max(r["fit_seconds"] for r in selected)}
        pairs = [("translated", "translated-stable"), ("translated", "underflow"),
                 ("translated", "underflow-stable"), ("underflow", "underflow-stable")]
        summary["comparisons"][stratum] = {}
        for before, after in pairs:
            left = {r["id"]: r for r in scores if r["stratum"] == stratum and r["arm"] == before}
            right = {r["id"]: r for r in scores if r["stratum"] == stratum and r["arm"] == after}
            comparison = {"changed_expressions": [i for i in left if left[i]["expression"] != right[i]["expression"]]}
            for key in ("numerical", "nonfinite", "extreme"):
                comparison[key+"_0_to_1"] = [i for i in left if left[i][key] == 0 and right[i][key] == 1]
                comparison[key+"_1_to_0"] = [i for i in left if left[i][key] == 1 and right[i][key] == 0]
            summary["comparisons"][stratum][before+" -> "+after] = comparison
    baseline = [r for r in scores if r["stratum"] == "development" and r["arm"] == "translated"]
    summary["baseline_concordance"] = {key: sum(r[key] for r in baseline) for key in
                                       ("baseline_expression_matches", "baseline_training_fingerprint_matches", "baseline_endpoints_match")}
    for runtime in ("original", "underflow"):
        rows = load(out/("mechanisms-"+runtime+".json"))
        positives = [r for r in rows if r["kind"] == "rewrite"]
        negatives = [r for r in rows if r["kind"] == "rejection"]
        domain = [p for r in positives for p in r["domain_points"]]
        summary["mechanisms"][runtime] = {"rewrite_cases": len(positives), "admitted": sum(r["proposal_count"] == 1 for r in positives),
            "external_points": sum(r["external_points"] for r in positives),
            **{key: sum(r[key] for r in positives) for key in ("raw_nonfinite", "revised_nonfinite", "raw_failures", "revised_failures", "raw_zero_at_nonzero_target")},
            "domain_points": len(domain), "domain_preserved": sum(p["preserved"] for p in domain),
            "rejection_controls": len(negatives), "rejected": sum(r["rejected"] for r in negatives)}
    dump(out/"summary.json", summary)
    print(json.dumps(summary, indent=2), flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    prepare_parser = commands.add_parser("prepare")
    prepare_parser.add_argument("--original", type=Path, required=True)
    prepare_parser.add_argument("--runtime-freeze", type=Path, required=True)
    prepare_parser.add_argument("--java-home", type=Path, required=True)
    prepare_parser.add_argument("--underflow", type=Path, required=True)
    for command in (prepare_parser, commands.add_parser("run"), commands.add_parser("mechanisms"), commands.add_parser("score")):
        command.add_argument("--out", type=Path, required=True)
    run_parser = commands.choices["run"]
    run_parser.add_argument("--arms", default=",".join(ARMS))
    run_parser.add_argument("--workers", type=int, default=2)
    args = parser.parse_args()
    {"prepare": prepare, "run": run, "mechanisms": mechanisms, "score": score}[args.command](args)


if __name__ == "__main__":
    main()
