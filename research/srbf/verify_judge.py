"""Check the worker's sign spelling with the real srbf reader and judge engine.

Run in the separate framework environment, with the installed estimator module
on PYTHONPATH. --engine names the unchanged installed engine config; no assets
or model weights are installed by this script.
"""

import argparse
import hashlib
import importlib.metadata
import json
from pathlib import Path

import numpy as np
from simplipy import SimpliPyEngine
from srbf.candidates import evaluate_prefix, read_expression

from worker import _judge_expression


def signum(values):
    """Independent Math.signum oracle, including signed zeros and NaN."""
    answer = np.copysign(np.ones_like(values), values)
    return np.where((values == 0) | np.isnan(values), values, answer)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--engine", type=Path, required=True)
    args = parser.parse_args()
    engine = SimpliPyEngine.load(str(args.engine), install=False)
    # Every binary exponent from the smallest subnormal through the largest
    # normal power of two, plus both zero signs and special/domain boundaries.
    positive = np.ldexp(np.ones(2098), np.arange(-1074, 1024))
    values = np.concatenate((-positive, positive, np.array([
        -np.inf, np.inf, np.nan, -0.0, 0.0, -np.finfo(float).max, np.finfo(float).max,
        np.nextafter(1.0, 0.0), 1.0, np.nextafter(1.0, np.inf), -0.1, 0.1])))
    with np.errstate(all="ignore"):
        cases = {
            "sign(x1)": signum(values),
            "sign(sign(x1))": signum(values),
            "sign(x1-1.0)": signum(values-1.0),
            "1.0/sign(x1)": 1.0/signum(values),
            "sign(x1)*(Abs(x1)**0.5)": signum(values)*np.sqrt(np.abs(values)),
        }
    results = []
    for source, expected in cases.items():
        spelled = _judge_expression(source)
        prefix = read_expression(engine, spelled, ["x1"])
        actual = evaluate_prefix(engine, prefix, ["x1"], values[:, None])[0].reshape(-1)
        np.testing.assert_equal(actual, expected)
        finite_or_infinite = ~np.isnan(expected)
        np.testing.assert_array_equal(np.signbit(actual[finite_or_infinite]),
                                      np.signbit(expected[finite_or_infinite]))
        results.append({"source": source, "spelling": spelled, "points": len(values),
                        "equal_including_signed_zero": True})
    print(json.dumps({
        "status": "passed", "srbf_version": importlib.metadata.version("srbf"),
        "simplipy_version": importlib.metadata.version("simplipy"),
        "engine_config_sha256": hashlib.sha256(args.engine.read_bytes()).hexdigest(),
        "cases": results,
    }, indent=2))


if __name__ == "__main__":
    main()
