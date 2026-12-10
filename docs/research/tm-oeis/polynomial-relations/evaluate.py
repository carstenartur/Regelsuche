"""Prepare registered inputs or independently score complete bounded-relation forecasts."""
import argparse
import hashlib
import importlib.util
import json
import random
from collections import Counter
from pathlib import Path
from statistics import median

HERE = Path(__file__).resolve().parent
SALT = "Regelsuche-polynomial-relations-20261210/"


def load_comparison():
    spec = importlib.util.spec_from_file_location("paired_comparison", HERE.parent / "paired-diofantos" / "compare.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def prepare_controls(directory):
    directory.mkdir(parents=True, exist_ok=False)
    generator = random.Random(20261210)
    inputs, answers = [], []
    for i in range(256):
        terms = [generator.randint(-1000, 1000) for _ in range(35)]
        case = f"control-{i:03d}"
        inputs.append([case, ",".join(map(str, terms[:25]))])
        answers.append([case, case, ",".join(map(str, terms[25:]))])
    comparison = load_comparison()
    comparison.write(directory / "inputs.tsv", ["case", "prefix"], inputs)
    comparison.write(directory / "answers.tsv", ["case", "identifier", "truth"], answers)


def score(answers_path, files, output, expected_count):
    comparison = load_comparison()
    answers = comparison.read(answers_path)
    if len(answers) != expected_count or len({row["case"] for row in answers}) != expected_count:
        raise ValueError("incomplete or duplicated reference panel")
    summary, decisions = {}, []
    baseline = {}
    changed = []
    for path in files:
        predictions = comparison.read(path)
        names = {row["arm"] for row in predictions}
        if len(names) != 1 or names.intersection(summary):
            raise ValueError("mixed or duplicated solver arm")
        arm = names.pop()
        if arm not in {"radix", "polynomial", "diofantos"}:
            raise ValueError("unexpected solver arm")
        counts = Counter()
        for truth, trial in zip(answers, predictions, strict=True):
            if truth["case"] != trial["case"]:
                raise ValueError("unpaired predictions")
            state = trial["state"]
            if state == "forecast":
                values = [int(value) for value in trial["forecast"].split(",")]
                if len(values) != 10:
                    raise ValueError("partial forecast")
                state = "exact" if values == [int(value) for value in truth["truth"].split(",")] else "wrong"
            elif state not in {"abstain", "timeout", "error"} or trial["forecast"] != "-":
                raise ValueError("invalid forecast status")
            counts[state] += 1
            decisions.append([truth["identifier"], truth["case"], arm, state, truth["truth"], trial["forecast"],
                              trial["seconds"], trial["startup_seconds"]])
            if arm == "radix":
                baseline[trial["case"]] = trial["forecast"]
            elif arm == "polynomial":
                if not baseline:
                    raise ValueError("list the baseline arm before the extension")
                if trial["forecast"] != baseline[trial["case"]]:
                    changed.append({"identifier": truth["identifier"], "outcome": state})
        summary[arm] = {"count": len(predictions), "outcomes": dict(counts),
                        "median_seconds": median(float(row["seconds"]) for row in predictions),
                        "total_seconds": sum(float(row["seconds"]) for row in predictions),
                        "startup_seconds": sum(float(row["startup_seconds"]) for row in predictions)}
    if not {"radix", "polynomial"} <= summary.keys():
        raise ValueError("missing SDK comparison arm")
    summary["changed_cases"] = changed
    summary["hashes"] = {path.name: hashlib.sha256(path.read_bytes()).hexdigest() for path in [answers_path, *files]}
    output.mkdir(parents=True, exist_ok=False)
    (output / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    comparison.write(output / "decisions.tsv", ["identifier", "case", "arm", "outcome", "truth", "forecast",
                                                "seconds", "startup_seconds"], decisions)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest="action", required=True)
    prepare = actions.add_parser("prepare")
    prepare.add_argument("source", type=Path)
    prepare.add_argument("directory", type=Path)
    prepare.add_argument("--count", type=int, choices=(256, 10000), default=256)
    controls = actions.add_parser("controls")
    controls.add_argument("directory", type=Path)
    evaluate = actions.add_parser("score")
    evaluate.add_argument("answers", type=Path)
    evaluate.add_argument("output", type=Path)
    evaluate.add_argument("files", nargs="+", type=Path)
    evaluate.add_argument("--count", type=int, choices=(256, 10000), default=256)
    args = parser.parse_args()
    if args.action == "prepare":
        load_comparison().prepare(args.source, args.directory, args.count, SALT)
    elif args.action == "controls":
        prepare_controls(args.directory)
    else:
        score(args.answers, args.files, args.output, args.count)
