#!/usr/bin/env python3
"""Offline six-step evaluation for the frozen OEIS panel and its separately reported controls."""
import argparse
import csv
import json
import os
from pathlib import Path
import random
import subprocess
import time
from collections import Counter

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
MAIN = "de.regelsuche.sdk.discovery.SequenceTransferRun"


def records(path):
    with path.open(encoding="utf-8", newline="") as stream:
        yield from csv.DictReader(stream, delimiter="\t")


def run_measured(command):
    start = time.monotonic()
    with subprocess.Popen(command) as child:
        _, code, usage = os.wait4(child.pid, 0)
        child.returncode = os.waitstatus_to_exitcode(code)
        if child.returncode:
            raise subprocess.CalledProcessError(child.returncode, command)
    return {"elapsed_seconds": round(time.monotonic() - start, 3),
            "peak_rss_kib_linux": usage.ru_maxrss}


def make_controls(directory):
    with (directory / "inputs.tsv").open("w") as inputs, (directory / "answers.tsv").open("w") as answers:
        inputs.write("case\tfirst_index\tprefix\n")
        answers.write("case\tsuffix\n")
        rng = random.Random(20261206)
        for i in range(10000):
            bits = [str(rng.getrandbits(1)) for _ in range(20)]
            inputs.write(f"r{i:05}\t0\t{','.join(bits[:14])}\n")
            answers.write(f"r{i:05}\t{','.join(bits[14:])}\n")


def score(answers, predictions):
    answers = {r["case"]: r["suffix"] for r in records(answers)}
    scores = {}
    for row in records(predictions):
        key = row["case"]
        if key in scores or key not in answers:
            raise ValueError(f"unexpected or duplicate case {key}")
        value = row["prediction"]
        if value != "-" and len(value.split(",")) != 6:
            raise ValueError(f"incomplete forecast for {key}")
        scores[key] = "ABSTAIN" if value == "-" else "EXACT" if value == answers[key] else "WRONG"
    if scores.keys() != answers.keys():
        raise ValueError("missing forecasts")
    return scores


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--classpath", required=True, help="compiled SDK test and main classes plus dependencies")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--java", default="java")
    parser.add_argument("--sage-python", type=Path, help="optional Python with Sage and ore_algebra installed")
    parser.add_argument("--controls", action="store_true", help="use the seeded 10,000 random bit strings")
    parser.add_argument("--regression", action="store_true", help="use the old 15 OEIS and one synthetic prefix")
    args = parser.parse_args()
    if args.controls and args.regression:
        parser.error("choose one panel")
    dest = args.output
    dest.mkdir(parents=True, exist_ok=True)
    inputs, answers = HERE / "inputs.tsv", HERE / "answers.tsv"
    if args.controls:
        make_controls(dest)
        inputs, answers = dest / "inputs.tsv", dest / "answers.tsv"
    if args.regression:
        old = ROOT / "regelsuche-discovery-sdk/src/test/resources/oeis-recurrences"
        inputs, answers = old / "prefixes.tsv", old / "answers.tsv"
    profile = {}
    # Complete both forecast files before opening any answers.
    for arm in ("polynomial", "portfolio"):
        profile[arm] = run_measured([args.java, "-Xmx192m", "-XX:ActiveProcessorCount=2",
                                    "-cp", args.classpath, MAIN, arm, str(inputs),
                                    str(dest / f"{arm}.tsv"), str(dest / f"{arm}-alternatives.tsv")])
    if args.sage_python:
        profile["ore"] = run_measured([str(args.sage_python), str(ROOT / "scripts/sequence_transfer_ore.py"),
                                       str(inputs), str(dest / "ore.tsv")])
    (dest / "resources.json").write_text(json.dumps(profile, indent=2) + "\n")
    groups = {r["case"]: r["group"] for r in records(HERE / "sources.tsv")}
    for arm in profile:
        scores = score(answers, dest / f"{arm}.tsv")
        counts = Counter()
        for key, result in scores.items():
            if args.controls:
                population = "random"
            elif args.regression:
                population = "delayed-fibonacci" if key == "q19" else "official"
            else:
                tag, size = key.split("-")
                population = size + "/" + groups[tag]
            counts[population, result] += 1
        for pop in sorted({k[0] for k in counts}):
            print(arm, pop, *(counts[pop, kind] for kind in ("EXACT", "WRONG", "ABSTAIN")), sep="\t")


if __name__ == "__main__":
    main()
