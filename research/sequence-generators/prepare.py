#!/usr/bin/env python3
"""Recreate the frozen numeric fixtures from a local OEIS checkout containing the specified objects."""
import argparse
import csv
import hashlib
import io
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
from oeis_prefix import import_catalog

REVISION = "bad7b4f6390ba97a8a74ae5622c6dd7da5606216"
NAMED = {
    "digital": "A000120 A002487 A014577 A020985 A035263",
    "products": "A000009 A000219 A000700 A000712 A000726",
    "arithmetic": "A001248 A001358 A005117 A030513 A046386",
    "other": "A000073 A000110 A000129 A000670 A000931",
}
OLD = set("A000108 A000984 A001006 A001850 A000085 A000166 A005258 A000172 A000142 "
          "A000045 A000330 A001181 A000040 A000041 A010060".split())


def cases():
    groups = {identifier: group for group, items in NAMED.items() for identifier in items.split()}
    i = 0
    while len(groups) < 44:
        digest = hashlib.sha256(f"regelsuche-sequence-transfer-v1/{i}".encode()).digest()
        i += 1
        identifier = f"A{1 + int.from_bytes(digest[:4], 'big') % 20000:06}"
        if identifier not in OLD:
            groups.setdefault(identifier, "sample")
    return groups


def save(path, header, rows):
    with path.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(header.split())
        writer.writerows(sorted(rows))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repo", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    groups = cases()
    source = io.StringIO()
    import_catalog(args.repo, REVISION, list(groups), 70, source)
    rows = csv.DictReader(source.getvalue().splitlines()[1:], delimiter="\t")
    inputs, answers, provenance = [], [], []
    for row in rows:
        identifier = row["id"]
        label = hashlib.sha256(("blind-v1/" + identifier).encode()).hexdigest()[:10]
        values = row["terms"].split(",")
        provenance.append((label, groups[identifier], identifier, row["source_blob"], row["offset"], len(values),
                           "eligible" if len(values) >= 20 else "short"))
        for n in (14, 64):
            if len(values) >= n + 6:
                case = f"{label}-{n}"
                inputs.append((case, row["offset"], ",".join(values[:n])))
                answers.append((case, ",".join(values[n:n + 6])))
    save(args.output / "inputs.tsv", "case first_index prefix", inputs)
    save(args.output / "answers.tsv", "case suffix", answers)
    save(args.output / "sources.tsv", "case group entry source_blob offset available status", provenance)


if __name__ == "__main__":
    main()
