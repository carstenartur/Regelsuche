"""Run with Python 3.10+ and Java 25: python3 replay_noise.py COMPILED_REPO NEW_DIRECTORY."""
import csv
import hashlib
import math
from pathlib import Path
from statistics import median
import subprocess
import sys
import zipfile


def driver(study):
    original = (study / "NoiseStudy.java").read_bytes()
    if hashlib.sha256(original).hexdigest() != "784ba2561a8644e919ad2c6cf2200a4c00361338858ee5c281e78c3b79e99f91":
        raise ValueError("The reference driver differs from PR #1584.")
    source = original.decode()
    patches = [
        ('import java.util.ArrayList;', 'import de.regelsuche.math.algorithms.scientific.TransientEquationFit;\nimport java.util.ArrayList;'),
        ('"STANDARD", "ROBUST"', '"STANDARD", "ROBUST", "EVENT_FIT", "EVENT_SEARCH"'),
        ('if (arm.equals("LS")) {', '''int offered = -1;
            if (arm.equals("EVENT_FIT")) {
                var eventResult = TransientEquationFit.fit(x, y, 0, terms).orElse(null);
                fit = eventResult == null ? null : eventResult.fit();
                offered = eventResult == null ? 0 : eventResult.events().size();
                model = fit == null ? null : fit.model();
            } else if (arm.equals("LS")) {'''),
        ('var options = EquationSearchOptions.standard();', '''var options = EquationSearchOptions.standard();
                if (arm.equals("EVENT_SEARCH")) options = options.withTransientFitting();'''),
        ('model = result.parsimonious()', '''if (arm.equals("EVENT_SEARCH")) offered = (int) result.ranked().stream()
                        .filter(r -> r.model().family().startsWith("robust_transient")).count();
                model = result.parsimonious()'''),
        ('report(s, rows, arm, model, fit);', '''report(s, rows, arm, model, fit);
            int central = 0, heavy = 0;
            double error = Double.NaN;
            if (s.scenario() == Case.TRANSIENT) {
                if (model != null) error = Math.abs(model.predict(new double[]{.22}) / s.scale() - signal(s, .22));
                var w = fit == null ? null : fit.weights();
                for (int i = 0; w != null && i < w.length; i++) {
                    if (Math.abs(rows.get(i).time() - .22) <= .036) {
                        central++;
                        if (w[i] < .25) heavy++;
                    }
                }
            }
            System.out.println("\\t" + offered + "\\t" + central + "\\t" + heavy + "\\t" + error);'''),
        ('System.out.println(String.join', 'System.out.print(String.join'),
        ('heavy\\tspikeHeavy");', 'heavy\\tspikeHeavy\\toffered\\tcentral\\tcentralHeavy\\tpeakError");')
    ]
    for before, after in patches:
        if source.count(before) != 1:
            raise ValueError(before)
        source = source.replace(before, after)
    return source


def summarize(rows, path):
    groups = {}
    for r in rows:
        key = tuple(r[k] for k in ("law", "scenario", "seed", "scale", "order"))
        if r["arm"] in groups.setdefault(key, {}):
            raise ValueError("Duplicate row")
        groups[key][r["arm"]] = r
    primary = {k: v for k, v in groups.items() if k[3:] == ("1.0", "ordered")}
    if len(primary) != 192 or len(groups) != 240 or len(rows) != 1320:
        raise ValueError("Incomplete replay")
    summary = []
    for arm, before in (("EVENT_FIT", "AUTO"), ("EVENT_SEARCH", "ROBUST")):
        for case in sorted({k[1] for k in primary}) + ["ALL"]:
            for law in (["ALL", "QUADRATIC", "HARMONIC"] if case == "TRANSIENT" and arm == "EVENT_FIT" else ["ALL"]):
                pairs = [(r[before], r[arm]) for k, r in primary.items() if before in r
                         and case in (k[1], "ALL") and law in (k[0], "ALL")]
                left, right = zip(*pairs)
                diff = [float(b["rmse"]) - float(a["rmse"]) for a, b in pairs]
                def metrics(rs):
                    return median(float(r["rmse"]) for r in rs)
                summary.append(dict(case=case, law=law, arm=arm, n=len(pairs), before=metrics(left), after=metrics(right),
                    offered=sum(int(r["offered"]) > 0 for r in right),
                    selected=sum(r["family"].startswith("robust_transient") for r in right),
                    wins=sum(d < -1e-12 for d in diff), ties=sum(abs(d) <= 1e-12 for d in diff),
                    losses=sum(d > 1e-12 for d in diff), missing=sum(not math.isfinite(float(r["rmse"])) for r in right),
                    peak_before=median(float(r["peakError"]) for r in left) if case == "TRANSIENT" else "-",
                    peak_after=median(float(r["peakError"]) for r in right) if case == "TRANSIENT" else "-",
                    central=sum(int(r["central"]) for r in right), heavy_before=sum(int(r["centralHeavy"]) for r in left),
                    heavy_after=sum(int(r["centralHeavy"]) for r in right), spikes=sum(int(r["spikes"]) for r in right),
                    spikes_under_quarter=sum(int(r["spikeHeavy"]) for r in right) if arm == "EVENT_FIT" else "-"))
        shifts = [abs(float(r[arm]["rmse"]) - float(primary[(*k[:3], "1.0", "ordered")][arm]["rmse"]))
                  for k, r in groups.items() if k not in primary and arm in r]
        print(arm, "additional checks", len(shifts), "maximum RMSE shift", max(shifts))
    with path.open("w") as stream:
        writer = csv.DictWriter(stream, fieldnames=summary[0].keys(), delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(summary)


def replay(repo, out):
    study = repo / "docs/research/robust-spectral-fitting"
    out.mkdir()
    java = out / "NoiseStudy.java"
    java.write_text(driver(study))
    classes = ":".join(str(p) for p in sorted(repo.glob("*/target/classes")))
    raw = out / "replay.tsv"
    with raw.open("wb") as stream:
        subprocess.run(["java", "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp", classes, str(java)],
                       stdout=stream, check=True)
    records = raw.read_bytes().splitlines()
    reference = b"".join(b"\t".join(r.split(b"\t")[:-4]) + b"\n" for r in records
                         if r.split(b"\t")[5] not in (b"EVENT_FIT", b"EVENT_SEARCH"))
    with zipfile.ZipFile(study / "evidence.zip") as archive:
        if reference != archive.read("noise.tsv"):
            raise ValueError("The 960 reference results differ from the original study.")
    print("Original rows reproduced exactly", hashlib.sha256(reference).hexdigest())
    with raw.open() as stream:
        summarize(list(csv.DictReader(stream, delimiter="\t")), out / "replay-summary.tsv")
    with zipfile.ZipFile(out / "replay.zip", "x") as archive:
        for path in (raw, out / "replay-summary.tsv"):
            archive.writestr(zipfile.ZipInfo(path.name, (2026, 12, 9, 0, 0, 0)), path.read_bytes(),
                             compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)


if __name__ == "__main__":
    replay(Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve())
