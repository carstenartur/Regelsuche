#!/usr/bin/env python3
"""Compare paired predictions with the separately frozen references and the independent baseline."""
import argparse
import csv
import hashlib
import json
from collections import Counter
from pathlib import Path


def rows(path):
    with path.open(encoding="utf-8", newline="") as stream:
        yield from csv.DictReader(stream, delimiter="\t")


def status(value, truth):
    if value == "-":
        return "abstain"
    if len(value.split(",")) != 10:
        raise ValueError("partial forecast")
    return "exact" if value == truth else "wrong"


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def score(args):
    totals = Counter()
    changes = []
    fingerprints = {}
    for panel, directory, predictions in (("tm", args.tm, args.tm_predictions),
                                          ("fresh", args.fresh, args.fresh_predictions)):
        paths = [directory / name for name in ("answers.tsv", "manifest.tsv", "product-predictions.tsv")]
        fingerprints[panel] = {p.name: digest(p) for p in [directory/"inputs.tsv", *paths]}
        fingerprints[panel]["implicit.tsv"] = digest(predictions)
        seen = set()
        for truth, entry, previous, forecast in zip(*map(rows, paths), rows(predictions), strict=True):
            key = truth["case"]
            if key in seen or any(r["case"] != key for r in (entry, previous, forecast)):
                raise ValueError("duplicate, omitted or reordered case")
            seen.add(key)
            if previous["products"] != forecast["products"]:
                raise ValueError("baseline differs from the earlier SDK")
            if forecast["products"] != "-" and forecast["products"] != forecast["implicit"]:
                raise ValueError("a previously emitted forecast changed")
            group = truth.get("group", panel)
            for arm in ("products", "implicit"):
                totals[group, arm, status(forecast[arm], truth["suffix"])] += 1
            if forecast["implicit"] != forecast["products"]:
                changes.append((group, key, entry["identifier"], status(forecast["implicit"], truth["suffix"]),
                                forecast["decision"], forecast["implicit"], truth["suffix"]))
    summary = {}
    for group, count in (("tm", 10000), ("control", 10000), ("fresh", 128)):
        summary[group] = {}
        for arm in ("products", "implicit"):
            stats = {s: totals[group, arm, s] for s in ("exact", "wrong", "abstain")}
            if sum(stats.values()) != count:
                raise ValueError("incomplete population")
            summary[group][arm] = stats
    args.output.mkdir(parents=True, exist_ok=True)
    with (args.output/"changes.tsv").open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(("panel", "case", "identifier", "status", "decision", "forecast", "reference"))
        writer.writerows(changes)
    (args.output/"results.json").write_text(json.dumps(dict(counts=summary, sha256=fingerprints), indent=2)+"\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("tm", "fresh", "tm-predictions", "fresh-predictions", "output"):
        parser.add_argument("--"+name, required=True, type=Path)
    score(parser.parse_args())
