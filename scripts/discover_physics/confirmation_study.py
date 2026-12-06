"""Compare actual purchases and all paired external trajectories of two frozen acquisition policies."""
import argparse
import csv
import json
from pathlib import Path

WORLDS = ("gravity", "fractional", "yukawa", "dark_matter")
ORIGINAL = (2141, 9029)
FRESH = (47623, 73147)
REPLICATION = (38851, 62497)


def study(original, fixed, adaptive, replication=None):
    groups = [(ORIGINAL, "original", original), (FRESH, "fresh", fixed)]
    required = 2 if replication else 1
    if replication:
        groups.append((REPLICATION, "replication", replication))
    for seeds, subset, reference in groups:
        for seed in seeds:
            for world in WORLDS:
                for policy in ("active", "uniform"):
                    name = f"{world}-{seed}-{policy}.json"
                    a = json.loads((adaptive / name).read_text())
                    b = json.loads((reference / name).read_text())
                    if (a["stop_nmse"] != .01 or a.get("confirmations", 1) != required
                            or b.get("stop_nmse") is not None):
                        raise ValueError("comparison does not implement the frozen threshold")
                    for key in ("world", "seed", "policy", "budget", "noise"):
                        if a[key] != b[key]:
                            raise ValueError(f"mismatched {key} in {name}")
                    buys = a["acquisitions"]
                    if len(b["acquisitions"]) != 5 or len(a["test"]) != 4 or len(b["test"]) != 4:
                        raise ValueError(f"incomplete cases in {name}")
                    for i, entry in enumerate(buys):
                        for key in ("request", "response"):
                            if entry[key] != b["acquisitions"][i][key]:
                                raise ValueError(f"nonidentical paid prefix in {name}")
                    if len(buys) < 5 and (buys[-1].get("prospective_nmse") is None
                                          or buys[-1]["prospective_nmse"] > a["stop_nmse"]):
                        raise ValueError(f"premature stop in {name}")
                    if required == 2 and len(buys) < 5:
                        pair = buys[-2:]
                        if (len(buys) != 4
                                or [r.get("confirmation_count") for r in pair] != [1, 2]
                                or [r.get("confirmation_training_buys") for r in pair] != [2, 2]
                                or any(r.get("prospective_nmse") is None or r["prospective_nmse"] > .01 for r in pair)):
                            raise ValueError(f"stop lacks two paid tests of one frozen model in {name}")
                    if required == 2 and len(buys) == 5:
                        source = Path(name).with_suffix(".py")
                        if (adaptive / source).read_bytes() != (reference / source).read_bytes():
                            raise ValueError(f"full-budget model differs from the independent refit in {name}")
                    for i, (x, y) in enumerate(zip(a["test"], b["test"]), 1):
                        yield (subset, world, seed, policy, len(buys), len(b["acquisitions"]), i,
                               x["centered_nmse"], y["centered_nmse"])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("original", "fixed", "adaptive", "output"):
        parser.add_argument(arg, type=Path)
    parser.add_argument("--two-confirmation-replication", type=Path,
                        help="fixed-budget outputs for the additional prospectively frozen seeds")
    args = parser.parse_args()
    rows = list(study(args.original, args.fixed, args.adaptive, args.two_confirmation_replication))
    with args.output.open("w", newline="") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(("subset", "world", "seed", "policy", "stop_buys", "fixed_buys", "test",
                         "stop_nmse", "fixed_nmse"))
        writer.writerows(rows)
    for subset in dict.fromkeys(r[0] for r in rows):
        for policy in ("active", "uniform"):
            selected = [r for r in rows if r[0] == subset and r[3] == policy]
            stop = [r[7] is not None and r[7] < .1 for r in selected]
            fixed = [r[8] is not None and r[8] < .1 for r in selected]
            purchases = sum(r[4] for r in selected if r[6] == 1)
            print(subset, policy, purchases, sum(stop), sum(fixed),
                  "lost", sum(y and not x for x, y in zip(stop, fixed)),
                  "gained", sum(x and not y for x, y in zip(stop, fixed)))


if __name__ == "__main__":
    main()
