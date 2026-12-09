"""Attribute each newly covered ERBench draw after the independent portfolio audit."""
import argparse
import csv
import gzip
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "scripts" / "erbench"))
from equations import submission_expression
from external import matrix


def rows(path):
    with path.open(newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def gains(work):
    cases = {(r["id"], r["arm"]): r for r in rows(work / "availability.tsv")}
    passing = defaultdict(set)
    with gzip.open(work / "candidates.tsv.gz", "rt", newline="") as stream:
        for r in csv.DictReader(stream, delimiter="\t"):
            if r["arm"] == "inner" and r["strict"] == "1":
                passing[r["id"]].add(r["expression"])
    for key in sorted(passing):
        old, new = cases[key, "nested"], cases[key, "inner"]
        if len(passing[key]) != int(new["passing"]):
            raise ValueError(f"{key}: incomplete candidate audit")
        if int(old["passing"]):
            continue
        # A normalized formula can have several generators, even at different ranks.
        width = matrix(work / "panel/train" / (key + ".bin"))[0].shape[1]
        sources = defaultdict(set)
        for r in rows(work / "inner-portfolio" / (key + ".bin.tsv")):
            if not r["family"].removeprefix("short_decimal_").startswith("inner_"):
                continue
            expr = submission_expression(r["expression"], width)
            if expr in passing[key]:
                sources[expr].add(r["family"])
        if sources.keys() != passing[key]:
            raise ValueError(f"{key}: passing expression without an identified new source")
        yield [key, new["family"], new["seed"], new["passing"], new["selected_pass"],
               ",".join(sorted(set().union(*sources.values())))]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("work", type=Path)
    folder = parser.parse_args().work
    records = list(gains(folder))
    with (folder / "sources.tsv").open("x", newline="") as output:
        writer = csv.writer(output, delimiter="\t", lineterminator="\n")
        writer.writerow(["id", "family", "seed", "passing", "selected_pass", "generators"])
        writer.writerows(records)
    print(len(records), "newly covered draws", dict(Counter(r[-1] for r in records)))
