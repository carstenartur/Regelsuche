#!/usr/bin/env python3
"""Compile with Maven/Java 25, run the frozen study twice, and compare complete outputs."""

import argparse
import hashlib
import json
import os
import shutil
import subprocess
from pathlib import Path

from summarize import summarize

ROOT = Path(__file__).resolve().parents[3]
STUDY = "de.regelsuche.math.algorithms.scientific.OneDimensionalOutlierStudyTest"
SOURCE_PATHS = (
    "docs/research/one-dimensional-outliers/PROTOCOL.md",
    "regelsuche-math-algorithms/src/test/java/de/regelsuche/math/algorithms/scientific/OneDimensionalOutlierStudyTest.java",
    "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/RobustEquationFit.java",
    "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/SpectralNoise.java",
    "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/CenteredLeastSquares.java",
    "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/ScientificFormula.java",
)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="New output directory")
    parser.add_argument("--maven", default="mvn")
    parser.add_argument("--maven-local-repository", type=Path)
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    output = args.output.resolve()
    if output.exists():
        parser.error("The output directory must not already exist")
    java = str(Path(os.environ["JAVA_HOME"]) / "bin" / "java") if "JAVA_HOME" in os.environ else "java"
    version = subprocess.run([java, "-version"], capture_output=True, text=True, check=True)
    if 'version "25' not in version.stderr + version.stdout:
        parser.error("Set JAVA_HOME to Java 25 before reproduction")
    output.mkdir(parents=True)
    command = [args.maven, "-B", "-ntp", "-P!product-reactor", "-pl", "regelsuche-math-algorithms", "-am",
               "-Dtest=OneDimensionalOutlierStudyTest,RobustEquationFitTest",
               "-Dsurefire.failIfNoSpecifiedTests=false", "test"]
    if args.offline:
        command.insert(1, "-o")
    if args.maven_local_repository:
        command.insert(1, "-Dmaven.repo.local=" + str(args.maven_local_repository.resolve()))
    with (output / "maven.log").open("w", encoding="utf-8") as log:
        subprocess.run(command, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT, check=True)
    modules = ("regelsuche-core", "regelsuche-egraph", "regelsuche-search", "regelsuche-validation",
               "regelsuche-measurement-core", "regelsuche-math-algorithms")
    classes = [ROOT / module / "target" / "classes" for module in modules]
    classes.append(ROOT / "regelsuche-math-algorithms" / "target" / "test-classes")
    classpath = os.pathsep.join(map(str, classes))
    for run in ("run1", "run2"):
        subprocess.run([java, "-Xmx512m", "-cp", classpath, STUDY, str(output / run)], cwd=ROOT, check=True)
    first = output / "run1" / "results.csv"
    second = output / "run2" / "results.csv"
    if first.read_bytes() != second.read_bytes():
        raise RuntimeError("The two complete result tables differ")
    summary = summarize(first)
    shutil.copyfile(first, output / "results.csv")
    (output / "summary.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n", encoding="utf-8")
    manifest = {
        "base_commit": "d6187057d41058ffcc3994156e245424524ca775",
        "protocol_commit": "b6d89345bb",
        "source_commit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(),
        "java_version": (version.stdout + version.stderr).strip(),
        "sources_sha256": {path: sha(ROOT / path) for path in SOURCE_PATHS},
        "analysis_sha256": {name: sha(Path(__file__).with_name(name)) for name in ("reproduce.py", "summarize.py")},
        "results_sha256": sha(first), "repeated_results_identical": True,
        "datasets": summary["datasets"], "fits_per_run": summary["fits"],
        "maven_log_sha256": sha(output / "maven.log"),
    }
    (output / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"datasets": summary["datasets"], "fits": summary["fits"], "sha256": sha(first)}))


if __name__ == "__main__":
    main()
