"""Recompute the two most recent tables from the published measurements. No solver or network needed."""
import argparse
import base64
import csv
import hashlib
import lzma
from collections import Counter, defaultdict
from pathlib import Path
from statistics import median

ROOT = Path(__file__).resolve().parent
DIGESTS = {
    "erbench": "3bdba9bb67beefc9125266b0feb339203ca4fec9760c16a9da8721ddbb2339bc",
    "costs": "6d0f6f2655ff86dd80935ec25bfb41b0c24319a03f5a9d6065d40dd4580f507b",
    "blind-summary": "2928345b1609ebbe13bd88dfe9a7ece446f89775a8d845b771117a3460990fc5",
}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def csv_bytes(name):
    if name == "blind-summary":
        data = (ROOT / "blind-summary.csv").read_bytes().replace(b"\r\n", b"\n")
    else:
        text = (ROOT / (name + ".csv.xz.b64")).read_bytes()
        data = lzma.decompress(base64.b64decode(b"".join(text.splitlines()), validate=True))
    require(hashlib.sha256(data).hexdigest() == DIGESTS[name], "Invalid SHA-256 for " + name)
    return data


def table(rows):
    return ["| " + " | ".join(map(str, row)) + " |" for row in rows]


def check_table(report, heading, expected):
    section = report.split(heading + "\n", 1)[1].split("\n#", 1)[0]
    actual = [line for line in section.splitlines() if line.startswith("| ")][2:]
    require(actual == table(expected), "README differs at " + heading)


def thousands(value):
    return f"{value:,}".replace(",", ".")


def replay(records, blind):
    by_run = defaultdict(list)
    inputs = {}
    controls = {}
    for row in records:
        task = row.pop("task")
        r = {k: int(v) for k, v in row.items()}
        limit = r["limit_ns"]
        common = (task, limit, r["common_ns"], r["common"], r["common_num"])
        require(inputs.setdefault(r["job"], common) == common, "Changed common result for " + task)
        require(0 <= r["common_ns"] <= 10**9 and min(limit, r["cpu_ns"]) >= 0, task)
        if limit == 0:
            require(r["common_ns"] == r["cpu_ns"] == 0 and r["before"] == r["common"] == r["raw"], task)
        if limit == 0 or r["expired"] or r["cpu_ns"] > limit:
            require((r["after"], r["after_num"]) == (r["raw"], r["raw_num"]), "Invalid fallback for " + task)
        require(r["before_num"] == r["after_num"] == r["common_num"], "Numeric change for " + task)
        by_run[r["run"]].append(dict(r, task=task))
    require(len(inputs) == 10030 and set(by_run) == {1, 2, 3}, "Unexpected ERBench inventory")

    for group in blind:
        key = (int(group.pop("run")), group.pop("arm"))
        g = {k: int(v) for k, v in group.items()}
        require(key not in controls and g["n"] == 1152, "Invalid blind group")
        require(g["before"] == g["after"] and g["num_before"] == g["num_after"], key)
        require(g["gain"] == g["loss"] == g["num_gain"] == g["num_loss"] == 0, key)
        controls[key] = g
    require(len(controls) == 6, "Unexpected number of blind groups")

    result = []
    for run, rows in sorted(by_run.items()):
        require(len(rows) == len({r["job"] for r in rows}) == len({r["task"] for r in rows}) == 10000, run)
        subset = [r for r in rows if r["case1111"]]
        require(len(subset) == 1111 and sum(r["before"] for r in subset) == 34, run)
        for arm, field in (("individual", "after"), ("common", "common")):
            group = controls[run, arm]
            gains = [r["task"] for r in rows if r[field] > r["before"]]
            losses = [r["task"] for r in rows if r[field] < r["before"]]
            late = sum(r["cpu_ns"] > r["limit_ns"] for r in rows) if arm == "individual" else 0
            print(run, arm, "gains", gains, "losses", losses)
            result.append((run, "Einzeln" if arm == "individual" else "1 s", thousands(sum(r["before"] for r in rows)), len(gains), len(losses),
                           thousands(sum(r[field] for r in rows)), sum(r[field] for r in subset),
                           group["after"], late + group["late"]))
    return inputs, result


def micros(nanos):
    return f"{nanos / 1000:.2f}".replace(".", ",")


def costs(records, inputs):
    jobs = defaultdict(list)
    for row in records:
        jobs[int(row["job"])].append(row)
    require(len(jobs) == 7, "Unexpected number of measured jobs")
    for job, rows in jobs.items():
        require(Counter(r["series"] for r in rows) == {"alt": 1024, "rev": 1024}, job)
        old, new, old_bytes, new_bytes = (
            int(median(int(r[k]) for r in rows)) for k in ("old_ns", "new_ns", "old_bytes", "new_bytes")
        )
        name = inputs[job][0]
        print(name, f"CPU {100 * (new - old) / old:+.2f}%")
        yield (f"`{name}`", micros(old), micros(new), thousands(old_bytes), thousands(new_bytes))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--csv", type=Path, help="Extract verified CSV files to a new directory")
    args = parser.parse_args()
    files = {name: csv_bytes(name) for name in DIGESTS}
    data = {name: csv.DictReader(b.decode("ascii").splitlines()) for name, b in files.items()}
    inputs, results = replay(data["erbench"], data["blind-summary"])
    report = (ROOT / "README.md").read_text(encoding="utf-8")
    check_table(report, "### Einzelmessungen", costs(data["costs"], inputs))
    check_table(report, "### Wiederholung mit den gespeicherten Einzelgrenzen", results)
    if args.csv:
        args.csv.mkdir()
        for name, contents in files.items():
            (args.csv / (name + ".csv")).write_bytes(contents)
    print("OK: 30000 ERBench rows, 6 blind aggregates, 14336 cost pairs, 2 tables")


if __name__ == "__main__":
    main()
