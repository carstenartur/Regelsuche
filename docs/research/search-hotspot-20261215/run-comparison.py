#!/usr/bin/env python3
"""Run the frozen native BenchmarkSuite best-first panel in two compiled checkouts."""
import argparse
import json
import os
from pathlib import Path
import statistics
import subprocess
import xml.etree.ElementTree as ET


def classpath(checkout, compiled_probe, m2):
    properties = ET.parse(checkout / "pom.xml").getroot().find("{*}properties")
    versions = {node.tag.rsplit("}", 1)[-1]: node.text for node in properties}
    jars = []
    for artifact, key in [("jackson-core", "jackson.version"),
                          ("jackson-databind", "jackson.version"),
                          ("jackson-annotations", "jackson.annotations.version")]:
        version = versions[key]
        jars.append(m2 / "com/fasterxml/jackson/core" / artifact / version / f"{artifact}-{version}.jar")
    entries = [compiled_probe] + [checkout / module / "target/classes" for module in
                                 ["regelsuche-core", "regelsuche-egraph", "regelsuche-search"]] + jars
    for entry in entries:
        if not entry.exists():
            raise FileNotFoundError(entry)
    return os.pathsep.join(map(str, entries))


def read_run(path):
    rows = [{"kind": line.split(" ", 1)[0], "data": json.loads(line.split(" ", 1)[1])}
            for line in path.read_text().splitlines() if line.startswith(("config ", "sample ", "result "))]
    samples = [row["data"] for row in rows if row["kind"] == "sample"]
    outcome = [row["data"] for row in rows if row["kind"] == "result"][0]
    assert all(sample["sha256"] == outcome["sha256"] for sample in samples)
    return {"rows": rows, "median": {key: statistics.median(sample[key] for sample in samples)
                                     for key in ["wallNanos", "cpuNanos", "allocatedBytes"]}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--before", type=Path, required=True)
    parser.add_argument("--after", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--java-home", type=Path, required=True)
    parser.add_argument("--maven", default="mvn")
    parser.add_argument("--m2", type=Path, default=Path.home() / ".m2/repository")
    parser.add_argument("--skip-build", action="store_true")
    args = parser.parse_args()
    roots = {"before": args.before.resolve(), "after": args.after.resolve()}
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)
    probe = output / "probe-classes"
    probe.mkdir(exist_ok=True)
    env = os.environ.copy()
    env["JAVA_HOME"] = str(args.java_home.resolve())
    env["PATH"] = str(args.java_home.resolve() / "bin") + os.pathsep + env["PATH"]
    env["MAVEN_OPTS"] = "-Xmx512m -XX:ActiveProcessorCount=4"
    # Build both arms before measuring; compilation must never overlap a timed search.
    if not args.skip_build:
        for root in roots.values():
            subprocess.run([args.maven, "-B", "-ntp", "-pl", "regelsuche-search", "-am",
                            "-DskipTests", "compile"], cwd=root, env=env, check=True)
    cp = {arm: classpath(root, probe, args.m2.resolve()) for arm, root in roots.items()}
    sources = Path(__file__).resolve().parent
    subprocess.run([str(args.java_home / "bin/javac"), "-cp", cp["after"], "-d", str(probe),
                    str(sources / "SearchHotspotProfile.java"), str(sources / "SearchJfrSummary.java")], check=True)
    runs = []
    outcomes = {}
    for case in ["search-explosion", "polynomial-product", "rational-product"]:
        for fork, order in enumerate([["before", "after"], ["after", "before"], ["before", "after"]]):
            for arm in order:
                path = output / f"{case}-{fork}-{arm}.jsonl"
                with path.open("w") as stream:
                    subprocess.run([str(args.java_home / "bin/java"), "-Xms128m", "-Xmx512m",
                                    "-XX:ActiveProcessorCount=4", "-cp", cp[arm],
                                    "SearchHotspotProfile", case, "10", "9"], stdout=stream, check=True)
                run = {"workload": case, "arm": arm, "fork": fork, **read_run(path)}
                outcome = next(row["data"] for row in run["rows"] if row["kind"] == "result")
                stable = {key: value for key, value in outcome.items() if key != "replayWallNanos"}
                if case in outcomes and outcomes[case] != stable:
                    raise AssertionError(f"search trace, diagnostics or replay changed: {case}/{arm}/{fork}")
                outcomes[case] = stable
                runs.append(run)
                print(json.dumps({key: value for key, value in run.items() if key != "rows"}), flush=True)
    (output / "comparison.json").write_text(json.dumps({"runs": runs, "outcomes": outcomes}, indent=2) + "\n")


if __name__ == "__main__":
    main()
