"""Audit finished, immutable ERBench prediction tables and their ranked portfolios."""
import argparse
import csv
import gzip
import json
import signal
import sys
from collections import Counter
from concurrent.futures import ProcessPoolExecutor
from functools import lru_cache
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[3] / "scripts" / "erbench"))
from equations import submission_expression
from external import matrix
from prepare import upstream
from score import score, strict_extrapolation, timeout

INVALID = (ArithmeticError, KeyError, TypeError, ValueError, SyntaxError)


def table(path):
    with path.open(newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def frozen(work, arm):
    rows = table(work / f"{arm}.tsv")
    by_id = {row["id"]: row for row in rows}
    if len(rows) != len(by_id) or any(row["solver"] != arm for row in rows):
        raise ValueError(f"{arm}: duplicate IDs or wrong solver")
    for key, row in by_id.items():
        if row["status"] == "ok" and not portfolio_path(work, arm, key).is_file():
            raise ValueError(f"{arm}/{key}: missing ranked formulas")
    return by_id


def portfolio_path(work, arm, key):
    return work / f"{arm}-portfolio" / f"{key}.bin.tsv"


def ranked(rows, selected, normalize):
    # A formula can have several generators. The first occurrence represents its set
    # membership, while the Java selector's explicit marker identifies the actual rank.
    distinct = {}
    marked = []
    rejected = 0
    for rank, row in enumerate(rows, 1):
        if row["selected"] not in ("0", "1"):
            raise ValueError("invalid selection marker")
        raw = row["expression"]
        if row["selected"] == "1":
            marked.append((rank, row["family"], raw))
        expression = normalize(raw)
        if expression is None:
            rejected += 1
            continue
        model = distinct.setdefault(expression, dict(first_rank=rank, first_family=row["family"], occurrences=0))
        model["occurrences"] += 1
    if len(marked) != 1 or marked[0][2] != selected:
        raise ValueError("expected one selected rank matching the frozen expression")
    return distinct, marked[0], rejected


def initialize(source):
    upstream(source)
    signal.signal(signal.SIGALRM, timeout)


def audit_draw(job):
    from metrics import recovery

    work, key, entry, fits = job
    arms = tuple(fits)
    x, y = matrix(work / "panel" / "scoring" / f"{key}.bin")

    @lru_cache(maxsize=None)
    def normalize(raw):
        try:
            return submission_expression(raw, x.shape[1])
        except INVALID:
            return None

    @lru_cache(maxsize=None)
    def strict(expression):
        try:
            return int(strict_extrapolation(expression, x, y))
        except INVALID:
            return "invalid"

    selections = {}
    pools = {}
    scores = []
    assessments = {}
    for arm, row in fits.items():
        if row["train_sha256"] != entry["train_sha256"]:
            raise ValueError(f"{key}: wrong training matrix")
        if row["status"] == "ok":
            rows = table(portfolio_path(work, arm, key))
            pools[arm], marker, invalid = ranked(rows, row["expression"], normalize)
        else:
            rows, pools[arm], marker, invalid = [], {}, (0, "-", ""), 0
        selections[arm] = len(rows), marker, invalid
        # Identical submitted formulas get exactly one symbolic comparison per draw.
        prediction = (row["status"], normalize(row["expression"]) or row["expression"])
        if prediction in assessments:
            result = assessments[prediction].copy()
            for field in ("solver", "startup_seconds", "fit_seconds"):
                result[field] = row[field]
        else:
            result = score(row, entry, x, y, recovery)
            result["diagnostic"] = result["diagnostic"] or "-"
            assessments[prediction] = result
        scores.append(result)

    archive, cases = [], []
    # The first arm is compared to the second. Every subsequent arm uses its immediate predecessor.
    for arm, other, result in zip(arms, (arms[1], *arms[:-1]), scores, strict=True):
        count, (selected_rank, selected_family, raw), rejected = selections[arm]
        selected = normalize(raw) if selected_rank else None
        unique = pools[arm].keys() - pools[other].keys()
        passing = {expr for expr in pools[arm] if strict(expr) == 1}
        if int(selected in passing) != result["extrapolation"]:
            raise ValueError(f"{arm}/{key}: selected and portfolio extrapolations disagree")
        for expression, model in pools[arm].items():
            archive.append(dict(id=key, arm=arm, **model, selected=int(expression == selected),
                                unique_to_arm=int(expression in unique), strict=strict(expression),
                                expression=expression))
        cases.append(dict(id=key, family=entry["family"], seed=entry["seed"], arm=arm,
                          status=fits[arm]["status"], ranked=count, distinct=len(pools[arm]),
                          rejected_rows=rejected, invalid_numeric=sum(strict(e) == "invalid" for e in pools[arm]),
                          passing=len(passing), unique_to_arm=len(unique), passing_unique=len(passing & unique),
                          selected_rank=selected_rank, selected_family=selected_family,
                          selected_unique=int(selected in unique), selected_pass=result["extrapolation"]))
    return cases, scores, archive


def write_rows(output, rows):
    writer = csv.DictWriter(output, fieldnames=rows[0], delimiter="\t", lineterminator="\n")
    if output.tell() == 0:
        writer.writeheader()
    writer.writerows(rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("work", type=Path)
    parser.add_argument("--workers", type=int, default=4)
    parser.add_argument("--retrospective", action="store_true", help="replay the eight earlier development families")
    parser.add_argument("--comparison", choices=("expanded", "projected", "nested", "inner", "shared"), default="expanded")
    args = parser.parse_args()
    arms = {"expanded": ("recombined", "expanded"), "projected": ("expanded", "projected"),
            "nested": ("projected", "decimal", "nested"), "inner": ("nested", "inner"),
            "shared": ("inner", "shared")}[args.comparison]
    size = 8 if args.retrospective else (48 if args.comparison == "shared" else 64)
    fits = {arm: frozen(args.work, arm) for arm in arms}
    manifest = json.loads((args.work / "panel" / "scoring" / "manifest.json").read_text())
    pairs = Counter((entry["family"], entry["seed"]) for entry in manifest.values())
    families = {family for family, _ in pairs}
    expected = Counter((family, seed) for family in families for seed in (41871, 99173))
    if len(families) != size or pairs != expected or any(rows.keys() != manifest.keys() for rows in fits.values()):
        raise ValueError(f"expected all arms and both seeds for all {size} prespecified families")
    jobs = ((args.work, key, manifest[key], {arm: fits[arm][key] for arm in arms}) for key in sorted(manifest))
    with ProcessPoolExecutor(args.workers, initializer=initialize, initargs=(args.source,)) as pool, \
            (args.work / "availability.tsv").open("x", newline="") as cases, \
            (args.work / "scores.tsv").open("x", newline="") as scores, \
            gzip.open(args.work / "candidates.tsv.gz", "xt", newline="") as archive:
        for summaries, selected, models in pool.map(audit_draw, jobs):
            write_rows(cases, summaries)
            write_rows(scores, selected)
            if models:
                write_rows(archive, models)


if __name__ == "__main__":
    main()
