#!/usr/bin/env python3
"""Check the frozen relative-error selection on all Transform tasks, with per-case Linux resource limits."""
import argparse
import csv
import multiprocessing
import os
from pathlib import Path
import resource
import runpy
import signal

import numpy as np
import pyarrow.parquet as pq


def selected_rows(file, args):
    with file.open(encoding="utf-8", newline="") as stream:
        matches = [r for r in csv.DictReader(stream, delimiter="\t")
                   if (r["draw"], r["width"], r["outer"]) == (args.draw, args.width, args.outer)
                   and r["task"].startswith("lsr_transform_") and r.get("is_relative", "1") == "1"]
    selected = {r["task"]: r for r in matches}
    if len(matches) != 111 or len(selected) != len(matches):
        raise ValueError(f"expected all 111 distinct Transform selections in {file}")
    return selected


def references(directory, helper):
    cases = {}
    columns = ["instance_id", "input_vars", "gt_expression", "train_input", "test_input"]
    for file in helper["checked_shards"](directory):
        if file.parent.name != "lsr_transform" and not file.name.startswith("lsr_transform_"):
            continue
        for batch in pq.ParquetFile(file).iter_batches(batch_size=1, use_threads=False, columns=columns):
            task = batch.column("instance_id")[0].as_py()
            names = batch.column("input_vars")[0].as_py()
            matrices = [helper["as_matrix"](batch.column(c)[0]) for c in ("train_input", "test_input")]
            signs = ["positive" if all(np.all(m[:, i] > 0) for m in matrices)
                     else "negative" if all(np.all(m[:, i] < 0) for m in matrices) else "real"
                     for i in range(len(names))]
            if task in cases:
                raise ValueError(f"duplicate reference for {task}")
            cases[task] = names, signs, batch.column("gt_expression")[0].as_py()
    return cases


def worker(conn, audit, arguments, seconds, memory_mib):
    virtual_pages = int(Path("/proc/self/statm").read_text(encoding="ascii").split()[0])
    cap = virtual_pages * os.sysconf("SC_PAGE_SIZE") + memory_mib * 1024 ** 2
    resource.setrlimit(resource.RLIMIT_AS, (cap, cap))
    signal.signal(signal.SIGALRM, audit["timeout"])
    signal.alarm(seconds)
    try:
        result = audit["certify"](*arguments)
    except (TimeoutError, MemoryError, KeyError, SyntaxError, ArithmeticError, ValueError) as exc:
        result = "unconfirmed", "", type(exc).__name__ + (f": {exc}" if str(exc) else "")
    finally:
        signal.alarm(0)
    conn.send(result)
    conn.close()


def bounded_check(audit, arguments, args):
    # Fork from a single-threaded reader after all Parquet inputs have been materialized.
    ctx = multiprocessing.get_context("fork")
    receive, send = ctx.Pipe(duplex=False)
    process = ctx.Process(target=worker, args=(send, audit, arguments, args.seconds, args.memory_mib))
    with receive, send:
        process.start()
        send.close()
        try:
            if receive.poll(args.seconds + 3):
                try:
                    return receive.recv()
                except EOFError:
                    return "unconfirmed", "", "worker exited without a certificate"
            return "unconfirmed", "", "worker deadline exceeded"
        finally:
            if process.is_alive():
                process.kill()
            process.join()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run", type=Path, required=True, help="directory with examples.tsv and tasks.tsv")
    parser.add_argument("--data-dir", type=Path, required=True, help="pinned original Parquet shards")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--draw", default="41871")
    parser.add_argument("--width", default="3")
    parser.add_argument("--outer", choices=("0", "1"), default="1")
    parser.add_argument("--seconds", type=int, default=20)
    parser.add_argument("--memory-mib", type=int, default=200, help="extra virtual address space per algebra worker")
    args = parser.parse_args()
    if min(args.seconds, args.memory_mib) < 1:
        parser.error("positive resource limits required")
    audit = runpy.run_path(str(Path(__file__).with_name("audit-scientific-equation-benchmark.py")))
    helper = runpy.run_path(str(Path(__file__).with_name("prepare-scientific-equation-benchmark.py")))
    examples = selected_rows(args.run / "examples.tsv", args)
    decisions = selected_rows(args.run / "tasks.tsv", args)
    cases = references(args.data_dir, helper)
    if cases.keys() != examples.keys() or examples.keys() != decisions.keys():
        raise ValueError("reference, selection and score task IDs differ")
    rows = []
    for task in sorted(cases):
        status, ratio, detail, signs = "outside_numerical_screen", "", "", []
        if decisions[task]["relative"] == "1":
            names, signs, reference = cases[task]
            arguments = names, signs, reference, examples[task]["expression"]
            status, ratio, detail = bounded_check(audit, arguments, args)
        rows.append((args.draw, args.width, args.outer, task, status, ratio, " ".join(signs), detail or "NA"))
    with args.output.open("w", encoding="utf-8", newline="") as out:
        writer = csv.writer(out, delimiter="\t", lineterminator="\n")
        writer.writerow(("draw", "width", "outer", "task", "status", "reference_over_prediction", "input_assumptions", "detail"))
        writer.writerows(rows)


if __name__ == "__main__":
    main()
