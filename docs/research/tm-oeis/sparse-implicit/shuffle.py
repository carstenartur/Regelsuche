#!/usr/bin/env python3
"""Post hoc controls with realistic magnitudes and >=6 distinct visible values, after freezing the search."""
import argparse
import csv
import hashlib
import json
from pathlib import Path


def fingerprint(text):
    return hashlib.sha256(text.encode("ascii")).digest()


def prepare(source, destination):
    if hashlib.sha256(source.read_bytes()).hexdigest() != "77b1a4d202e1e3bd489fbc2b860be4b9b1c1d438e83094ebe1137d153fc0f98e":
        raise ValueError("unexpected TM-OEIS file")
    entries = [line.split(maxsplit=1) for line in source.read_text().splitlines()]
    entries.sort(key=lambda row: fingerprint("RS-quadratic-shuffle-order/" + row[0]))
    destination.mkdir(exist_ok=False)
    with (destination/"inputs.tsv").open("w") as inputs, (destination/"answers.tsv").open("w") as answers:
        inputs.write("case\tfirst_index\tprefix\n")
        answers.write("case\tsuffix\n")
        count = 0
        for identifier, sequence in entries:
            values = sequence.strip(",").split(",")[:35]
            if len(values) != 35:
                raise ValueError("expected 35 values")
            order = sorted(range(35), key=lambda i: fingerprint(f"RS-quadratic-shuffle/{identifier}/{i}"))
            scrambled = [values[i] for i in order]
            if len(set(scrambled[:20])) < 6:
                continue
            count += 1
            key = f"shuffle{count:04}"
            inputs.write(key+"\t0\t"+",".join(scrambled[:25])+"\n")
            answers.write(key+"\t"+",".join(scrambled[25:])+"\n")
            if count == 1000:
                return
        raise ValueError("insufficient controls")


def score(directory):
    from score import rows, status
    answers = list(rows(directory/"answers.tsv"))
    predictions = list(rows(directory/"implicit.tsv"))
    if len(answers) != 1000 or [r["case"] for r in answers] != [r["case"] for r in predictions]:
        raise ValueError("unexpected cases")
    print(json.dumps({arm: {s: sum(status(p[arm], a["suffix"]) == s for p, a in zip(predictions, answers))
                            for s in ("exact", "wrong", "abstain")} for arm in ("products", "implicit")}, indent=2))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    subs = parser.add_subparsers(dest="command", required=True)
    first = subs.add_parser("prepare")
    first.add_argument("source", type=Path)
    first.add_argument("directory", type=Path)
    subs.add_parser("score").add_argument("directory", type=Path)
    args = parser.parse_args()
    if args.command == "prepare":
        prepare(args.source, args.directory)
    else:
        score(args.directory)
