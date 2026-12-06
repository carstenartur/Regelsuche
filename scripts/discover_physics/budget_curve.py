"""Summarize the paired public-world budget sweep after all acquisitions have finished."""
import argparse
import csv
import json
import math
from pathlib import Path

WORLDS = ("gravity", "fractional", "yukawa", "dark_matter")
SEEDS = (2141, 9029)
BUDGETS = (2, 3, 4, 5)
POLICIES = ("active", "uniform")
THRESHOLD = 0.1


def passed(score):
    return score is not None and score < THRESHOLD


def verify_anchor(actual, expected):
    if actual is None or not math.isclose(actual, expected, rel_tol=1e-8, abs_tol=1e-12):
        raise ValueError(f"original five-experiment score differs: {expected} versus {actual}")


def collect(root, baseline):
    with baseline.open() as source:
        reference = {(row["world"], int(row["seed"]), row["policy"], int(row["case"])): row
                     for row in csv.DictReader(source, delimiter="\t")}
    rows = []
    for world in WORLDS:
        for seed in SEEDS:
            previous = {}
            for budget in BUDGETS:
                scores = {}
                for policy in POLICIES:
                    run = json.loads((root / str(budget) / f"{world}-{seed}-{policy}.json").read_text())
                    identity = (run["world"], run["seed"], run["policy"], run["budget"], run["noise"])
                    if identity != (world, seed, policy, budget, 0.002) or len(run["test"]) != 4:
                        raise ValueError(f"unexpected experiment identity or test count: {identity}")
                    tape = run["acquisitions"]
                    if len(tape) != budget or (policy in previous and tape[:-1] != previous[policy]):
                        raise ValueError(f"acquisition prefix changed: {identity}")
                    previous[policy] = tape
                    scores[policy] = []
                    for case, result in enumerate(run["test"], start=1):
                        if budget == 5:
                            original = reference[world, seed, policy, case]
                            verify_anchor(result["mse"], float(original["mean_squared_displacement_error"]))
                            verify_anchor(result["centered_nmse"], float(original["centered_motion_nmse"]))
                        scores[policy].append(result["centered_nmse"])
                if previous["active"][:2] != previous["uniform"][:2]:
                    raise ValueError("policies used different initial calibration data")
                for case, (active, uniform) in enumerate(zip(scores["active"], scores["uniform"]), start=1):
                    rows.append((world, seed, case, budget, active, uniform))
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("runs", type=Path)
    parser.add_argument("reference", type=Path, help="original trajectories.tsv at budget 5")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    rows = collect(args.runs, args.reference)
    with args.output.open("w", newline="") as target:
        writer = csv.writer(target, delimiter="\t", lineterminator="\n")
        writer.writerow(("world", "seed", "case", "budget", "active_centered_nmse", "uniform_centered_nmse"))
        writer.writerows(rows)
    for budget in BUDGETS:
        subset = [(a, u) for _, _, _, b, a, u in rows if b == budget]
        print(f"budget {budget}: active {sum(passed(a) for a, _ in subset)}/{len(subset)}, "
              f"uniform {sum(passed(u) for _, u in subset)}/{len(subset)}")


if __name__ == "__main__":
    main()
