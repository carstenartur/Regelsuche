"""Aggregate complete case pairs. Independent unit for the sign test is a family."""
from collections import Counter
import csv
import json
from math import comb
from pathlib import Path
import sys


def aggregate(rows, manifest):
    paired = {}
    for row in rows:
        arm, key = row["arm"], row["key"]
        if arm not in ("base", "StructureReconstructionCandidates") or key not in manifest:
            raise ValueError("Invalid arm or case")
        if row["success"] not in ("true", "false") or (key, arm) in paired:
            raise ValueError("Invalid result or duplicate")
        paired[key, arm] = row
    if len(paired) != 2 * len(manifest) or not manifest:
        raise ValueError("Expected two observations per case")
    groups = {}
    for key, meta in manifest.items():
        name = "noisy" if meta.get("noise") else "clean"
        before, after = paired[key, "base"], paired[key, "StructureReconstructionCandidates"]
        groups.setdefault(name, []).append((meta["group"], before, after))
    for name, entries in groups.items():
        complete = [entry for entry in entries if all(r["status"] == "COMPLETED" for r in entry[1:])]
        for label, subset in (("all", entries), ("completed", complete)):
            family = Counter()
            totals = Counter()
            for group, before, after in subset:
                old, new = (int(r["success"] == "true") for r in (before, after))
                totals.update(before=old, after=new, gained=int(new > old), lost=int(old > new))
                family[group] += new - old
            pos = sum(delta > 0 for delta in family.values())
            neg = sum(delta < 0 for delta in family.values())
            # Two-sided exact sign test on non-tied net family changes, descriptive only.
            n = pos + neg
            p = min(1., 2 * sum(comb(n, i) for i in range(min(pos, neg) + 1)) / 2**n) if n else None
            yield dict(panel=name, subset=label, cases=len(subset), families=len(family),
                       **totals, positive=pos, negative=neg, sign_p=p)


if __name__ == "__main__":
    root = Path(sys.argv[1])
    path, = root.glob("*/manifest.json")
    with (root / "results.tsv").open(encoding="utf-8", newline="") as stream:
        print(json.dumps(list(aggregate(csv.DictReader(stream, delimiter="\t"),
                                        json.loads(path.read_text(encoding="utf-8")))), indent=2))
