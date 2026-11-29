"""Audit the frozen support-based method selector's search and proof ledgers."""
import argparse
from collections import Counter
import json
from pathlib import Path
import re

import verify_training

from verify import CHECK, DEADLINE, E, MIXED, inputs, paired, require


def audit(first, second, name, freeze, receipt):
    def same(file):
        return CHECK["same_bytes"](first / name, second / name, file)

    # This supplement learns exclusively from the 26 historical ordering lessons.
    material = {"ordering": receipt["ordering"], "calibration": {"sources": []}}
    cases = inputs(name, freeze, material)
    summary = json.loads(same("summary.json"))
    seed = {"E": E, "MIXED": MIXED, "F": freeze}[name]
    require((summary["family"], summary["freeze"], summary["deadline"]) == (name, seed, DEADLINE),
            "wrong support panel, seed or deadline")
    arms = ("SUPPORT", "SUPPORT_NATIVE", "SUPPORT_ORDERED")
    require(set(summary["arms"]) == set(arms), "wrong support controls")
    choices = json.loads(same("choices.json"))
    require(set(choices) == set(arms), "wrong support choice arms")
    paths = json.loads(same("paths.json"))
    CHECK["verify_paths"](paths, {})
    seen, rows, timely, totals = set(), {}, {}, {}
    allowed = {"SUPPORT": {"SHARED", "ORDERED"}, "SUPPORT_NATIVE": {"SHARED"}, "SUPPORT_ORDERED": {"ORDERED"}}
    for arm in arms:
        records = rows[arm] = [json.loads(line) for line in same(arm + ".jsonl").splitlines()]
        for row, case, method in zip(records, cases, choices[arm], strict=True):
            CHECK["check_row"](arm, row, case, paths, seen, set(), None)
            require(method in allowed[arm], "unexpected support method")
        report = summary["arms"][arm]
        setup = receipt["supported"]["setup"]
        require(report["setup"] == setup and all(type(v) is int and v >= 0 for v in setup.values()), "invalid support setup")
        full, timely[arm] = CHECK["clock_rows"](records, sum(setup.values()), DEADLINE)
        cold, solved = sum(timely[arm]), sum(row["solved"] for row in records)
        require((cold, solved, full) == (report["byDeadline"], report["totalSolved"], report["fullCost"]),
                "support totals differ from its ledger")
        totals[arm] = dict(byDeadline=cold, local=solved, fullCost=full, setup=setup)
        totals[arm].update({k: sum(row[k] for row in records) for k in
                            ("selection", "query", "verificationWithinQuery", "replay", "audit")})
    require(seen == paths.keys(), "unused primitive proof")
    methods = choices["SUPPORT"]
    for i, method in enumerate(methods):
        forced = rows["SUPPORT_ORDERED" if method == "ORDERED" else "SUPPORT_NATIVE"][i]
        actual = rows["SUPPORT"][i]
        require({k:v for k,v in actual.items() if k != "completedAt"} ==
                {k:v for k,v in forced.items() if k != "completedAt"}, "chosen support search differs from forced run")
    comparisons = {a: paired(rows, timely, "SUPPORT", a, range(len(cases))) for a in arms[1:]}
    by_cap = {cap: {a: paired(rows, timely, "SUPPORT", a, [c["index"] for c in cases if c["cap"] == cap])
                    for a in arms[1:]} for cap in sorted({c["cap"] for c in cases})}
    return dict(cases=len(cases), distinctPrimitivePaths=len(paths), arms=totals, choices=dict(Counter(methods)),
                paired=comparisons, pairedByExactCap=by_cap)


def verify_support_rows(first, second, panels, freeze=None):
    require(first.resolve() != second.resolve(), "two distinct support JVMs required")
    if "F" in panels:
        require(freeze and re.fullmatch("[a-f0-9]{40}", freeze), "expected full public freeze SHA")
    receipt = json.loads(CHECK["same_bytes"](first, second, "training.json"))
    fit = verify_training.verify_support(first, second, panels)
    return {"training": fit, "panels": {n: audit(first, second, n, freeze, receipt) for n in panels}}


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("first", type=Path)
    cli.add_argument("second", type=Path)
    cli.add_argument("panels", nargs="+", choices=("MIXED", "E", "F"))
    cli.add_argument("--freeze", help="complete public freeze SHA for F")
    args = cli.parse_args()
    print(json.dumps(verify_support_rows(args.first, args.second, args.panels, args.freeze), indent=2))
