"""Measure five alternating fork pairs on the 512 TM prefixes following the 256 development prefixes."""
import argparse
import csv
import hashlib
import os
from pathlib import Path
import statistics
import subprocess


def measure(args):
    rows = args.inputs.read_text().splitlines()
    selected = [row for row in rows[1:] if row.startswith("tm")]
    if len(selected) != 10_000:
        raise ValueError("expected all 10000 TM prefixes")
    def order(row):
        key = row.split("\t", 1)[0]
        return hashlib.sha256(("Regelsuche-sparse-lag-cost/" + key).encode()).digest()
    panel = sorted(selected, key=order)[256:768]
    args.directory.mkdir(parents=True, exist_ok=False)
    inputs = args.directory / "panel.tsv"
    inputs.write_text(rows[0] + "\n" + "\n".join(panel) + "\n")
    os.sched_setaffinity(0, {args.core})
    fingerprints = set()
    with (args.directory / "forks.tsv").open("x", newline="") as stream:
        out = csv.writer(stream, delimiter="\t", lineterminator="\n")
        out.writerow(["pair", "arm", "cpu_ns", "bytes", "work", "count", "fingerprint"])
        for pair in range(5):
            arms = ("before", "after") if pair % 2 == 0 else ("after", "before")
            for arm in arms:
                cp = args.before if arm == "before" else args.after
                cmd = [args.java, "-Xbatch", "-Xms128m", "-Xmx128m", "-XX:ActiveProcessorCount=1", "-cp", cp,
                       "de.regelsuche.math.algorithms.sequence.SparseLagCost", str(inputs), args.mode]
                raw = subprocess.check_output(cmd, text=True)
                (args.directory / f"{pair}-{arm}.tsv").write_text(raw)
                times = [list(map(int, line.split("\t"))) for line in raw.splitlines()]
                if [t[0] for t in times] != list(range(19)):
                    raise ValueError("missing pass")
                fingerprints.update(tuple(t[3:]) for t in times)
                stable = times[12:]
                out.writerow([pair, arm, statistics.median(t[1] for t in stable),
                              statistics.median(t[2] for t in stable), *stable[0][3:]])
                stream.flush()
    if len(fingerprints) != 1:
        raise ValueError("different outcomes or charged work")


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("inputs", type=Path)
    p.add_argument("directory", type=Path)
    p.add_argument("mode", choices=("kernel", "sdk"))
    p.add_argument("--before", required=True)
    p.add_argument("--after", required=True)
    p.add_argument("--java", default="java")
    p.add_argument("--core", type=int, required=True)
    measure(p.parse_args())
