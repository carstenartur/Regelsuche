"""Run from the reactor root after Maven test-compile, with JAVA_HOME set to Java 25."""
import argparse
import csv
from itertools import product
import os
from pathlib import Path
import subprocess


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("--replicate", action="store_true", help="use the three fresh canonical-unit replication seeds")
    args = parser.parse_args()
    core = min(os.sched_getaffinity(0))
    os.sched_setaffinity(0, {core})
    classes = [*sorted(Path().glob("*/target/classes")), Path("regelsuche-discovery-sdk/target/test-classes")]
    cp = os.pathsep.join(map(str, classes))
    java = str(Path(os.environ["JAVA_HOME"], "bin", "java")) if "JAVA_HOME" in os.environ else "java"
    args.output.parent.mkdir(exist_ok=True, parents=True)
    with args.output.open("x", encoding="utf-8", newline="") as sink:
        writer = csv.writer(sink, delimiter="\t", lineterminator="\n")
        writer.writerow(("seed", "arm", "changed_units", "task", "acquisition_ns", "fit_ns", "worst_error",
                         "passed", "family", "expression"))
        seeds = (7187, 9113, 12347) if args.replicate else (1733, 5179, 9209)
        for seed, arm, units, task in product(seeds, ("cold", "mixed", "irrelevant"),
                                               ("false", "true"), range(6)):
            key = [str(seed), arm, units, str(task)]
            command = [java, "-XX:ActiveProcessorCount=1", "-XX:-UsePerfData", "-Xmx192m", "-cp", cp,
                       "de.regelsuche.sdk.discovery.ScientificArchiveStudy", *key]
            try:
                worker = subprocess.run(command, timeout=60, capture_output=True, text=True, check=True)
            except subprocess.TimeoutExpired:
                writer.writerow([*key, "", "", "", "false", "timeout", ""])
            else:
                row = worker.stdout.strip().split("\t")
                if len(row) != 10 or row[:4] != key:
                    raise RuntimeError(f"unbound worker row: {row}")
                writer.writerow(row)
            sink.flush()


if __name__ == "__main__":
    main()
