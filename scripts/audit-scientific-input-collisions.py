#!/usr/bin/env python3
"""Check if identical external inputs require incompatible targets at 10% relative error."""
import argparse
import csv
import struct
import sys
from collections import defaultdict
from pathlib import Path

import numpy as np


def read_matrix(path):
    with path.open("rb") as stream:
        rows, columns = struct.unpack(">II", stream.read(8))
        return np.fromfile(stream, dtype=">f8").reshape(rows, columns + 1)


def audit(matrix):
    if not np.isfinite(matrix).all():
        raise ValueError("nonfinite measurement in the prepared data")
    # Exact equality on every feature, including equality of signed zeros.
    _, inverse, counts = np.unique(matrix[:, :-1], axis=0, return_inverse=True, return_counts=True)
    smallest = np.full(len(counts), np.inf)
    largest = np.full(len(counts), -np.inf)
    np.minimum.at(smallest, inverse, matrix[:, -1])
    np.maximum.at(largest, inverse, matrix[:, -1])
    differ = smallest != largest
    lo, hi = smallest[differ], largest[differ]
    # For opposite signs the optimum is prediction zero and relative error one.
    # With a zero target, prediction zero is required by the benchmark.
    distance = hi - lo
    scale = np.abs(lo) + np.abs(hi)
    return (len(matrix), int(np.count_nonzero(counts > 1)), len(lo),
            int(np.count_nonzero(10 * distance > scale)),
            float(np.max(distance / scale, initial=0)))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("data", type=Path, help="directory from prepare-scientific-equation-benchmark.py")
    data = parser.parse_args().data
    subsets = defaultdict(list)
    with (data / "manifest.tsv").open(encoding="utf-8") as manifest:
        for task in csv.DictReader(manifest, delimiter="\t"):
            filename = task["task"] + ".bin"
            matrix = read_matrix(data / "id" / filename)
            if task["ood"] == "1":
                matrix = np.vstack((matrix, read_matrix(data / "ood" / filename)))
            subsets[task["subset"]].append(audit(matrix))
    writer = csv.writer(sys.stdout, delimiter="\t", lineterminator="\n")
    writer.writerow(("subset", "tasks", "external_rows", "repeated_inputs", "different_targets",
                     "incompatible_inputs", "impossible_tasks", "max_min_relative_error"))
    for label, tasks in sorted(subsets.items()):
        rows, repeated, different, incompatible, worst = zip(*tasks)
        writer.writerow((label, len(tasks), sum(rows), sum(repeated), sum(different),
                         sum(incompatible), sum(n > 0 for n in incompatible), max(worst)))


if __name__ == "__main__":
    main()
