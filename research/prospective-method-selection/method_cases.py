"""Reconstruct F and check its exact polynomial independently of the Java generator."""
from hashlib import sha256
from itertools import product
import json
from pathlib import Path
import re
import runpy

RESEARCH = Path(__file__).resolve().parents[1]
LOCAL = runpy.run_path(str(RESEARCH / "prospective-local-tactics" / "local_cases.py"))
analyze, read, require = (LOCAL[k] for k in ("analyze", "read", "require"))


def fixture(index, variant, active):
    gains = [f"(a+{140001+index})", "b", "c"]
    sites, reduced = [], []
    for j, (r, h, d, z) in enumerate(zip("efg", "jkl", "stu", "vwx", strict=True)):
        load, gain = f"({r}+{h})", gains[j]
        term = f"{load}*{gain}"
        reduced.append(f"({term})")
        if j in active:
            term = (f"{r}*{gain}+{h}*{gain}" if variant == 0 else
                    f"({load}*(({gain}-{d})-{z})+{load}*{z})+{load}*{d}")
        sites.append(f"({term})")

    def continuant(xs):
        x, y, z = xs
        return f"{z}*({y}*{x}-p)-q*{x}"

    # The determinant has the independent three-term expansion xyz − pz − qx.
    x, y, z = reduced
    polynomial = analyze(f"({x}*{y}*{z}-{z}*p)-{x}*q")[0]
    require(analyze(continuant(reduced))[:2] == (polynomial, 31), "invalid target for collected determinant")
    source = continuant(sites)
    require(analyze(source)[0] == polynomial, "invalid generated determinant")
    return source, polynomial


def expected_cases(seed):
    require(re.fullmatch("[a-f0-9]{40}", seed), "expected full public freeze SHA")
    def digest(text):
        return sha256(text.encode()).hexdigest()
    strata = tuple(product((1, 3), (0, 1), (256, 512, 1024, 4096)))
    for block in range(32):
        def order(s):
            return digest(f"{seed}/order/F/{block}/{s[0]}/{s[1]}/{s[2]}"), s
        for slot, (m, v, cap) in enumerate(sorted(strata, key=order)):
            i = 16*block + slot
            active = sorted(range(3), key=lambda j: (digest(f"{seed}/sites/F/{i}/{j}"), j))[:m]
            source, poly = fixture(i, v, active)
            yield dict(index=i, source=source, m=m, orientation=v, cap=cap, bound=31, polynomial=poly)


def validate_split(cases, training_sources):
    local = RESEARCH / "prospective-local-tactics"
    historic = LOCAL["QUADRATURE"]
    seen = historic["prior_signatures"](json.loads((RESEARCH / "prospective-distributive-coverage/freeze.json").read_bytes()))
    paired, retained = (RESEARCH / name for name in ("prospective-tactic-transfer", "prospective-retained-tactics"))
    archives = [(RESEARCH / "prospective-interval-transfer/results", "BASE", 1024),
                (local / "results/E", "SHARED", 256)]
    archives.extend((root / "results" / panel, "BASE", 512) for root, panels in ((paired, "AB"), (retained, "CD")) for panel in panels)
    for path, arm, size in archives:
        rows = read(path, arm + ".jsonl").splitlines()
        require(len(rows) == size, "incomplete public history")
        seen.update(historic["signature"](json.loads(row)["source"]) for row in rows)
    prior = json.loads(read(paired / "training", "training.json"))
    sources = [r["task"]["source"] for k in ("training", "gate") for r in prior[k]]
    sources.extend(r["source"] for r in prior["calibration"])
    sources.extend(r["source"] for r in json.loads(read(retained / "training", "receipt.json"))["calibrationSources"])
    for batch in json.loads(read(retained / "training", "trace-acquisition.json"))["batches"]:
        sources.extend(r["source"] for k in ("training", "gates") for r in batch[k])
    seen.update(historic["signature"](s) for s in (*sources, *training_sources))
    require(len(cases) == 512, "incomplete F")
    for case in cases:
        signature = tuple(sorted(case["polynomial"].values()))
        require(signature not in seen, "F overlaps historical, training or same-panel case")
        seen.add(signature)
