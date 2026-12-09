"""Assemble the prespecified public ERBench panels from disjoint runs of prepare.py."""
import argparse
import csv
import hashlib
import json
from pathlib import Path
import subprocess
import sys

# Zero-based start rank and number of whole families per contiguous segment.
SEGMENTS = {440: ((440, 48),), 792: ((792, 8), (864, 16), (1040, 24))}


def prepare(source, work, panel):
    train = work / "panel/train"
    train.mkdir(parents=True)
    for start, count in SEGMENTS[panel]:
        part = work / f"part-{start}"
        subprocess.run([sys.executable, "scripts/erbench/prepare.py", str(source), str(part),
                        "--split", "holdout", "--skip-families", str(start), "--families", str(count)],
                       check=True)
        for path in (part / "train").glob("*.bin"):
            (train / path.name).hardlink_to(path)
    if len(list(train.glob("*.bin"))) != 96:
        raise ValueError("expected two anonymous training matrices per family")


def scoring(root):
    # No scoring directory or manifest is read before both arms of both panels are frozen.
    for panel in SEGMENTS:
        work = root / str(panel)
        files = {line.split("  ", 1)[1] for line in (work / "frozen.sha256").read_text().splitlines()}
        ids = {path.stem for path in (work / "panel/train").glob("*.bin")}
        for arm in ("inner", "shared"):
            with (work / f"{arm}.tsv").open() as stream:
                fits = list(csv.DictReader(stream, delimiter="\t"))
            if len(fits) != 96 or {row["id"] for row in fits} != ids or len(ids) != 96:
                raise ValueError(f"{panel}/{arm} has missing or duplicate predictions")
            required = {f"{arm}-portfolio/{r['id']}.bin.tsv" for r in fits if r["status"] == "ok"}
            if f"{arm}.tsv" not in files or not required <= files:
                raise ValueError(f"{panel}/{arm} has an incomplete freeze manifest")
        subprocess.run(["sha256sum", "--quiet", "-c", "frozen.sha256"], cwd=work, check=True)
    for panel, parts in SEGMENTS.items():
        work = root / str(panel)
        out = work / "panel/scoring"
        out.mkdir()
        manifest = {}
        for start, count in parts:
            folder = work / f"part-{start}/scoring"
            entries = json.loads((folder / "manifest.json").read_text())
            if len(entries) != 2 * count or manifest.keys() & entries.keys():
                raise ValueError("missing or duplicate scoring entries")
            for key, entry in entries.items():
                filename = key + ".bin"
                train = work / "panel/train" / filename
                if hashlib.sha256(train.read_bytes()).hexdigest() != entry["train_sha256"]:
                    raise ValueError(f"{key} does not match the corresponding training observations")
                (out / filename).hardlink_to(folder / filename)
            manifest.update(entries)
        (out / "manifest.json").write_text(json.dumps(manifest, sort_keys=True, indent=2) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--source", type=Path)
    parser.add_argument("--panel", type=int, choices=SEGMENTS)
    parser.add_argument("--scoring", action="store_true")
    args = parser.parse_args()
    if args.scoring and args.source is None and args.panel is None:
        scoring(args.root)
    elif not args.scoring and args.source is not None and args.panel is not None:
        prepare(args.source, args.root / str(args.panel), args.panel)
    else:
        parser.error("supply either --source and --panel or --scoring")
