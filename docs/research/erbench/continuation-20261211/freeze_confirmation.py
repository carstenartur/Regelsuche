"""Freeze public confirmation membership without generating observations or fitting models."""
import argparse
import ast
import csv
import hashlib
import json
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[4]
sys.path.insert(0, str(ROOT / "scripts/erbench"))
from prepare import digest, shape

SALT = "erbench-translated-confirmation-20261211:"
SEEDS = (2026121201, 2026121202, 2026121203)


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def freeze(source, prior_manifest, output):
    pinned = ROOT / "docs/research/hybridsr/erbench-prequalification/initial-source-manifest.json"
    provenance = json.loads(pinned.read_text(encoding="utf-8"))
    if sha(source / "train.csv") != provenance["upstream_files"]["train.csv"]:
        raise ValueError("The public source corpus differs from the frozen author data")
    groups = {}
    with (source / "train.csv").open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream):
            family = digest("erbench-family-v1:" + shape(ast.parse(
                row["expression"].replace("^", "**"), mode="eval").body))
            if int(family, 16) % 5 == 0:
                groups.setdefault(family, []).append(row)
    if len(groups) != 1065:
        raise ValueError("The declared holdout population changed")
    previous = json.loads(prior_manifest.read_text(encoding="utf-8"))
    excluded = {entry["family"] for entry in previous.values()}
    expected = set(sorted(groups, key=lambda key: (
        digest("erbench-prequalification-20261211:" + key), key))[:256])
    if len(previous) != 768 or excluded != expected:
        raise ValueError("The previous panel is not the complete predeclared 256-family panel")
    remaining = set(groups) - excluded
    if len(remaining) != 809:
        raise ValueError("Unexpected remaining family population")
    selected = sorted(remaining, key=lambda key: (digest(SALT + key), key))[:256]
    cases = []
    for family in selected:
        representative = min(groups[family], key=lambda row: digest(row["task_ID"]))
        for seed in SEEDS:
            task = representative["task_ID"]
            cases.append({"id": digest(SALT + task + "/" + str(seed))[:24],
                          "family": family, "task": task, "seed": seed})
    if len({case["id"] for case in cases}) != 768:
        raise ValueError("Confirmation case identities are not unique")
    protocol = Path(__file__).with_name("CONFIRMATION.md")
    result = {
        "schema": "regelsuche-translated-confirmation-membership/v1",
        "candidate_product": "d6187057d41058ffcc3994156e245424524ca775",
        "candidate_profile": "translated", "candidate_provider": "none",
        "candidate_selection": "parsimonious().or(best)",
        "reference_product": "b5b450ace959abe4892fc4694d846d8ddae694df",
        "reference_profile": "joint", "upstream_revision": provenance["upstream_revision"],
        "source_sha256": sha(source / "train.csv"),
        "prior_manifest_sha256": sha(prior_manifest), "protocol_sha256": sha(protocol),
        "sampler_sha256": sha(Path(__file__)),
        "grouping_sha256": sha(ROOT / "scripts/erbench/prepare.py"),
        "holdout_families": 1065, "excluded_families": sorted(excluded),
        "remaining_families": 809, "selected_families": 256, "draws": 768,
        "seeds": SEEDS, "cases": cases,
        "observations_generated": False, "models_fitted": False,
        "executable_runtime_frozen": False, "entry_authorized": False,
        "state": "membership_and_decision_fixed; execution_and_qualification_pending",
    }
    with output.open("x", encoding="utf-8") as stream:
        json.dump(result, stream, sort_keys=True, indent=2, allow_nan=False)
        stream.write("\n")
    return {key: result[key] for key in ("selected_families", "draws", "observations_generated",
                                        "models_fitted", "executable_runtime_frozen", "entry_authorized")}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("prior_manifest", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    print(json.dumps(freeze(args.source, args.prior_manifest, args.output), sort_keys=True))


if __name__ == "__main__":
    main()
