#!/usr/bin/env python3
"""Replay both full TM-OEIS prefix lengths and a paired, seeded random-bit control."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import random
import subprocess
import sys
from collections import Counter

DATA_SHA256 = "77b1a4d202e1e3bd489fbc2b860be4b9b1c1d438e83094ebe1137d153fc0f98e"
ARMS = ("polynomial", "previous", "interleaved", "delayed")
MAIN = "de.regelsuche.sdk.discovery.SequenceCompetitionRun"


def prepare(path, out):
    raw = path.read_bytes()
    if hashlib.sha256(raw).hexdigest() != DATA_SHA256:
        raise ValueError("unrecognized TM-OEIS snapshot")
    rng = random.Random(20261206)
    with (out / "inputs.tsv").open("w") as inputs, (out / "answers.tsv").open("w") as answers:
        inputs.write("case\tfirst_index\tprefix\n")
        answers.write("case\tgroup\tobserved\tsuffix\n")
        for row, line in enumerate(raw.decode().splitlines()):
            _, numbers = line.strip().split(maxsplit=1)
            sample = [int(x) for x in numbers.strip(",").split(",")]
            noise = [rng.randrange(2) for _ in range(35)]
            for group, data in (("tm", sample), ("control", noise)):
                for cut in (15, 25):
                    key = f"{group}{row}-{cut}"
                    inputs.write(f"{key}\t0\t" + ",".join(map(str, data[:cut])) + "\n")
                    answers.write(f"{key}\t{group}\t{cut}\t" + ",".join(map(str, data[cut:cut+10])) + "\n")


def score(out):
    with (out / "answers.tsv").open() as f:
        answers = {r["case"]: r for r in csv.DictReader(f, delimiter="\t")}
    scores, changes, delayed_changes, seen = Counter(), Counter(), Counter(), set()
    with (out / "predictions.tsv").open() as f:
        for r in csv.DictReader(f, delimiter="\t"):
            n = int(r["horizon"])
            key = r["case"], n
            if n not in (1, 10) or key in seen:
                raise ValueError("invalid or duplicate horizon")
            seen.add(key)
            a = answers[r["case"]]
            expected = a["suffix"].split(",")[:n]
            row_scores = {}
            for arm in ARMS:
                prediction = r[arm]
                if prediction != "-" and len(prediction.split(",")) != n:
                    raise ValueError("partial prediction")
                status = "abstain" if prediction == "-" else "exact" if prediction.split(",") == expected else "wrong"
                scores[a["group"], int(a["observed"]), n, arm, status] += 1
                row_scores[arm] = status
            changes[a["group"], int(a["observed"]), n, row_scores["previous"], row_scores["interleaved"]] += 1
            delayed_changes[a["group"], int(a["observed"]), n, row_scores["interleaved"], row_scores["delayed"]] += 1
    if len(seen) != 2 * len(answers):
        raise ValueError("missing predictions")
    totals = [dict(group=g, observed=c, horizon=h, arm=a, **{s: scores[g,c,h,a,s] for s in ("exact","wrong","abstain")})
            for g in ("tm","control") for c in (15,25) for h in (1,10) for a in ARMS]
    return {"counts": totals, "paired_changes": [dict(group=g, observed=c, horizon=h, previous=before, interleaved=after, count=n)
                     for (g,c,h,before,after),n in sorted(changes.items()) if before != after],
            "delayed_changes": [dict(group=g, observed=c, horizon=h, interleaved=before, delayed=after, count=n)
                     for (g,c,h,before,after),n in sorted(delayed_changes.items()) if before != after]}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("data", type=Path)
    p.add_argument("output", type=Path)
    p.add_argument("--classpath", required=True)
    p.add_argument("--java", default="java")
    p.add_argument("--explore-short-prefixes", action="store_true",
                   help="enable the optional delayed-law fit with fewer than 20 fitting values")
    args = p.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    prepare(args.data, args.output)
    subprocess.run([args.java, "-Xmx256m", "-XX:ActiveProcessorCount=2", "-cp", args.classpath, MAIN,
                    args.output / "inputs.tsv", args.output / "predictions.tsv",
                    *(["--explore-short-prefixes"] if args.explore_short_prefixes else [])], check=True, stdout=sys.stderr)
    results = score(args.output)
    print(json.dumps(results, indent=2))


if __name__ == "__main__":
    main()
