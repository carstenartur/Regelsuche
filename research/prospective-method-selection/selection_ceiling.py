"""Hindsight diagnostic using only the two recorded standalone outcomes at their original caps."""
import argparse
import gzip
import json
from pathlib import Path


def read(directory, name):
    path = directory / name
    return path.read_bytes() if path.is_file() else gzip.decompress((directory / (name + ".gz")).read_bytes())


def options(directory):
    candidates = []
    for name in ("NATIVE", "ORDERED"):
        data = [json.loads(line) for line in read(directory, name + ".jsonl").splitlines()]
        candidates.append(data)
    pairs = []
    for native, ordered in zip(*candidates, strict=True):
        if (native["index"], native["source"], native["cap"]) != (ordered["index"], ordered["source"], ordered["cap"]):
            raise ValueError("unaligned standalone ledgers")
        pairs.append(tuple((r["solved"], sum(r[k] for k in ("selection", "query", "replay", "audit")))
                           for r in (native, ordered)))
    return pairs


def best_before_deadline(pairs, setup, deadline):
    # After each prefix retain only the cheapest way to obtain each completion count.
    # Both options pay for the entire attempt; neither skipping nor reordering is allowed.
    costs = {0: setup}
    best = 0
    for pair in pairs:
        next_costs = {}
        for count, cost in costs.items():
            for solved, price in pair:
                new_cost = cost + price
                new_count = count + int(solved)
                if new_cost <= deadline and new_cost < next_costs.get(new_count, deadline + 1):
                    next_costs[new_count] = new_cost
        if not next_costs:
            break
        best = max(best, max(next_costs))
        costs = next_costs
    return best


def explain(directory, candidate):
    report = json.loads(read(directory, "summary.json"))
    arm = report["arms"][candidate]
    setup = sum(arm["setup"].values())
    pairs = options(directory)
    # For the whole stream, maximizing individually solved cases decomposes per case.
    full = [min(pair, key=lambda item: (not item[0], item[1])) for pair in pairs]
    return {"family": report["family"], "candidate": candidate, "cases": len(pairs),
            "actualSetup": setup, "actualByDeadline": arm["byDeadline"],
            "hindsightWithoutSetupOrDispatch": best_before_deadline(pairs, 0, report["deadline"]),
            "hindsightWithActualSetupAndFreeDispatch": best_before_deadline(pairs, setup, report["deadline"]),
            "hindsightIndividualCompletions": sum(solved for solved, _ in full),
            "hindsightWorkAtMaximumIndividualCompletionsExcludingSetup": sum(cost for _, cost in full),
            "individuallySolvedExclusivelyByNative": sum(a[0] and not b[0] for a,b in pairs),
            "individuallySolvedExclusivelyByOrder": sum(b[0] and not a[0] for a,b in pairs)}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="panel directory containing standalone and candidate ledgers")
    parser.add_argument("--candidate", default="ROUTED")
    args = parser.parse_args()
    print(json.dumps(explain(args.directory, args.candidate), indent=2))
