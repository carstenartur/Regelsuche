#!/usr/bin/env python3
"""Bind the fixed compatibility fixture to exact private baseline/candidate runtimes."""
import argparse
import csv
import gzip
import hashlib
import json
import pathlib
import subprocess
import time

parser = argparse.ArgumentParser()
parser.add_argument("--baseline", type=pathlib.Path, required=True)
parser.add_argument("--candidate", type=pathlib.Path, required=True)
parser.add_argument("--maven-cache", type=pathlib.Path, required=True)
parser.add_argument("--java", type=pathlib.Path, required=True)
parser.add_argument("--output", type=pathlib.Path, required=True)
args = parser.parse_args()
args.output.mkdir(parents=True, exist_ok=True)
modules = ["regelsuche-core", "regelsuche-egraph", "regelsuche-search",
           "regelsuche-validation", "regelsuche-measurement-core", "regelsuche-math-algorithms"]
runner = "de.regelsuche.math.algorithms.scientific.NativeEvaluationCompatibilityReplay"
test_root = args.candidate / "regelsuche-math-algorithms/target/test-classes"
jars = sorted(args.maven_cache.rglob("*.jar"))
roots = {
    "baseline": [args.baseline / "classes" / module for module in modules],
    "modified": [args.candidate / module / "target/classes" for module in modules],
}
commands = {label: [str(args.java), "-Xmx384m", "-cp",
                   ":".join(map(str, paths + [test_root] + jars)), runner,
                   str(args.output / (label + ".tsv"))]
            for label, paths in roots.items()}


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def snapshot():
    files = set(jars)
    for paths in roots.values():
        for root in paths:
            files.update(root.rglob("*.class"))
    files.update(test_root.rglob("NativeEvaluationCompatibilityReplay*.class"))
    files.update((args.candidate / "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific").glob("*.java"))
    files.add(args.candidate / "regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/NativeEvaluationCompatibilityReplay.java")
    return {str(path): sha(path) for path in sorted(files)}


before = snapshot()
manifest = {
    "baseline_source_commit": "550638e90fbdce0d9941daf85332e9242ff55505",
    "baseline_reconstruction_manifest_sha256": sha(args.baseline / "reconstructed-manifest.json"),
    "candidate_base_commit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=args.candidate, text=True).strip(),
    "candidate_source_binding": "Final working source bytes are hashed below; the containing Git commit records this patch.",
    "java_version": subprocess.check_output([str(args.java), "-version"], stderr=subprocess.STDOUT, text=True),
    "commands": commands,
    "before_files": before,
}
for label, command in commands.items():
    start = time.monotonic()
    with (args.output / (label + ".log")).open("w") as log:
        subprocess.run(command, stdout=log, stderr=subprocess.STDOUT, check=True)
    print(label + " captured", flush=True)
    manifest[label + "_elapsed_seconds"] = time.monotonic() - start
after = snapshot()
manifest["runtime_and_sources_unchanged_during_capture"] = before == after
assert before == after, "Runtime or source bytes changed during capture"
baseline = (args.output / "baseline.tsv").read_bytes()
modified = (args.output / "modified.tsv").read_bytes()
assert baseline == modified, "Compatibility capture differs"
rows = list(csv.DictReader(baseline.decode().splitlines(), delimiter="\t"))
summary = {"captures": len(rows), **{
    key: sum(int(row[column]) for row in rows) for key, column in [
        ("models", "models"), ("portable_seed_occurrences", "portable_seeds"),
        ("predictions", "predictions"), ("nonfinite", "nonfinite")]},
    "sha256": hashlib.sha256(baseline).hexdigest(), "identical": True,
    "numeric_comparison": "Double.doubleToLongBits: finite values, infinities and signed zeros exact; NaNs canonicalized",
    "runtime_and_sources_unchanged_during_capture": True}
(args.output / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
(args.output / "runtime-binding.json.gz").write_bytes(gzip.compress((json.dumps(manifest, indent=2) + "\n").encode(), mtime=0))
print(json.dumps(summary), flush=True)
