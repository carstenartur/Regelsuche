"""Audit frozen historical ERBench fits; never called by the training worker."""
import argparse
import ast
import csv
import hashlib
import gzip
import json
import re
import signal
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

REPO = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(REPO / "scripts/erbench"))
from equations import predict
from external import matrix
from prepare import upstream
from score import score, timeout


def table(path):
    with path.open(newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def canonical(text):
    class Normalize(ast.NodeTransformer):
        def visit_Constant(self, node):
            if type(node.value) in (float, int):
                return ast.Constant(value=float(node.value).hex())
            return node
    return ast.dump(Normalize().visit(ast.parse(text.replace("^", "**"), mode="eval")))


def write(path, rows):
    with path.open("x", newline="") as output:
        writer = csv.DictWriter(output, fieldnames=rows[0], delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def initialize(source):
    upstream(source)
    signal.signal(signal.SIGALRM, timeout)


def symbolic(job):
    from metrics import recovery
    row, entry, path = job
    x, y = matrix(path)
    result = score(row, entry, x, y, recovery)
    return row["id"], row["solver"], {k: result[k] for k in ("recovery", "relation", "diagnostic")}


def restore_portfolios(work, old_work):
    path = work / "portfolio-deltas.json"
    if not path.exists():
        return
    delta = json.loads(path.read_text())
    if delta["schema"] != "regelsuche-erbench-portfolio-delta/v1":
        raise ValueError("unsupported portfolio delta schema")
    for key, case in delta["cases"].items():
        if not re.fullmatch("[0-9a-f]{24}", key):
            raise ValueError("invalid anonymous identifier")
        source = old_work / "shared/portfolio" / (key + ".tsv.gz")
        if digest(source) != case["baseline_archive_sha256"]:
            raise ValueError("baseline archive changed for " + key)
        with gzip.open(source, "rt", newline="") as stream:
            baseline = list(csv.DictReader(stream, delimiter="\t"))
        for arm, profile in case["profiles"].items():
            if arm not in ("shared", "translated", "recovered"):
                raise ValueError("invalid profile")
            lines = ["family\texpression\tselected\n"]
            for row in profile["rows"]:
                if len(row) == 2:
                    index, selected = row
                    if type(index) is not int or not 0 <= index < len(baseline):
                        raise ValueError("invalid baseline row")
                    row = [baseline[index]["family"], baseline[index]["expression"], selected]
                if len(row) != 3 or row[2] not in ("0", "1") or any(
                        not isinstance(value, str) or "\t" in value or "\n" in value for value in row):
                    raise ValueError("invalid reconstructed row")
                lines.append("\t".join(row) + "\n")
            content = "".join(lines).encode()
            if hashlib.sha256(content).hexdigest() != profile["sha256"]:
                raise ValueError("reconstructed portfolio hash mismatch")
            destination = work / (arm + "-portfolio") / (key + ".bin.tsv")
            destination.parent.mkdir(exist_ok=True)
            if destination.exists():
                if digest(destination) != profile["sha256"]:
                    raise ValueError("existing portfolio differs")
            else:
                with destination.open("xb") as output:
                    output.write(content)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("work", type=Path)
    parser.add_argument("panel", type=Path)
    parser.add_argument("source", type=Path)
    parser.add_argument("known", type=Path, help="Prior frozen symbolic evidence, reused only for identical input and expression")
    parser.add_argument("--arms", nargs="+", default=["shared", "translated", "recovered"])
    parser.add_argument("--workers", type=int, default=2)
    parser.add_argument("--restore-only", action="store_true", help="Reconstruct archived portfolios and verify their hashes")
    args = parser.parse_args()
    restore_portfolios(args.work, args.panel.parent)
    if args.restore_only:
        print("Portfolio reconstruction hashes verified")
        return
    manifest = json.loads((args.panel / "scoring/manifest.json").read_text())
    fits = {}
    for arm in args.arms:
        fitted = table(args.work / (arm + ".tsv"))
        fits[arm] = {r["id"]: r for r in fitted}
        if len(fitted) != len(fits[arm]):
            raise ValueError("Duplicate fitted task in " + arm)
    files = {path: digest(path) for arm in args.arms for path in
             [args.work / (arm + ".tsv"), *sorted((args.work / (arm + "-portfolio")).glob("*.tsv"))]}
    for arm, rows in fits.items():
        if set(rows) != set(manifest):
            raise ValueError("Missing or extra fitted task in " + arm)
        for key, row in rows.items():
            expected = manifest[key]["train_sha256"]
            if row["train_sha256"] != expected or digest(args.panel / "train" / (key + ".bin")) != expected:
                raise ValueError("Wrong training matrix for " + key)
    freeze = dict(solver_revision="c3867cc63e0114dc643b933ce56a92e79f26b8c5", scoring="operation-preserving exported expression",
                  files={str(p.relative_to(args.work)): h for p, h in files.items()},
                  scoring_files={str(p.relative_to(args.panel)): digest(p) for p in
                                 sorted((args.panel / "scoring").glob("*.bin"))},
                  known_symbolic_sha256=digest(args.known))
    (args.work / "frozen.json").write_text(json.dumps(freeze, indent=2) + "\n")
    known = {}
    for row in table(args.known):
        if row.get("symbolic_applicable", "1") == "1" and row.get("status") == "ok":
            key = row["id"], row["train_sha256"], canonical(row["expression"])
            known.setdefault(key, {k: row[k] for k in ("recovery", "relation", "diagnostic")})
    rows = []
    jobs = []
    pending = {}
    for key in sorted(manifest):
        x, y = matrix(args.panel / "scoring" / (key + ".bin"))
        _, train_y = matrix(args.panel / "train" / (key + ".bin"))
        scale = max(1e-12, np.max(np.abs(train_y - np.median(train_y))))
        numeric_cache = {}
        for arm in args.arms:
            fit = fits[arm][key]
            portfolio = table(args.work / (arm + "-portfolio") / (key + ".bin.tsv")) if fit["status"] == "ok" else []
            marked = [p for p in portfolio if p["selected"] == "1"]
            if portfolio and (len(marked) != 1 or marked[0]["expression"] != fit["expression"]):
                raise ValueError("Ambiguous selected rank for " + key + "/" + arm)
            for text in dict.fromkeys(p["expression"] for p in portfolio):
                if text in numeric_cache:
                    continue
                try:
                    yp = predict(text, x)
                    valid = np.isrealobj(yp) and np.isfinite(yp).all()
                    with np.errstate(all="ignore"):
                        strict = bool(valid and np.all(np.abs(yp - y) <= 1e-8 + 1e-6 * np.abs(y)))
                        residual = (yp.astype(np.longdouble) - y) / np.longdouble(scale)
                        rmse = float(np.sqrt(np.mean(np.square(residual)))) if valid else float("inf")
                    numeric_cache[text] = strict, not valid, rmse
                except (ArithmeticError, KeyError, TypeError, ValueError, SyntaxError):
                    numeric_cache[text] = False, True, float("inf")
            selected = numeric_cache.get(fit["expression"], (False, True, float("inf")))
            passing = sum(numeric_cache[text][0] for text in {p["expression"] for p in portfolio})
            row = dict(id=key, arm=arm, status=fit["status"], train_sha256=fit["train_sha256"],
                       selected=int(selected[0]), nonfinite=int(selected[1]), scaled_rmse=selected[2],
                       passing_candidates=passing, candidates=len(portfolio), fit_seconds=fit["fit_seconds"],
                       expression=fit["expression"], recovery=0, relation="unconfirmed", diagnostic="",
                       symbolic_reused=0)
            cache_key = key, fit["train_sha256"], canonical(fit["expression"]) if fit["expression"] else ""
            if cache_key in known:
                row.update(known[cache_key], symbolic_reused=1)
            elif fit["status"] == "ok":
                if cache_key not in pending:
                    pending[cache_key] = []
                    jobs.append((fit, manifest[key], args.panel / "scoring" / (key + ".bin")))
                pending[cache_key].append(row)
            rows.append(row)
    with ProcessPoolExecutor(args.workers, initializer=initialize, initargs=(args.source,)) as pool:
        for key, arm, result in pool.map(symbolic, jobs):
            fit = fits[arm][key]
            for row in pending[key, fit["train_sha256"], canonical(fit["expression"])]:
                row.update(result)
    write(args.work / "audit.tsv", rows)
    summary = {}
    for arm in args.arms:
        selected = [r for r in rows if r["arm"] == arm]
        summary[arm] = dict(cases=len(selected), numeric=sum(r["selected"] for r in selected),
                            recovery=sum(int(r["recovery"]) for r in selected),
                            identity=sum(r["relation"] == "identity" for r in selected),
                            coverage=sum(r["passing_candidates"] > 0 for r in selected),
                            nonfinite=sum(r["nonfinite"] for r in selected),
                            fit_seconds=sum(float(r["fit_seconds"]) for r in selected),
                            symbolic_reused=sum(r["symbolic_reused"] for r in selected))
    (args.work / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
    if any(digest(path) != expected for path, expected in files.items()):
        raise ValueError("Fitted evidence changed during audit")
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    main()
