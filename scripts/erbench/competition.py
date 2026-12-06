"""Import a downloaded competition bundle or assemble the organizer's submission JSON locally."""
import argparse
import csv
import hashlib
import json
from pathlib import Path

import numpy as np
from prepare import save_matrix
from score import submission_expression


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bundle", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--models", type=Path, help="assemble validated expressions from frozen predictions")
    args = parser.parse_args()
    bundle = json.loads(args.bundle.read_text())
    problems = bundle["problems"]
    if not bundle["submission_id"] or not problems or set(problems) != {str(i) for i in range(len(problems))}:
        raise ValueError("expected a submission ID and contiguous task numbers starting at zero")
    if args.models is None:
        args.output.mkdir(parents=True, exist_ok=False)
    else:
        with args.models.open() as file:
            rows = list(csv.DictReader(file, delimiter="\t"))
        models = {r["id"]: r for r in rows}
        if len(rows) != len(problems) or models.keys() != problems.keys():
            raise ValueError("expected one expression per competition problem")
    answers = []
    for i in range(len(problems)):
        task = problems[str(i)]
        x, y = np.asarray(task["X"], dtype=float), np.asarray(task["y"], dtype=float)
        if x.ndim != 2 or min(x.shape) < 1 or y.shape != (len(x),) or not all(np.isfinite(a).all() for a in (x, y)):
            raise ValueError(f"invalid observations in problem {i}")
        if args.models is None:
            save_matrix(args.output / f"{i}.bin", x, y)
        else:
            model = models[str(i)]
            key = hashlib.sha256(np.array(x.shape, dtype=">i4").tobytes() +
                                 np.column_stack((x,y)).astype(">f8").tobytes()).hexdigest()
            if model["status"] != "ok" or model["train_sha256"] != key:
                raise ValueError(f"absent or mismatched model for problem {i}")
            answers.append(submission_expression(model["expression"], x.shape[1]))
    if args.models is not None:
        with args.output.open("x") as file:
            json.dump(dict(submission_id=bundle["submission_id"], expressions=answers), file)


if __name__ == "__main__":
    main()
