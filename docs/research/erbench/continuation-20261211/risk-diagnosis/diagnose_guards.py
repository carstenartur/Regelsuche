"""Check saved opaque exp-family NaN masks against the frozen native guard.

This is a numerical evaluation of a documented predicate on saved coordinates.
It does not recreate fitted models or run a benchmark. For residual_recalibration
the retained family does not independently identify its original base closure;
an exact mask match is therefore explicitly a source-consistent explanation.
"""
import argparse
import ast
import csv
import gzip
import io
import json
from pathlib import Path
import tarfile

import numpy as np

from diagnose import Arithmetic, Evidence, plain, sha


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--source", type=Path, required=True)
    p.add_argument("--archive", type=Path, required=True)
    p.add_argument("--diagnosis", type=Path, required=True)
    p.add_argument("--implementation-root", type=Path, required=True)
    p.add_argument("--output", type=Path, required=True)
    args = p.parse_args()
    if args.output.exists():
        p.error("Output must be fresh")
    evidence = Evidence(args.source)
    source_freeze = evidence.json("source/source-freeze.json")
    filename = "regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific/OuterFunctionSearch.java"
    implementation = (args.implementation_root/filename).read_bytes()
    expected = {value for path, value in source_freeze["files"].items() if path.endswith("/"+filename)}
    if expected != {sha(implementation)}:
        raise ValueError("Guard source does not match both original frozen implementations")
    prior = json.loads((args.diagnosis/"receipt.json").read_text())
    if sha((args.diagnosis/"risk_cases.json").read_bytes()) != prior["outputs"]["risk_cases.json"]:
        raise ValueError("Prior diagnostic changed")
    records = json.loads((args.diagnosis/"risk_cases.json").read_text())
    mismatches = {(r["solver"], r["id"]): r for r in records
                  if r["category"] == "OBSERVED_NONFINITE" and not r["diagnostic_nonfinite_mask_matches_native"]}
    frozen = evidence.json("study/frozen.json")
    manifest = evidence.json("study/panel/scoring/manifest.json")
    native_frozen = evidence.json("study/native-frozen.json")
    paths = {"study/"+arm+"/portfolio/"+key+".tsv.gz": (arm, key) for arm, key in mismatches}
    selected = {}
    with tarfile.open(args.archive, mode="r|gz") as archive:
        for member in archive:
            rel = member.name.split("/", 1)[1] if "/" in member.name else ""
            if rel not in paths:
                continue
            data = archive.extractfile(member).read()
            digest = sha(data)
            if digest != evidence.members[rel]["sha256"] or digest != frozen["evidence"][rel.removeprefix("study/")]:
                raise ValueError("Portfolio bytes differ from both original bindings")
            rows = list(csv.DictReader(io.StringIO(gzip.decompress(data).decode()), delimiter="\t"))
            chosen = [(i, r) for i, r in enumerate(rows, 1) if r["selected"] == "1"]
            if len(chosen) != 1:
                raise ValueError("Ambiguous selected candidate")
            arm, key = paths[rel]
            fits = {r["id"]: r for r in evidence.table("study/"+arm+".tsv", frozen["evidence"][arm+".tsv"])}
            if chosen[0][0] != int(fits[key]["selected_rank"]) or chosen[0][1]["expression"] != mismatches[(arm, key)]["expression"]:
                raise ValueError("Selected candidate does not match saved fit")
            selected[(arm, key)] = {"archive_member": rel, "sha256": digest,
                                    "selected_rank": chosen[0][0], "row": chosen[0][1]}
    if set(selected) != set(mismatches):
        raise ValueError("Missing selected portfolio")
    findings = []
    for (arm, key), record in sorted(mismatches.items()):
        entry = manifest[key]
        x, y = evidence.matrix("study/panel/scoring/"+key+".bin", entry["external_sha256"])
        rel = "native/"+arm+"/"+key+".selected.bin"
        native = evidence.vector("study/"+rel, len(y), native_frozen[rel])
        a = Arithmetic(record["expression"], x)
        a.evaluate()
        family = selected[(arm, key)]["row"]["family"]
        direct = family in ("exp_forward", "negative_exp_forward")
        if direct:
            node = a.tree.operand if isinstance(a.tree, ast.UnaryOp) else a.tree
        elif family == "residual_recalibration":
            calls = [node for node in ast.walk(a.tree) if isinstance(node, ast.Call)
                     and isinstance(node.func, ast.Name) and node.func.id == "exp"]
            node = max(calls, key=lambda n: len(list(ast.walk(n))))
        else:
            raise ValueError("Unrecognized mismatch family")
        if not (isinstance(node, ast.Call) and isinstance(node.func, ast.Name)
                and node.func.id == "exp" and len(node.args) == 1):
            raise ValueError("Missing outer exp node")
        inner = a.values[id(node.args[0])]
        exp_value = a.values[id(node)]
        bad = ~np.isfinite(native)
        inner_bad = ~np.isfinite(inner)
        underflow = np.isfinite(inner) & (exp_value == 0)
        overflow = np.isfinite(inner) & ~np.isfinite(exp_value)
        guard_bad = inner_bad | ~(exp_value > 0) | ~np.isfinite(exp_value)
        idx = int(np.flatnonzero(bad)[0])
        zero_indices = np.flatnonzero(underflow)
        if len(zero_indices):
            idx = int(zero_indices[0])
        findings.append(dict(arm=arm, id=key, task=record["task"], seed=record["seed"],
            model_family=family, outer_exp_expression=a.source(node),
            family_directly_binds_outer_exp=direct,
            conclusion="Saved native nonfinite mask exactly matches the frozen exp guard" if np.array_equal(bad, guard_bad)
                       else "Guard predicate does not fully reproduce saved native nonfinite mask",
            causal_limit=None if direct else "Residual family does not by itself prove which base closure was retained; exact predicate agreement is source-consistent, not a retained operator trace.",
            native_nonfinite_points=int(np.sum(bad)), guard_nonfinite_points=int(np.sum(guard_bad)),
            guard_mask_matches_native=bool(np.array_equal(bad, guard_bad)),
            nonfinite_inner_points=int(np.sum(inner_bad)), finite_inner_exp_underflow_points=int(np.sum(underflow)),
            finite_inner_exp_overflow_points=int(np.sum(overflow)),
            extra_native_nan_points_over_literal_arithmetic=record["diagnostic_mask_disagreement_points"],
            witness_row_zero_based=idx, witness_x=x[idx], inner_at_witness=float(inner[idx]),
            exp_at_witness=float(exp_value[idx]), native_at_witness=float(native[idx]),
            portfolio=selected[(arm, key)]))
    args.output.mkdir(parents=True, exist_ok=False)
    (args.output/"OuterFunctionSearch.java").write_bytes(implementation)
    (args.output/"guard_findings.json").write_text(json.dumps(plain(findings), indent=2, allow_nan=False)+"\n")
    (args.output/"source_files.json").write_text(json.dumps(evidence.used, indent=2)+"\n")
    receipt = {"script_sha256": sha(Path(__file__).read_bytes()), "diagnose_script_sha256": sha(Path(__file__).with_name("diagnose.py").read_bytes()),
               "implementation_sha256": sha(implementation), "numpy": np.__version__, "no_fits": True,
               "original_portfolio_members": len(selected), "prior_diagnosis_receipt_sha256": sha((args.diagnosis/"receipt.json").read_bytes()),
               "outputs": {p.name: sha(p.read_bytes()) for p in sorted(args.output.iterdir())}}
    (args.output/"receipt.json").write_text(json.dumps(receipt, indent=2)+"\n")
    for r in findings:
        print(r["arm"], r["id"], r["model_family"], "mask_match", r["guard_mask_matches_native"],
              "inner_nonfinite", r["nonfinite_inner_points"], "underflow", r["finite_inner_exp_underflow_points"],
              "overflow", r["finite_inner_exp_overflow_points"])


if __name__ == "__main__":
    main()
