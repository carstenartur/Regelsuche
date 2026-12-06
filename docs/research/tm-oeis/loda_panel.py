#!/usr/bin/env python3
"""Screen unoccupied, eligible entries and judge the frozen programs using two local Git snapshots."""
import argparse
from collections import Counter
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from types import SimpleNamespace
from evaluate import DATA_SHA256, MAIN

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "scripts"))
from oeis_prefix import published_row
from loda_verify import git, listed_ids, judge

OEIS = "bad7b4f6390ba97a8a74ae5622c6dd7da5606216"
LODA = "f1b383b2344ab03ae8f79f41289360a6bd4394bd"


def published(repo, key):
    text = git(repo, "show", f"{OEIS}:seq/{key[:4]}/{key}.seq")
    row = published_row(key, text.encode(), None)
    return None if row is None else (row[1], row[3].split(","))


def targets(args):
    occupied = {Path(p).stem for p in git(args.programs, "ls-tree", "-r", "--name-only", LODA, "--", "oeis").splitlines()}
    blocked = occupied | listed_ids(args.programs, LODA, "deny") | listed_ids(args.programs, LODA, "protect")
    order = lambda k: hashlib.sha256(("Regelsuche-LODA-20261206/" + k).encode()).digest()
    if args.tm:
        raw = args.tm.read_bytes()
        if hashlib.sha256(raw).hexdigest() != DATA_SHA256:
            raise ValueError("wrong TM-OEIS snapshot")
        data = dict(line.split(maxsplit=1) for line in raw.decode().splitlines())
        for key in sorted(data.keys() - blocked, key=order):
            yield key, 0, data[key].strip(",").split(",")[:25]
    else:
        source = git(args.oeis, "ls-tree", "-r", "--name-only", OEIS, "--", "seq")
        ids = {Path(p).stem for p in source.splitlines() if p.endswith(".seq") and Path(p).stem >= "A400000"}
        for key in sorted(ids - blocked, key=order)[:512]:
            row = published(args.oeis, key)
            if row and len(row[1]) >= 35:
                yield key, row[0], row[1][:25]


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--java", default="java")
    p.add_argument("--classpath", required=True)
    p.add_argument("--oeis", required=True, type=Path)
    p.add_argument("--programs", required=True, type=Path)
    p.add_argument("--loda", default="loda")
    p.add_argument("--catalogue-definitions", action="store_true", help="check supported declarations from the pinned OEIS snapshot")
    p.add_argument("--output", required=True, type=Path)
    p.add_argument("--tm", type=Path, help="TM-OEIS input; otherwise sample from A400000 onwards")
    args = p.parse_args()
    if git(args.programs, "rev-parse", "HEAD").strip() != LODA:
        p.error(f"checkout required at {LODA}")
    dest = args.output
    dest.mkdir(parents=True, exist_ok=True)
    programs = dest / "programs"
    cases = {}
    with (dest / "inputs.tsv").open("w") as inputs:
        inputs.write("case\tfirst_index\tprefix\n")
        for i,(key, offset, prefix) in enumerate(targets(args)):
            case = f"c{i:04}"
            cases[case] = key
            inputs.write(f"{case}\t{offset}\t{','.join(prefix)}\n")
    subprocess.run([args.java, "-Xmx256m", "-cp", args.classpath, MAIN, dest / "inputs.tsv",
                    dest / "predictions.tsv", programs], check=True)
    rows = []
    for asm in sorted(programs.glob("*.asm")):
        key = cases[asm.stem]
        offset, values = published(args.oeis, key)
        source = asm.read_text()
        # TM prefixes have ordinal origin zero. Translate to the published index *after* program selection.
        if args.tm and offset:
            source = source.replace("#offset 0\n", f"#offset {offset}\nsub $0,{offset}\n", 1)
        candidate = dest / (key + ".asm")
        candidate.write_text(source)
        reference = dest / (key + ".txt")
        reference.write_text("".join(f"{i} {v}\n" for i,v in enumerate(values,offset)))
        if len(values) <= 25:
            rows.append(dict(sequence=key, status="insufficient-reference"))
        else:
            entry = None
            if args.catalogue_definitions:
                entry = dest / (key + ".seq")
                entry.write_bytes(subprocess.check_output(["git", "-C", args.oeis, "show", f"{OEIS}:seq/{key[:4]}/{key}.seq"]))
            rows.append(judge(SimpleNamespace(identifier=key, candidate=candidate, terms=reference, programs=args.programs,
                                              loda=args.loda, observed=25, timeout=60,
                                              oeis_entry=entry)))
    (dest / "results.json").write_text(json.dumps(rows, indent=2) + "\n")
    print(json.dumps(dict(eligible=len(cases), exported=len(rows), status=Counter(r["status"] for r in rows))))


if __name__ == "__main__":
    main()
