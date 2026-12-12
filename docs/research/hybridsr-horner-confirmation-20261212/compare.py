"""Compare source-bound Horner replays with the unchanged frozen reference rows."""

import csv
import hashlib
import json
import math
from collections import Counter, defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPOSITORY = HERE.parents[2]
BINDING = json.loads((HERE / "source-binding.json").read_text(encoding="utf-8"))
for path, digest in BINDING["unchanged_reference_sha256"].items():
    assert hashlib.sha256((REPOSITORY / path).read_bytes()).hexdigest() == digest


def load(path):
    with path.open(encoding="utf-8", newline="") as source:
        return list(csv.DictReader(source, delimiter="\t"))


def selected(row, kind):
    if kind == "dictionary":
        return max(float(row["interpolation_nmse"]), float(row["extrapolation_nmse"]))
    return float(row["selected_nmse"])


def finite(value):
    return value if math.isfinite(value) else str(value)


summary = {"source": {name: BINDING[name] for name in ("base_commit", "horner_commit")}, "panels": {}}
settings = [
    ("dictionary", "docs/research/dynamic-sparse-20261212/results.tsv", "dictionary-results.tsv", ("family", "seed", "noise", "arm"), 252),
    ("diagnosis", "docs/research/dynamic-sparse-20261212/diagnosis.tsv", "diagnosis-results.tsv", ("family", "seed", "noise", "growth_rounds"), 72),
    ("beam", "docs/research/dynamic-sparse-beam-20261212/results.tsv", "beam-results.tsv", ("family", "seed", "noise", "growth_rounds", "arm"), 192),
]
for kind, reference, current, key_fields, count in settings:
    before = load(REPOSITORY / reference)
    after = load(HERE / current)
    assert len(before) == len(after) == count
    indexed = {tuple(row[field] for field in key_fields): row for row in before}
    assert len(indexed) == count
    assert set(indexed) == {tuple(row[field] for field in key_fields) for row in after}
    differences = Counter()
    groups = defaultdict(lambda: {"before_exact": 0, "after_exact": 0, "before_1percent": 0, "after_1percent": 0,
                                  "wins": 0, "ties": 0, "losses": 0, "formula_changes": 0})
    changed = []
    for row in after:
        key = tuple(row[field] for field in key_fields)
        old = indexed[key]
        assert set(row) == set(old)
        fields = [field for field in row if field != "seconds" and row[field] != old[field]]
        differences.update(fields)
        name = row.get("arm", "growth=" + row["growth_rounds"] if "growth_rounds" in row else "")
        group = groups[name]
        a, b = selected(old, kind), selected(row, kind)
        group["before_exact"] += a <= 1e-10
        group["after_exact"] += b <= 1e-10
        group["before_1percent"] += a <= .01
        group["after_1percent"] += b <= .01
        previous, current_error = max(1e-10, a), max(1e-10, b)
        outcome = "wins" if current_error < .99 * previous else "losses" if previous < .99 * current_error else "ties"
        group[outcome] += 1
        formula = "formula" if kind == "dictionary" else "selected_formula"
        group["formula_changes"] += old[formula] != row[formula]
        if fields:
            changed.append({"case": list(key), "fields": fields, "before_selected_nmse": finite(a),
                            "after_selected_nmse": finite(b), "selected_outcome": outcome})
    summary["panels"][kind] = {"rows": count, "changed_rows_excluding_time": len(changed),
                                "field_changes": dict(sorted(differences.items())), "selected_groups": dict(groups),
                                "changed_rows": changed}
    print(kind, "rows", count, "changed_except_time", len(changed), "fields", dict(sorted(differences.items())))
    for name, result in groups.items():
        print(" ", name, result)
(HERE / "comparison.json").write_text(json.dumps(summary, indent=2, allow_nan=False) + "\n", encoding="utf-8")
