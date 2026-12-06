"""Evaluate fixed-position, anonymous integer forecasts against a separate reference table."""

import argparse
import csv
import hashlib
import json
import re
from collections import Counter
from pathlib import Path

POSITIONS = (64, 128, 256)
EXPECTED_KEYS = {
    (f"hold{number:04d}", position)
    for number in range(1, 1001) for position in POSITIONS
}
PREDICTION_SHA256 = "a294ed9c017f3ff47c6c395b37eab154bd5a803848a85d4605a13a2bdb35388c"


def checksum(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def exact_integer(field):
    if field == "-":
        return None
    if re.fullmatch(r"[+-]?[0-9]+", field) is None:
        raise ValueError("Expected a decimal integer or an abstention")
    digits = field.lstrip("+-").lstrip("0") or "0"
    return "-" + digits if field.startswith("-") and digits != "0" else digits


def read_table(path, columns):
    items = {}
    with path.open(encoding="utf-8", newline="") as stream:
        reader = csv.DictReader(stream, delimiter="\t")
        if reader.fieldnames != ["case", "position", *columns]:
            raise ValueError(f"Unexpected columns in {path}")
        for row in reader:
            key = row["case"], int(row["position"])
            if key in items:
                raise ValueError(f"Duplicate row {key}")
            items[key] = {name: exact_integer(row[name]) for name in columns}
    if items.keys() != EXPECTED_KEYS:
        raise ValueError(f"{path} must contain all 1000 cases at all three positions")
    return items


def outcome(value, expected):
    if value is None:
        return "abstained"
    return "correct" if value == expected else "wrong"


def joint(outcomes):
    if "wrong" in outcomes:
        return "wrong"
    return "abstained" if "abstained" in outcomes else "correct"


def summary(decisions, total):
    arms = {}
    for name, index in (("baseline", 0), ("radix", 1)):
        values = Counter(row[index] for row in decisions)
        arms[name] = {key: values[key] for key in ("correct", "wrong", "abstained")}
    changes = Counter(f"{old} to {new}" for old, new in decisions if old != new)
    return {"available": len(decisions), "missing_reference": total - len(decisions),
            **arms, "changes": dict(sorted(changes.items()))}


def score(predictions, references, manifest=None, decisions=None):
    forecasts = read_table(predictions, ("baseline", "radix"))
    ref = read_table(references, ("expected",))
    per_position = {k: [] for k in POSITIONS}
    all_positions = []
    for number in range(1, 1001):
        case = f"hold{number:04d}"
        case_rows = []
        for position in POSITIONS:
            key = case, position
            expected = ref[key]["expected"]
            if expected is None:
                continue
            pair = tuple(outcome(forecasts[key][arm], expected) for arm in ("baseline", "radix"))
            per_position[position].append(pair)
            case_rows.append(pair)
        if len(case_rows) == len(POSITIONS):
            all_positions.append(tuple(joint(arm) for arm in zip(*case_rows)))
    result = {"inputs_sha256": "e6ac6df3079235b70c2ed900a789452cb45f229b76754a498affa00726a92e36",
            "predictions_sha256": checksum(predictions), "references_sha256": checksum(references),
            "positions": {position: summary(rows, 1000) for position, rows in per_position.items()},
            "all_three": summary(all_positions, 1000)}
    if manifest is not None:
        with manifest.open(newline="", encoding="utf-8") as stream:
            rows = list(csv.DictReader(stream, delimiter="\t"))
        identifiers = {row["case"]: row["identifier"] for row in rows}
        case_ids = {case for case, _ in EXPECTED_KEYS}
        if len(rows) != len(case_ids) or identifiers.keys() != case_ids:
            raise ValueError("Source manifest must identify every case exactly once")
        result["reference_manifest_sha256"] = checksum(manifest)
        result["reference_status_counts"] = dict(sorted(Counter(row["bfile_status"] for row in rows).items()))
        result["reference_sources"] = {
            pos: dict(sorted(Counter(row[f"source_{pos}"] for row in rows).items())) for pos in POSITIONS
        }
        if decisions is not None:
            with decisions.open("w", encoding="utf-8", newline="") as stream:
                writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
                writer.writerow(["case", "identifier", "position", "baseline", "radix"])
                for key in sorted(forecasts):
                    expected = ref[key]["expected"]
                    values = ["missing-reference" if expected is None else outcome(forecasts[key][arm], expected)
                              for arm in ("baseline", "radix")]
                    writer.writerow([key[0], identifiers[key[0]], key[1], *values])
    return result



def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("predictions", type=Path)
    parser.add_argument("references", type=Path)
    parser.add_argument("--manifest", type=Path)
    parser.add_argument("--decisions", type=Path)
    args = parser.parse_args()
    if args.decisions and not args.manifest:
        parser.error("--decisions requires --manifest")
    if checksum(args.predictions) != PREDICTION_SHA256:
        parser.error("Forecasts differ from the frozen predictions for this panel")
    print(json.dumps(score(args.predictions, args.references, args.manifest, args.decisions), indent=2))


if __name__ == "__main__":
    main()
