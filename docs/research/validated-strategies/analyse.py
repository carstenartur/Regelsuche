#!/usr/bin/env python3
"""Summarize declared calculus panels and verify replay outside wall-clock fields."""
import argparse
import csv
import hashlib
import json
import math
import re
from pathlib import Path


def read(path):
    with path.open(encoding="utf-8", newline="") as handle:
        rows = list(csv.DictReader(handle, delimiter="\t"))
    keys = [(r["family"], r["seed"], r["noise"], r["arm"]) for r in rows]
    if len(set(keys)) != len(keys):
        raise ValueError(f"duplicate case/arm in {path}")
    return rows


def worst(row, oracle=False):
    prefix = "oracle_" if oracle else ""
    return max(float(row[prefix + "interior_nmse"]), float(row[prefix + "exterior_nmse"]))


def wins_losses(rows, baseline):
    wins, losses, shared_nonfinite = [], [], []
    for row in rows:
        key = (row["family"], row["seed"], row["noise"])
        original, candidate = worst(baseline[key]), worst(row)
        item = {"family": key[0], "seed": int(key[1]), "noise": float(key[2])}
        if not math.isfinite(original) and not math.isfinite(candidate):
            shared_nonfinite.append(item)
            continue
        if math.isfinite(candidate) and original > 1e-8 and candidate <= original / 2:
            wins.append(item)
        if candidate > 2 * original + 1e-8:
            losses.append(item)
    return {"wins": wins, "losses": losses, "shared_nonfinite": shared_nonfinite}


def summarize(rows, reference):
    baseline = {(r["family"], r["seed"], r["noise"]): r for r in rows if r["arm"] == reference}
    result = {}
    for arm in dict.fromkeys(r["arm"] for r in rows):
        all_rows = [r for r in rows if r["arm"] == arm]
        signals = [r for r in all_rows if not r["family"].endswith("_control")]
        clean = [r for r in signals if float(r["noise"]) == 0]
        noisy = [r for r in signals if float(r["noise"]) != 0]
        counts = {}
        for name, group, threshold in (("clean", clean, 1e-8), ("noisy", noisy, 1e-3)):
            counts[name] = {"cases": len(group),
                            "selected": sum(worst(r) <= threshold for r in group),
                            "oracle": sum(worst(r, True) <= threshold for r in group)}
        counts["signal_comparison"] = wins_losses(signals, baseline)
        counts["all_case_comparison"] = wins_losses(all_rows, baseline)
        counts["noise_recoveries"] = sum(worst(r) <= 1e-8 for r in all_rows if r["family"] == "noise_control")
        counts["finite_predictions"] = sum(int(r["finite_predictions"]) for r in all_rows)
        counts["total_predictions"] = 402 * len(all_rows)
        counts["milliseconds"] = sum(float(r["milliseconds"]) for r in all_rows)
        for field in ("inner_evaluations", "outer_evaluations", "primitive_visits", "linear_systems", "linear_algebra_work"):
            counts[field] = sum(int(r[field]) for r in all_rows)
        result[arm] = counts
    return result


def canonical_diagnostics(text):
    """Record.toString embeds unordered rejection maps; retain every key and count."""
    def reorder(match):
        entries = match[1].split(", ") if match[1] else []
        if any(not re.fullmatch(r"[A-Z_]+=\d+", item) for item in entries):
            raise ValueError("unexpected diagnostic rejection-map format")
        keys = [item.split("=", 1)[0] for item in entries]
        if len(set(keys)) != len(keys):
            raise ValueError("duplicate diagnostic rejection-map key")
        return "rejections={" + ", ".join(sorted(entries)) + "}"
    return re.sub(r"rejections=\{([^}]*)\}", reorder, text)


def stable(rows):
    return [{k: canonical_diagnostics(v) if k == "inner_diagnostics" else v
             for k, v in row.items() if k != "milliseconds"} for row in rows]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("first", type=Path)
    parser.add_argument("replay", type=Path)
    parser.add_argument("--reference", default="baseline")
    parser.add_argument("--expected-rows", type=int, required=True)
    args = parser.parse_args()
    first, replay = read(args.first), read(args.replay)
    if len(first) != args.expected_rows or len(replay) != args.expected_rows:
        raise ValueError("unexpected number of data rows")
    if stable(first) != stable(replay):
        raise ValueError("replay differs outside milliseconds and rejection-map entry order")
    order_differences = sum(a["inner_diagnostics"] != b["inner_diagnostics"] for a, b in zip(first, replay))
    output = {"rows": len(first), "replay_equal_after_timing_and_map_order_normalization": True,
              "diagnostic_map_order_differences": order_differences,
              "reference": args.reference,
              "sha256": {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in (args.first, args.replay)},
              "arms": summarize(first, args.reference)}
    print(json.dumps(output, indent=2, allow_nan=False, sort_keys=True))


if __name__ == "__main__":
    main()
