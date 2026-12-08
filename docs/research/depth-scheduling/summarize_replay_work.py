"""Verify the public depth-scheduling panel and summarize medians from the extended ledger."""
import csv
from collections import defaultdict
from pathlib import Path
from statistics import median
import sys

DIRECTORY = Path(__file__).resolve().parent
WORK = ("visited", "max_depth", "expanded", "generated", "enqueued", "duplicate_prunes",
        "successor_cache_hits", "replay_steps", "replay_candidates")
COST = ("cpu_ns", "replay_cpu_ns", "end_to_end_cpu_ns", "end_to_end_wall_ns", "thread_allocated_bytes")
MATCH = ("reached", "visited", "max_depth")


def load(path):
    with path.open(encoding="utf-8", newline="") as source:
        rows = {}
        for row in csv.DictReader(source, delimiter="\t"):
            key = row["case"], row["schedule"], int(row["repetition"])
            if key in rows:
                raise ValueError(f"Repeated case, schedule and repetition: {key}")
            rows[key] = row
        return rows


def panel(case):
    if case.startswith("blind-"):
        return "hidden"
    if case.rpartition("-")[0] in {"factor", "expand", "difference", "power"}:
        return "visible"
    return "historical"


def totals(path):
    current = load(path)
    frozen = load(DIRECTORY / "measurements.tsv")
    if current.keys() != frozen.keys() or len(current) != 414:
        raise ValueError("Extended measurement keys differ from the 414 public reference rows")
    by_case = defaultdict(list)
    for key, row in current.items():
        if any(row[m] != frozen[key][m] for m in MATCH):
            raise ValueError(f"Search outcome differs from the published case: {key}")
        if int(row["end_to_end_cpu_ns"]) < int(row["cpu_ns"]) + int(row["replay_cpu_ns"]):
            raise ValueError(f"End-to-end CPU is short of the measured phases: {key}")
        if row["reached"] == "false" and any(int(row[m]) for m in ("replay_steps", "replay_candidates", "replay_cpu_ns")):
            raise ValueError(f"Replay work without a reached state: {key}")
        by_case[key[:2]].append(row)

    groups = defaultdict(lambda: defaultdict(int))
    for (case, schedule), rows in by_case.items():
        if sorted(int(row["repetition"]) for row in rows) != [0, 1, 2]:
            raise ValueError(f"Missing measurement repetition: {case}, {schedule}")
        if len({tuple(row[m] for m in WORK) for row in rows}) != 1:
            raise ValueError(f"Nondeterministic search work: {case}, {schedule}")
        dest = groups[panel(case), schedule]
        dest["cases"] += 1
        dest["reached"] += rows[0]["reached"] == "true"
        for m in WORK:
            dest[m] += int(rows[0][m])
        for m in COST:
            values = [int(row[m]) for row in rows]
            if m == "thread_allocated_bytes" and -1 in values:
                dest[m] = None
            elif min(values) < 0:
                raise ValueError(f"Negative measurement {m}: {case}, {schedule}")
            elif dest[m] is not None:
                dest[m] += median(values)
    return groups


if __name__ == "__main__":
    groups = totals(Path(sys.argv[1]) if len(sys.argv) > 1 else DIRECTORY / "replay-work.tsv")
    columns = ("cases", "reached", *WORK, *COST)
    print("\t".join(("panel", "schedule", *columns, "generated_per_search_cpu_second")))
    for (group, arm), values in sorted(groups.items()):
        throughput = values["generated"] * 1e9 / values["cpu_ns"]
        print("\t".join((group, arm, *("NA" if values[m] is None else str(values[m]) for m in columns), f"{throughput:.1f}")))
