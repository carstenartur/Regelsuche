"""Prepare anonymous train matrices and a physically separate scoring directory."""
import argparse
import ast
import csv
import hashlib
import json
import subprocess
import sys
from pathlib import Path

import numpy as np

REVISION = "95bf15c27de68c3f170ca6140d2e4a811c60344f"


def digest(text):
    return hashlib.sha256(text.encode()).hexdigest()


def shape(node):
    """Coefficient- and column-name-blind syntactic families, including commutativity."""
    if isinstance(node, ast.Constant) or isinstance(node, ast.Name) and node.id in ("pi", "E"):
        return "k"
    if isinstance(node, ast.Name) and node.id.startswith("x_"):
        return "x"
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, ast.USub):
        return shape(node.operand)
    if isinstance(node, ast.Call) and isinstance(node.func, ast.Name) and not node.keywords:
        return node.func.id + "(" + ",".join(shape(a) for a in node.args) + ")"
    if isinstance(node, ast.BinOp):
        if isinstance(node.op, (ast.Add, ast.Sub, ast.Mult)):
            operators = (ast.Mult,) if isinstance(node.op, ast.Mult) else (ast.Add, ast.Sub)
            def terms(part):
                if isinstance(part, ast.BinOp) and isinstance(part.op, operators):
                    return terms(part.left) + terms(part.right)
                value = shape(part)
                return [] if value == "k" else [value]
            parts = sorted(terms(node))
            if len(parts) < 2:
                return parts[0] if parts else "k"
            return ("mul" if isinstance(node.op, ast.Mult) else "add") + str(tuple(parts))
        return f"{type(node.op).__name__}({shape(node.left)},{shape(node.right)})"
    raise ValueError(ast.dump(node))


def upstream(path):
    revision = subprocess.check_output(["git", "-C", path, "rev-parse", "HEAD"], text=True).strip()
    if revision != REVISION or subprocess.check_output(["git", "-C", path, "status", "--porcelain", "--untracked-files=no"]):
        raise ValueError("ERBench requires an unmodified checkout at " + REVISION)
    sys.path.insert(0, str(path.resolve() / "src"))


def save_matrix(path, x, y):
    with path.open("xb") as out:
        out.write(np.array(x.shape, dtype=">i4").tobytes())
        out.write(np.column_stack((x, y)).astype(">f8").tobytes())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--families", type=int, default=8)
    parser.add_argument("--skip-families", type=int, default=0, help="skip this many whole families in digest order")
    parser.add_argument("--split", choices=("development", "holdout"), default="holdout")
    args = parser.parse_args()
    upstream(args.source)
    from benchmark import generate_problems
    groups = {}
    with (args.source / "train.csv").open() as stream:
        for row in csv.DictReader(stream):
            key = digest("erbench-family-v1:" + shape(ast.parse(row["expression"].replace("^", "**"), mode="eval").body))
            if (int(key, 16) % 5 == 0) == (args.split == "holdout"):
                groups.setdefault(key, []).append(row)
    if args.skip_families < 0 or not 1 <= args.families <= len(groups) - args.skip_families:
        parser.error("requested number of families is outside this split")
    args.output.mkdir(parents=True, exist_ok=False)
    train = args.output / "train"
    score = args.output / "scoring"
    train.mkdir()
    score.mkdir()
    manifest = {}
    for key in sorted(groups)[args.skip_families:args.skip_families + args.families]:
        row = min(groups[key], key=lambda r: digest(r["task_ID"]))
        for seed in (41871, 99173):
            name = digest(f'{row["task_ID"]}/{seed}')[:24]
            np.random.seed((int(key[:8], 16) + seed) % 2**32)
            spec = dict(expression=row["expression"], support=ast.literal_eval(row["support"]), dtype=row["dtype"])
            problem, = generate_problems([spec], [64], 0., [.5], verbose=False)
            save_matrix(train / (name + ".bin"), problem["X"], problem["y"])
            save_matrix(score / (name + ".bin"), problem["X_eval"], problem["y_eval"])
            manifest[name] = dict(task=row["task_ID"], family=key, seed=seed, expression=problem["expression"],
                                  train_sha256=hashlib.sha256((train / (name + ".bin")).read_bytes()).hexdigest())
    (score / "manifest.json").write_text(json.dumps(manifest, sort_keys=True, indent=2) + "\n")


if __name__ == "__main__":
    main()
