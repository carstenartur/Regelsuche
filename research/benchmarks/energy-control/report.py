"""Validate all paired weeks and write summary.csv independently of row order or timings."""
import csv
from decimal import Decimal
from itertools import product
from statistics import median

KEY = "area history unit start method".split()
METRICS = "costEur billEur gridKwh exportKwh curtailedKwh throughputKwh".split()
RESULT = METRICS + "meanC violations endState transitions".split()
METHODS = "BASIC SMART EXACT GRID CEM RULE".split()
DATES = {"HEAT": "01-08 01-15 01-22 01-29 02-05 02-12 11-12 11-19 11-26 12-03 12-10 12-17".split(),
         "PV": [f"{month:02}-08" for month in range(1, 13)]}
GROUPS = list(product(DATES, ("1", "3")))
CASES = {a: list(product("123", ["2017-" + d for d in dates])) for a, dates in DATES.items()}
EXPECTED = {(a, h, u, d, m) for a, h in GROUPS for u, d in CASES[a] for m in METHODS}
EPS = Decimal("1e-7")


def read(path, fields, expected=EXPECTED):
    rows = {}
    with open(path, newline="", encoding="utf-8") as file:
        source = csv.DictReader(file)
        if source.fieldnames != KEY + fields:
            raise ValueError(f"{path} unexpected columns {source.fieldnames}")
        for row in source:
            key = tuple(row[k] for k in KEY)
            if None in row or key not in expected or key in rows:
                raise ValueError(f"{path} unexpected or repeated case {key}")
            if fields == RESULT and key[0] == "PV" and row["meanC"] != "":
                raise ValueError(f"PV temperature at {key}")
            data = {k: Decimal(row[k]) for k in fields if k != "meanC" or key[0] == "HEAT"}
            if not all(v.is_finite() for v in data.values()):
                raise ValueError(f"nonfinite data at {key}")
            if fields == RESULT:
                budget = 5904 * 168 if key[-1] in ("GRID", "CEM", "RULE") else 0
                if data["violations"] or data["transitions"] != budget:
                    raise ValueError(f"constraint or budget violation at {key}")
                if not 0 <= data["endState"] <= 1 or not 20 <= data.get("meanC", 21) <= 22:
                    raise ValueError(f"state or temperature out of bounds at {key}")
                if any(data[k] < 0 for k in METRICS[2:]):
                    raise ValueError(f"negative energy at {key}")
            elif not 0 <= data["cpuMs"] <= 6000:
                raise ValueError(f"CPU outside budget at {key}")
            rows[key] = data
    if missing := expected - rows.keys():
        raise ValueError(f"{path} missing {len(missing)} cases including {min(missing)}")
    return rows


def compare_ties(primary):
    arms = ["SELF", "EXACT", "GRID", "RULE"]
    expected = {("PV", h, u, d[:-2] + day, m) for h in ("1", "3") for u, d in CASES["PV"]
                for day in ("08", "22") for m in arms if day == "22" or m == "SELF"}
    results = primary | read("ties.csv", RESULT, expected)
    read("ties-timing.csv", ["cpuMs"], expected)
    with open("ties-summary.csv", "w", newline="", encoding="utf-8") as out:
        writer = csv.writer(out, lineterminator="\n")
        writer.writerow(["day", "history", "method"] + METRICS + ["wins", "ties", "losses"])
        for day, h, method in product(("08", "22"), ("1", "3"), arms):
            keys = [("PV", h, u, d[:-2] + day, method) for u, d in CASES["PV"]]
            savings = [results[k]["costEur"] - results[k[:-1] + ("RULE",)]["costEur"] for k in keys]
            w, l = sum(s > EPS for s in savings), sum(s < -EPS for s in savings)
            sums = [sum(results[k][field] for k in keys) for field in METRICS]
            writer.writerow([day, h, method] + [f"{v:.9f}" for v in sums] + [w, len(keys) - w - l, l])
            print(f"PV day {day} history {h} {method:5} {sums[0]:10.4f} EUR, RULE {w}/{len(keys)-w-l}/{l}")


def main():
    results = read("results.csv", RESULT)
    timing = read("timing.csv", ["cpuMs"])
    print("Area History Method  Cost EUR   Saving vs method EUR   RULE W/T/L   CPU median/max ms per week")
    with open("summary.csv", "w", newline="", encoding="utf-8") as out:
        writer = csv.writer(out, lineterminator="\n")
        writer.writerow(["area", "history", "method"] + METRICS +
                        "meanC violations wins ties losses worstExcessEur bestSavingEur".split())
        for area, history in GROUPS:
            totals = {}
            for method in METHODS:
                keys = [(area, history, u, d, method) for u, d in CASES[area]]
                rows = [results[k] for k in keys]
                cpu = [timing[k]["cpuMs"] for k in keys]
                savings = [results[k]["costEur"] - results[k[:-1] + ("RULE",)]["costEur"] for k in keys]
                wins, losses = sum(s > EPS for s in savings), sum(s < -EPS for s in savings)
                ties = len(rows) - wins - losses
                excess = -min(savings) if losses else Decimal(0)
                best = max(savings) if wins else Decimal(0)
                sums = [sum(r[field] for r in rows) for field in METRICS]
                totals[method] = sums[0]
                temp = sum(r.get("meanC", 0) for r in rows) / len(rows) if area == "HEAT" else None
                writer.writerow([area, history, method] + [f"{v:.9f}" for v in sums] +
                                ["" if temp is None else f"{temp:.9f}", 0, wins, ties, losses,
                                 f"{excess:.9f}", f"{best:.9f}"])
                print(f"{area:4} {history:^7} {method:5} {sums[0]:10.4f} {sum(savings):+18.4f}"
                      f"          {wins:2}/{ties:2}/{losses:2}   {median(cpu):9.3f}/{max(cpu):.3f}")
            if area == "PV":
                # Post-hoc sensitivity excluding weeks with imputed meter endpoints
                # or corrected negative demand, including the 72 h forecast history.
                for method in ("RULE", "GRID"):
                    costs = [results[(area, history, u, d, method)]["costEur"]
                             for u, d in CASES[area] if d[5:7] not in ("01", "03", "05", "12")]
                    print(f"PV sensitivity {method} {len(costs)} weeks {sum(costs):.6f} EUR")
            leader = min((m for m in METHODS if m != "RULE"), key=totals.get)
            print(f"Best comparator {leader}, RULE minus {leader} "
                  f"{totals['RULE'] - totals[leader]:+.6f} EUR")

    compare_ties(results)


if __name__ == "__main__":
    main()
