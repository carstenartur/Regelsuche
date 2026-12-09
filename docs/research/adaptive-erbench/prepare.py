"""Restore exposed matrices, or generate the registered final panel after source freeze."""
import argparse
import csv
import hashlib
import io
import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

import numpy as np

from study import COUNTS, REPO, SCRIPTS, SEGMENTS, sha, source_freeze, verify, write_json
from equations import predict
from prepare import save_matrix  # imported below without the local filename collision


def archived_hashes():
    archive = REPO / "docs/research/parsimonious-selection/evidence.zip"
    result = {}
    with zipfile.ZipFile(archive) as files:
        names = [name for name in files.namelist() if name.startswith("replay/") and name.endswith("/after/shared.tsv")]
        for name in names:
            rows = csv.DictReader(io.StringIO(files.read(name).decode()), delimiter="\t")
            for row in rows:
                previous = result.setdefault(row["id"], row["train_sha256"])
                if previous != row["train_sha256"]:
                    raise ValueError("archive disagrees about a training matrix")
    if len(result) != 448:
        raise ValueError("expected all 448 archived regression hashes")
    return result


def public_panel(source, work, panel):
    ids, segments = [], []
    (work / "panel/train").mkdir(parents=True)
    for first, count in SEGMENTS[panel]:
        part = work / f"parts/{first}"
        part.parent.mkdir(exist_ok=True)
        subprocess.run([sys.executable, str(SCRIPTS / "prepare.py"), str(source), str(part),
                        "--skip-families", str(first), "--families", str(count)], check=True)
        group = []
        for path in sorted((part / "train").glob("*.bin")):
            target = work / "panel/train" / path.name
            target.hardlink_to(path)
            ids.append(path.stem)
            group.append(path.stem)
        segments.append(group)
    if panel == "regression":
        known = archived_hashes()
        if set(known) != set(ids):
            raise ValueError("regenerated regression IDs do not match archive")
        mismatches = [key for key in ids if sha(work / "panel/train" / (key + ".bin")) != known[key]]
        if mismatches:
            raise ValueError(f"{len(mismatches)} regenerated training hashes differ; stop before fits")
    if len(ids) != COUNTS[panel]:
        raise ValueError("wrong number of generated matrices")
    write_json(work / "panel.json", dict(panel=panel, ids=sorted(ids), segments=segments,
                                       upstream=str(source.resolve()), regression_hashes_verified=panel == "regression"))


LAWS = (
    "0.3+0.7*x_0-1.1*x_1+0.4*x_2", "0.2+0.6*x_0*x_1*x_2",
    "exp(0.35*x_0-0.2*x_1+0.1*x_2)", "sin(0.7*x_0-0.4*x_1+0.3*x_2)",
    "(x_0+x_1)/(2+(x_2+x_3)**2)", "(x_0+x_1)*(sin(x_0+x_1)+x_2)",
    "(1+x_0*x_1)/(3+x_0*x_0+x_1*x_1+x_2*x_2)", "1+2*x_0",
    "2+0.0001*x_0*x_1", "exp(2*x_0)", "x_0+x_1+x_2", None)


def controls(work):
    train, score = work / "panel/train", work / "parts/controls/scoring"
    train.mkdir(parents=True)
    score.mkdir(parents=True)
    manifest, segments = {}, [[], []]
    for family, law in enumerate(LAWS):
        for seed in (82041, 82073, 82103, 82129):
            rng = np.random.default_rng(seed + 104729 * family)
            x, external = rng.uniform(-1, 1, (128, 4)), rng.uniform(-2, 2, (192, 4))
            if family == 10:
                x[:, 1] = 2 * x[:, 0]
            if law is None:
                y, targets = rng.uniform(-1, 1, 128), rng.uniform(-1, 1, 192)
            else:
                y, targets = predict(law, x), predict(law, external)
            y = np.round(y, 12)
            for order, perm in enumerate(((0, 1, 2, 3), (2, 0, 3, 1))):
                key = hashlib.sha256(f"adaptive-controls/{family}/{seed}/{order}".encode()).hexdigest()[:24]
                save_matrix(train / (key + ".bin"), x[:, perm], y)
                save_matrix(score / (key + ".bin"), external[:, perm], targets)
                expression = None if law is None else re.sub(r"x_(\d)", lambda m: "x_" + str(perm.index(int(m[1]))), law)
                manifest[key] = dict(task=f"control-{family:02d}-order-{order}", family=f"control-{family:02d}",
                                     seed=seed, order=order, expression=expression,
                                     train_sha256=sha(train / (key + ".bin")))
                segments[order].append(key)
    write_json(score / "manifest.json", manifest)
    write_json(work / "panel.json", dict(panel="controls", ids=sorted(manifest), segments=segments))


def confirm_main_equivalence(source_manifest, report_path):
    report = json.loads(report_path.read_text())
    regression = report_path.parent
    plan, ids, _ = verify(regression)
    if plan["panel"] != "regression" or len(ids) != 448:
        raise ValueError("final holdout requires the complete exposed main-equivalence panel")
    if (report["baseline_revision"] != "60b093012bc27fbe1589c55eb1501ed5a52a4bd1"
            or report["source_freeze_sha256"] != sha(source_manifest)
            or report["fit_freeze_sha256"] != sha(regression / "frozen.json")):
        raise ValueError("main-equivalence report is not bound to this source and fit freeze")
    if set(report["arms"]) != {"joint", "shared"}:
        raise ValueError("both fixed profiles require an actual-main comparison")
    for arm, result in report["arms"].items():
        if result["draws"] != 448 or any(result[k] for k in
                ("changed_choices", "changed_ordered_portfolios", "incomplete_fits")):
            raise ValueError("main-equivalence failed for " + arm)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("panel", choices=COUNTS)
    parser.add_argument("work", type=Path)
    parser.add_argument("--source", type=Path)
    parser.add_argument("--source-freeze", type=Path)
    parser.add_argument("--main-equivalence", type=Path)
    args = parser.parse_args()
    if args.panel == "fresh":
        if args.source_freeze is None or args.main_equivalence is None:
            parser.error("the final 17 families require a source freeze and successful actual-main equivalence")
        source_freeze(args.source_freeze)
        confirm_main_equivalence(args.source_freeze, args.main_equivalence)
    if args.panel != "controls" and args.source is None:
        parser.error("public panels require the pinned upstream checkout")
    args.work.mkdir(parents=True, exist_ok=False)
    if args.panel == "controls":
        controls(args.work)
    else:
        public_panel(args.source, args.work, args.panel)
    print(json.dumps({"panel": args.panel, "draws": COUNTS[args.panel], "scoring_opened": False}))


if __name__ == "__main__":
    main()
