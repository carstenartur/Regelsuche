"""Validate the paired selection trials and write a compact, reproducible CSV."""
import csv
import math
from pathlib import Path
from statistics import mean
import sys


HERE = Path(__file__).parent
METHODS = ("quick", "previous", "stable")


def read(path, expected):
    by_key = {}
    with path.open(newline="") as stream:
        for row in csv.DictReader(stream):
            key = row["sensor"], int(row["level"])
            group = by_key.setdefault(key, {})
            method = row["name"]
            if method in group or row["status"] != "ok" or not 0 <= int(row["us"]) <= 1_500_000:
                raise ValueError(f"Bad trial {key} {method}")
            if not all(math.isfinite(float(row[k])) for k in ("x", "y", "value")):
                raise ValueError(f"Missing prediction or target {key}")
            group[method] = row
    if len(by_key) != expected:
        raise ValueError(f"Expected {expected} trials in {path}")
    for key, group in by_key.items():
        if set(group) != set(METHODS) or len({(r["x"], r["y"]) for r in group.values()}) != 1:
            raise ValueError(f"Unpaired measurements {key}")
    return by_key


def check_baseline(records):
    with (HERE / "results/predictions.csv").open(newline="") as stream:
        fixed = list(csv.DictReader(stream))
    if len(fixed) != 570:
        raise ValueError("Incomplete historical controls")
    for row in fixed:
        key = row["sensor"], int(row["level"])
        for method, field in (("quick", "quick"), ("previous", "calibration")):
            if float(row[field]) != float(records[key][method]["value"]):
                raise ValueError(f"Historical control changed at {key} {method}")


def report(records):
    writer = csv.writer(sys.stdout, lineterminator="\n")
    writer.writerow(["sensor", "level", *METHODS, "choice", "quickUs", "previousUs", "stableUs"])
    cohorts = {}
    for (sensor, level), group in records.items():
        errors = [float(group[m]["value"]) - float(group[m]["y"]) for m in METHODS]
        writer.writerow([sensor, level, *errors, group["stable"]["id"], *(group[m]["us"] for m in METHODS)])
        cohort = sensor
        if sensor.startswith("g"):
            cohort = "DS30" if int(sensor.split("ID")[1]) < 6 else "DS105"
        cohorts.setdefault(cohort, {}).setdefault(sensor, []).append(errors)
    for cohort, devices in cohorts.items():
        for i, method in enumerate(METHODS):
            errors = [abs(row[i]) for rows in devices.values() for row in rows]
            print(cohort, method, len(errors), "RMSE", rmse(errors), "MAE", mean(errors),
                  "max", max(errors), "over 0.05" if cohort.startswith("DS") else "",
                  sum(e > .05 for e in errors) if cohort.startswith("DS") else "", file=sys.stderr)
        if cohort.startswith("DS"):
            for i in (0, 1):
                differences = [rmse(r[2] for r in rows) - rmse(r[i] for r in rows) for rows in devices.values()]
                print(cohort, "vs", METHODS[i], "better", sum(d < -1e-12 for d in differences),
                      "worse", sum(d > 1e-12 for d in differences), file=sys.stderr)


def rmse(errors):
    return math.sqrt(mean(e * e for e in errors))


if __name__ == "__main__":
    target = HERE.parent / "target"
    forward = read(target / "full.csv", 2633)
    check_baseline(forward)
    reverse = read(target / "inverse.csv", 47)
    if forward.keys() & reverse.keys():
        raise ValueError("Duplicate trial")
    report(forward | reverse)
