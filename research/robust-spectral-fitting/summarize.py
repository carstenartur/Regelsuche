"""Summarize paired results from NoiseStudy.java, keeping all inf and missing outcomes."""
import csv
import math
from collections import Counter
from pathlib import Path
from statistics import median

def write(path, data):
    with Path(path).open("w") as out:
        w = csv.DictWriter(out, fieldnames=data[0], delimiter="\t", lineterminator="\n")
        w.writeheader()
        w.writerows(data)

def md(items):
    values = list(items)
    return median(values) if values else "-"

def paired(pairs):
    first, second = zip(*pairs)
    counts = Counter(("tie" if a == b or abs(a - b) <= 1e-12 else "win" if a < b else "loss")
                     for a, b in zip(first, second))
    ratio = [a / b for a, b in zip(first, second) if b > 1e-12 and math.isfinite(b)]
    return dict(n=len(first), **{k: counts[k] for k in ("win", "tie", "loss")},
                med_ratio=md(ratio), ratios=len(ratio))

def main():
    with Path("noise.tsv").open() as f:
        rows = list(csv.DictReader(f, delimiter="\t"))
    samples = {}
    for r in rows:
        key = (r["scenario"], r["law"], r["seed"], float(r["scale"]), r["order"])
        arm = r["arm"]
        assert arm not in samples.setdefault(key, {})
        r["rmse"] = float(r["rmse"])
        assert r["rmse"] >= 0
        if r["source"] != "-":
            assert r["source"] in ("MAD", "FFT", "EXACT") and float(r["sigma"]) >= 0
            assert 0 <= int(r["spikeHeavy"]) <= int(r["spikes"]) <= int(r["n"])
            assert 0 <= int(r["spikeHeavy"]) <= int(r["heavy"]) <= int(r["reduced"]) <= int(r["n"])
        samples[key][arm] = r
    primary = {k: v for k, v in samples.items() if k[-2:] == (1, "ordered")}
    assert len(primary) == 192 and len(samples) == 240 and len(rows) == 960
    groups = list(dict.fromkeys(k[0] for k in primary))
    summary, comparisons, checks = [], [], []
    for case in groups + ["ALL"]:
        group = [v for k, v in primary.items() if case in (k[0], "ALL")]
        assert len(group) == (192 if case == "ALL" else 24)
        for arm in ("LS", "MAD", "AUTO", "STANDARD", "ROBUST"):
            rs = [v[arm] for v in group if arm in v]
            assert len(rs) == len(group) // (2 if arm in ("STANDARD", "ROBUST") else 1)
            item = dict(scenario=case, arm=arm, n=len(rs), missing=sum(not math.isfinite(r["rmse"]) for r in rs),
                        median_rmse=md(r["rmse"] for r in rs), max_rmse=max(r["rmse"] for r in rs))
            for source in ("FFT", "MAD", "EXACT"):
                item[source] = sum(r["source"] == source for r in rs)
            for field in ("n", "reduced", "heavy", "spikes", "spikeHeavy"):
                item["points" if field == "n" else field] = sum(int(r[field]) for r in rs if r[field] != "-")
            scales = [float(r["sigma"]) for r in rs if r["sigma"] != "-"]
            item["median_sigma"] = md(scales)
            item["scale_mare"] = md(abs(x/.02 - 1) for x in scales) if case == "WHITE" else "-"
            summary.append(item)
        for a,b in (("MAD","LS"),("AUTO","LS"),("AUTO","MAD"),("FFT_ONLY","MAD"),("ROBUST","STANDARD")):
            pairs = [(v["AUTO" if a=="FFT_ONLY" else a]["rmse"], v[b]["rmse"]) for v in group
                     if (a in v or (a=="FFT_ONLY" and v["AUTO"]["source"]=="FFT"))]
            if pairs:
                comparisons.append(dict(scenario=case, first=a, second=b, **paired(pairs)))
    for k,v in samples.items():
        if k in primary:
            continue
        base = primary[(*k[:3],1,"ordered")]
        for arm,r in v.items():
            previous = base[arm]
            checks.append(dict(scenario=k[0],law=k[1],seed=k[2],scale=k[3],order=k[4],arm=arm,
                               absolute_rmse_delta=abs(r["rmse"]-previous["rmse"]),
                               source_changed=int(r["source"]!=previous["source"]),
                               family_changed=int(r["family"]!=previous["family"])))
    write("summary.tsv", summary)
    write("pairs.tsv", comparisons)
    write("sensitivity.tsv", checks)
    for r in summary:
        if r["scenario"] in ("WHITE", "ALL"):
            print(r)
    for r in comparisons:
        if r["first"] == "AUTO" and r["second"] == "MAD" or r["scenario"] == "ALL":
            print(r)
    for arm in ("LS", "MAD", "AUTO", "STANDARD", "ROBUST"):
        subset = [r for r in checks if r["arm"] == arm]
        print(arm, "sensitivity maximum error shift", max(r["absolute_rmse_delta"] for r in subset),
              "source changes", sum(r["source_changed"] for r in subset),
              "family changes", sum(r["family_changed"] for r in subset))

if __name__ == "__main__":
    main()
