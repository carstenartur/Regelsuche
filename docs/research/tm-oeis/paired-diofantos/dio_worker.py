"""Run the pinned original Diofantos search and forecast on prefixes from standard input."""
import contextlib
import hashlib
import os
import sys
from pathlib import Path

import pandas as pd

SOURCE_HASHES = {
    "exact_ed.py": "1bfc4e8317dc737c36254695b34e1ecdd13ff0f68f3d0722acd1b7b135747086",
    "diophantine_solver.py": "64f03402026d49feb85108327ba8e80fd99ed47a3a0886d2f4792023d4ac54d5",
}


def load_source(root):
    for filename, digest in SOURCE_HASHES.items():
        if hashlib.sha256((root / filename).read_bytes()).hexdigest() != digest:
            raise ValueError("unexpected Diofantos source: " + filename)
    sys.path.insert(0, str(root.resolve()))
    import exact_ed
    return exact_ed


def forecast(solver, prefix, placeholder=0, horizon=10):
    if len(prefix) != 25:
        raise ValueError("expected 25 terms")
    train = pd.DataFrame({"q": prefix}, dtype=object)
    with open(os.devnull, "w") as discard, contextlib.redirect_stdout(discard):
        coefs, (terms, _, _), _, _, _ = solver.increasing_eed(
            solver.exact_ed, "q", train, verbosity=0, d_max=3, max_order=10, ground_truth=False,
            n_of_terms=25, library="n", start_order=0)
        if not len(coefs):
            return "-"
        length_only = pd.DataFrame({"q": prefix + [placeholder] * horizon}, dtype=object)
        _, predicted, _ = solver.check_eq_man(coefs, "q", length_only, n_of_terms=25 + horizon, header=False, solution_ref=terms)
    if len(predicted) != 25 + horizon or any(int(term) != term for term in predicted[25:]):
        raise ValueError("invalid forecast")
    return ",".join(str(int(term)) for term in predicted[25:])


if __name__ == "__main__":
    source = load_source(Path(sys.argv[1]))
    print("ready", flush=True)
    for line in sys.stdin:
        print(forecast(source, [int(term) for term in line.strip().split(",")]), flush=True)
