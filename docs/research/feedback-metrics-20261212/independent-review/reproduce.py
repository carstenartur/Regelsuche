#!/usr/bin/env python3
"""Reproduce the 84-case independent RMSE review, including eight 1-ULP differences.

This compares a pinned Java source with Decimal(1200) computed from exact doubles.
It does not claim that the RMSE implementation is generally correctly rounded.
Each invocation creates a new output directory and refuses to replace evidence.
"""

import argparse
import decimal
import hashlib
import json
import math
from pathlib import Path
import struct
import subprocess
import sys


EXPECTED_SOURCE = "515d93d0c0fa2491d9226c97ee4693c40d2c17c8d715a9130110a3243ba7cb74"
EXPECTED_MISMATCHES = [40, 44, 52, 56, 60, 61, 62, 65]


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def cases():
    maximum = float.fromhex("0x1.fffffffffffffp1023")
    result = []
    for count in [2, 3, 4, 8]:
        for low in range(0x28, 0x3c):
            p = float.fromhex("0x1.a827999fcef%02xp1022" % low)
            result.append(([maximum] + [0.0] * (count - 1), [-p] + [0.0] * (count - 1)))
    result += [
        ([maximum], [-math.ldexp(1.0, 970)]),
        ([maximum], [-math.nextafter(math.ldexp(1.0, 970), 0.0)]),
        ([maximum], [-math.nextafter(math.ldexp(1.0, 970), math.inf)]),
        ([maximum, maximum], [0.0, 0.0]),
    ]
    return result


def positive_bits(value):
    return struct.unpack(">Q", struct.pack(">d", value))[0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True, help="New directory; must not already exist")
    args = parser.parse_args()
    base = Path(__file__).resolve().parent
    source = base / "source" / "RootMeanSquareError.java"
    if sha256(source) != EXPECTED_SOURCE:
        raise SystemExit("Pinned RMSE source hash differs; no execution performed")
    args.output.mkdir(parents=True, exist_ok=False)
    classes = args.output / "classes"
    classes.mkdir()
    javac = args.java_home / "bin" / "javac"
    java = args.java_home / "bin" / "java"
    version = subprocess.run([str(java), "-version"], capture_output=True, text=True, check=True)
    (args.output / "java-version.txt").write_text(version.stdout + version.stderr)
    compilation = subprocess.run([
        str(javac), "-Xlint:all", "-Werror", "-d", str(classes),
        str(source), str(base / "BoundaryProbe.java"),
    ], capture_output=True, text=True)
    (args.output / "javac.stdout.txt").write_text(compilation.stdout)
    (args.output / "javac.stderr.txt").write_text(compilation.stderr)
    compilation.check_returncode()
    rows = cases()
    raw_input = "".join("\t".join([str(i), str(len(observed))]
                          + [x.hex() for x in observed] + [x.hex() for x in predicted]) + "\n"
                        for i, (observed, predicted) in enumerate(rows))
    (args.output / "java-input.tsv").write_text(raw_input)
    execution = subprocess.run([
        str(java), "-cp", str(classes), "BoundaryProbe",
    ], input=raw_input, capture_output=True, text=True, timeout=60)
    (args.output / "java-raw.stdout.tsv").write_text(execution.stdout)
    (args.output / "java-raw.stderr.txt").write_text(execution.stderr)
    execution.check_returncode()
    actual = {}
    for line in execution.stdout.splitlines():
        index, value = line.split("\t")
        actual[int(index)] = value
    if len(actual) != len(rows):
        raise SystemExit("Incomplete Java output; raw output retained")
    results = []
    with decimal.localcontext() as context:
        context.prec = 1200
        for i, (observed, predicted) in enumerate(rows):
            exact_sum = sum(((decimal.Decimal(x) - decimal.Decimal(y)) ** 2
                             for x, y in zip(observed, predicted)), decimal.Decimal(0))
            oracle = (exact_sum / decimal.Decimal(len(observed))).sqrt()
            expected = float(oracle)
            value = math.inf if actual[i] == "Infinity" else float.fromhex(actual[i])
            both_finite = math.isfinite(value) and math.isfinite(expected)
            results.append({
                "id": i,
                "count": len(observed),
                "observed_hex": [x.hex() for x in observed],
                "predicted_hex": [x.hex() for x in predicted],
                "java_raw_hex": actual[i],
                "java_python_hex": value.hex(),
                "oracle_python_hex": expected.hex(),
                "oracle_decimal_1200": str(oracle),
                "classification_equal": math.isfinite(value) == math.isfinite(expected),
                "bitwise_equal": value.hex() == expected.hex(),
                "finite_ulp_delta": positive_bits(value) - positive_bits(expected) if both_finite else None,
            })
    mismatches = [row for row in results if not row["bitwise_equal"]]
    summary = {
        "case_count": len(results),
        "finite_infinite_classification_mismatches": sum(not row["classification_equal"] for row in results),
        "bitwise_mismatches": len(mismatches),
        "bitwise_mismatch_ids": [row["id"] for row in mismatches],
        "maximum_finite_ulp_error": max(abs(row["finite_ulp_delta"]) for row in results
                                        if row["finite_ulp_delta"] is not None),
        "note": "Bounded review of overflow handling. Eight 1-ULP differences are preserved; no general correct-rounding claim.",
        "source_sha256": EXPECTED_SOURCE,
        "probe_sha256": sha256(base / "BoundaryProbe.java"),
        "reproduce_script_sha256": sha256(Path(__file__)),
        "python_version": sys.version,
        "java_home": str(args.java_home),
        "precision_decimal_digits": 1200,
    }
    (args.output / "results.json").write_text(json.dumps({"summary": summary, "cases": results}, indent=2) + "\n")
    (args.output / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
    report = ["Independent exact-double Decimal(1200) boundary comparisons: %d mismatches: %d" % (len(results), len(mismatches))]
    report.extend(str((row["id"], row["java_python_hex"], row["oracle_python_hex"])) for row in mismatches)
    report.append("Finite/Infinity classification mismatches: %d" % summary["finite_infinite_classification_mismatches"])
    report.append("Maximum finite ULP error: %d" % summary["maximum_finite_ulp_error"])
    report.append("The original exact-bit expectation fails in the eight retained cases; this is not a correct-rounding qualification.")
    report_text = "\n".join(report) + "\n"
    (args.output / "review.txt").write_text(report_text)
    print(report_text, end="")
    if summary["finite_infinite_classification_mismatches"] or summary["maximum_finite_ulp_error"] > 1:
        raise SystemExit("Unexpected numerical disagreement; all raw results retained")
    if summary["bitwise_mismatch_ids"] != EXPECTED_MISMATCHES:
        raise SystemExit("The original eight differences did not reproduce; all raw results retained")


if __name__ == "__main__":
    main()
