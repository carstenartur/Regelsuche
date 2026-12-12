#!/usr/bin/env python3
"""Compile hash-bound archived sources and replay the panel without local Git commits."""

import argparse
import hashlib
import json
import os
import subprocess
import zipfile
from pathlib import Path


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def checked(path, expected):
    if digest(path) != expected:
        raise ValueError(f"SHA-256 mismatch: {path}")


def run(command, output, stem):
    result = subprocess.run(command, text=True, capture_output=True, check=False)
    (output / (stem + ".stdout.txt")).write_text(result.stdout, encoding="utf-8")
    (output / (stem + ".stderr.txt")).write_text(result.stderr, encoding="utf-8")
    if result.returncode:
        raise RuntimeError(f"{stem} failed with {result.returncode}; see {output}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, required=True)
    parser.add_argument("--maven-repository", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    base = Path(__file__).resolve().parent
    bindings = json.loads((base / "source-bindings.json").read_text(encoding="utf-8"))
    dependencies = []
    for dependency in bindings["dependencies"]:
        jar = args.maven_repository / dependency["maven_relative_path"]
        checked(jar, dependency["sha256"])
        dependencies.append(str(jar.resolve()))
    for source in bindings["numeric_sources"]:
        checked(base / source["path"], source["sha256"])
    core = bindings["core_sources"]
    checked(base / core["path"], core["sha256"])
    output = args.output.resolve()
    if output.exists() and any(output.iterdir()):
        raise ValueError("choose an empty output directory; previous runs are never overwritten")
    output.mkdir(parents=True, exist_ok=True)
    source_dir = output / "core-sources"
    source_dir.mkdir()
    with zipfile.ZipFile(base / core["path"]) as archive:
        expected = {entry["path"] for entry in core["files"]}
        if set(archive.namelist()) != expected:
            raise ValueError("unexpected archived core sources")
        for name in archive.namelist():
            if Path(name).is_absolute() or ".." in Path(name).parts:
                raise ValueError("unsafe source archive path")
            target = source_dir / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(archive.read(name))
    for entry in core["files"]:
        checked(source_dir / entry["path"], entry["sha256"])
    core_classes = output / "core-classes"
    model_classes = output / "model-classes"
    core_classes.mkdir()
    model_classes.mkdir()
    javac = args.java_home / "bin" / "javac"
    java = args.java_home / "bin" / "java"
    classpath = os.pathsep.join(dependencies)
    core_entries = [source_dir / "de/regelsuche/ast" / name
                    for name in ("Expr.java", "FunctionExpr.java", "VariableExpr.java")]
    # Compile only the core dependency closure that these expression types require.
    run([str(javac), "--release", "25", "-proc:none", "-sourcepath", str(source_dir),
         "-cp", classpath, "-d", str(core_classes), *map(str, core_entries)], output, "core-javac")
    run([str(javac), "--release", "25", "-proc:none", "-Xlint:all", "-Werror",
         "-cp", os.pathsep.join((str(core_classes), classpath)), "-d", str(model_classes),
         *[str(base / entry["path"]) for entry in bindings["numeric_sources"]]], output, "model-javac")
    run([str(java), "-version"], output, "java-version")
    run([str(java), "-XX:-UsePerfData", "-cp", os.pathsep.join((str(model_classes), str(core_classes), classpath)),
         "de.regelsuche.math.algorithms.scientific.StableDynamicsQualification", str(output / "results")],
        output, "panel")
    actual = digest(output / "results/candidates.csv")
    result = {"local_commit_objects_required": False, "source_hashes_verified": True,
              "core_source_files_verified": len(core["files"]),
              "numeric_sources_verified": len(bindings["numeric_sources"]),
              "candidate_csv_sha256": actual,
              "matches_original_csv": actual == bindings["expected_csv_sha256"]}
    (output / "replay-check.json").write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(result, indent=2))
    if not result["matches_original_csv"]:
        raise RuntimeError("replay differs; preserve the output and investigate before claiming reproduction")


if __name__ == "__main__":
    main()
