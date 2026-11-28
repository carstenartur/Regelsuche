"""Independently audit an opposite-order pair of method-selection runs."""
import argparse
from collections import Counter
import json
from pathlib import Path
import re
import runpy

from method_cases import LOCAL, RESEARCH, expected_cases, validate_split
from verify_training import verify_training

HERE = Path(__file__).resolve().parent
PRIOR = RESEARCH / "prospective-local-tactics"
CHECK = runpy.run_path(str(RESEARCH / "prospective-tactic-transfer/verify.py"))
require, read, sha = (CHECK[k] for k in ("require", "read", "sha"))
PROTOCOL = "5582e1c287b8efbacc47df27d544c012fce242890be5ec013d93cb4d95c50113"
MIXED = "efb9439d38f8f0fa4e20ce5ffbedc34fa5248519"
E = "892dcabf9fd24967009e225663940f62cc74010e"
DEADLINE = 524288
CONTROLS = ("SHARED", "NATIVE", "GREEDY", "ORDERED", "FORCE_NATIVE", "FORCE_ORDERED")
OPTIONAL = {"BUDGET_ONLY", "NO_FAILURES"}


def inputs(name, seed, train):
    if name == "F":
        cases = list(expected_cases(seed))
        validate_split(cases, [r["source"] for tasks in (train["ordering"]["lessons"], train["calibration"]["sources"])
                               for r in tasks])
        return cases
    if name == "E":
        return list(LOCAL["expected_cases"](E))
    require(name == "MIXED", "unsupported public panel")
    historical = CHECK["previous"]
    return [dict(index=i, source=s, polynomial=historical["analyze"](s)[0], m=m,
                 orientation=int(t == "D"), cap=8192, bound=17 if t == "H" else 19)
            for i, (t, m, s) in enumerate(historical["expected_cases"](MIXED))]


def paired(rows, timely, candidate, control, indices):
    """Positive and negative paired outcomes for the same sources and exact caps."""
    pairs = Counter({label + outcome: 0 for label in ("case", "deadline")
                     for outcome in ("Both", "RoutedOnly", "ControlOnly", "Neither")})
    pairs["extraRoutedWork"] = 0
    examples = {}
    for i in indices:
        routed, other = rows[candidate][i], rows[control][i]
        for label, a, b in (("case", routed["solved"], other["solved"]),
                            ("deadline", timely[candidate][i], timely[control][i])):
            outcome = "both" if (a and b) else "routedOnly" if a else "controlOnly" if b else "neither"
            name = label + outcome[0].upper() + outcome[1:]
            pairs[name] += 1
            if a != b:
                examples.setdefault(name, i)
        delta = sum(routed[k] - other[k] for k in ("selection", "query", "replay", "audit"))
        pairs["extraRoutedWork"] += delta
        if delta:
            examples.setdefault("routedCheaper" if delta < 0 else "controlCheaper", i)
    return {"counts": dict(pairs), "exampleIndices": examples}


def audit_panel(first, second, name, seed, training, challenged, registered):
    def raw(file):
        return CHECK["same_bytes"](first / name, second / name, file)

    metadata = json.loads(raw("summary.json"))
    require((metadata["family"], metadata["deadline"]) == (name, DEADLINE), "wrong panel or budget")
    wanted_seed = {"MIXED": MIXED, "E": E, "F": seed}[name]
    require(metadata["freeze"] == wanted_seed, "wrong panel freeze")
    reports = metadata["arms"]
    candidate = "CHALLENGED" if challenged else "ROUTED"
    forced = ("CHALLENGE_NATIVE", "CHALLENGE_ORDERED") if challenged else ("FORCE_NATIVE", "FORCE_ORDERED")
    controls = forced if challenged else CONTROLS
    wanted = {*controls, candidate} if challenged else {*controls, candidate, *OPTIONAL}
    require(reports.keys() == wanted, "invalid method arms")
    cases = inputs(name, seed, training)
    paths = json.loads(raw("paths.json"))
    CHECK["verify_paths"](paths, {})
    used, rows, timely, stats = set(), {}, {}, {}
    selections = json.loads(raw("choices.json"))
    for arm, report in reports.items():
        wire = raw(arm + ".jsonl")
        records = rows[arm] = [json.loads(line) for line in wire.splitlines()]
        for case, row in zip(cases, records, strict=True):
            CHECK["check_row"](arm, row, case, paths, used, set(), None)
        setup = report["setup"]
        require(all(type(v) is int and v >= 0 for v in setup.values()), "invalid setup")
        full, timely[arm] = CHECK["clock_rows"](records, sum(setup.values()), DEADLINE)
        cold, solved = sum(timely[arm]), sum(r["solved"] for r in records)
        require((full, cold, solved) == (report["fullCost"], report["byDeadline"], report["totalSolved"]),
                arm + " totals differ from row ledger")
        if name != "F" and arm == "SHARED":
            if name == "E":
                require(wire == read(PRIOR / "results/E", "SHARED.jsonl"), "published E SHARED drift")
            else:
                historical = json.loads(read(RESEARCH / "prospective-retained-tactics/results", "standalone.json"))
                require(sha(wire) == historical[name]["SHARED"]["rowSha256"], "public SHARED ledger drift")
        if name != "F" and arm in ("GREEDY", "ORDERED"):
            historical = PRIOR / ("results" if name == "E" else "development") / "ordering" / name
            require(wire == read(historical, arm + ".jsonl"), "published stock order ledger drift")
        stats[arm] = dict(byDeadline=cold, totalSolved=solved, fullCost=full, setup=setup)
        stats[arm].update({k: sum(r[k] for r in records) for k in
                           ("selection", "query", "verificationWithinQuery", "replay", "audit")})
        by_cap = {}
        for cap in sorted({r["cap"] for r in records}):
            selected = [r for r in records if r["cap"] == cap]
            by_cap[cap] = dict(cases=len(selected), solved=sum(r["solved"] for r in selected),
                               byDeadline=sum(timely[arm][r["index"]] for r in selected),
                               outsideIndividualCap=sum(not r["withinBudget"] for r in selected),
                               failedWithinCap=sum(r["withinBudget"] and not r["solved"] for r in selected),
                               selection=sum(r["selection"] for r in selected))
        stats[arm]["caps"] = by_cap
    require(used == paths.keys(), "unused primitive witness in dictionary")

    methods = selections[candidate]
    require(len(methods) == len(cases) and set(methods) <= {"SHARED", "ORDERED"}, "invalid routed choices")
    key = lambda arm: (stats[arm]["byDeadline"], -stats[arm]["fullCost"])
    best = max(key(arm) for arm in controls)
    score = key(candidate)
    decision = dict(bestControls=[a for a in controls if key(a) == best],
                    coverageWin=score[0] > best[0], workWinAtBestCoverage=score[0] == best[0] and score[1] > best[1],
                    usedBothMethods=len(set(methods)) == 2, beatsBothForced=all(score > key(a) for a in forced),
                    withinComparisonWin=score > best,
                    primaryWin=(score > best) if registered else None,
                    learnedChoiceWin=(score > best and len(set(methods)) == 2) if registered else None)
    pairs = {arm: paired(rows, timely, candidate, arm, range(len(cases))) for arm in reports if arm != candidate}
    caps = sorted({case["cap"] for case in cases})
    cap_pairs = {cap: {arm: paired(rows, timely, candidate, arm, [i for i, c in enumerate(cases) if c["cap"] == cap])
                       for arm in reports if arm != candidate} for cap in caps}
    by_method = {method: paired(rows, timely, candidate, opposite, [i for i, chosen in enumerate(methods) if chosen == method])
                 for method, opposite in (("SHARED", forced[1]), ("ORDERED", forced[0]))}
    indices = {i for comparison in [*pairs.values(), *by_method.values(),
               *(v for breakdown in cap_pairs.values() for v in breakdown.values())] for i in comparison["exampleIndices"].values()}
    examples = {i: dict(source=cases[i]["source"], cap=cases[i]["cap"], target=cases[i]["bound"], choice=methods[i])
                for i in sorted(indices)}
    return dict(cases=len(cases), distinctPrimitivePaths=len(paths), arms=stats, decisions=decision,
                choices=dict(Counter(methods)), paired=pairs, pairedByExactCap=cap_pairs,
                selectedMethodVersusOpposite=by_method, examples=examples)


def verify(first, second, panels, freeze=None, pairs_per_stream=8, challenged=False):
    require(first.resolve() != second.resolve(), "two distinct JVM runs required")
    require(sha((HERE / "protocol.md").read_bytes()) == PROTOCOL, "changed protocol")
    if "F" in panels:
        require(freeze and re.fullmatch(r"[a-f0-9]{40}", freeze), "expected complete F freeze SHA")
    training = json.loads(CHECK["same_bytes"](first, second, "training.json"))
    fit = verify_training(first, second, panels, pairs_per_stream, challenged)
    registered = pairs_per_stream == 8 and not challenged
    return {"pairsPerTrainingStream": pairs_per_stream, "registeredPrimaryCohort": registered, "budgetChallenges": challenged,
            "training": fit, "panels": {name: audit_panel(first, second, name, freeze, training, challenged, registered) for name in panels}}


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("first", type=Path)
    cli.add_argument("second", type=Path)
    cli.add_argument("panels", nargs="+", choices=("MIXED", "E", "F"))
    cli.add_argument("--freeze", help="complete public freeze SHA for F")
    cli.add_argument("--pairs-per-stream", type=int, choices=(2, 8), default=8,
                     help="8 for the main cohort, 2 for the secondary 8-pair comparison")
    cli.add_argument("--challenges", action="store_true", help="separate three-arm budget challenge comparison")
    args = cli.parse_args()
    print(json.dumps(verify(args.first, args.second, args.panels, args.freeze, args.pairs_per_stream, args.challenges), indent=2))
