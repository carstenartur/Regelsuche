"""Generate and run the paired comparison from this repository's Maven build."""
from pathlib import Path
import csv
import hashlib
import json
import os
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
ARMS = ("base", "StructureReconstructionCandidates")


def main():
    if len(sys.argv) not in (2, 3) and not (len(sys.argv) == 4 and sys.argv[3] == "--development"):
        raise SystemExit("Usage: python reproduce.py OUTPUT_DIRECTORY [AUTHOR_DATA [--development] | --supplement]")
    out = Path(sys.argv[1]).resolve()
    out.mkdir(parents=True, exist_ok=False)
    env = dict(os.environ, OPENBLAS_NUM_THREADS="1")
    if sys.argv[2:] == ["--supplement"]:
        subprocess.run([sys.executable, HERE / "supplement.py"], cwd=out, env=env, check=True)
        folder = out / "supplement"
    elif len(sys.argv) >= 3:
        author = Path(sys.argv[2]).resolve()
        env["PYTHONPATH"] = os.pathsep.join(map(str, (REPO / "scripts/erbench", author / "src")))
        subprocess.run([sys.executable, HERE / "erbench_panel.py", author, *sys.argv[3:]], cwd=out, env=env, check=True)
        folder = out / ("development" if len(sys.argv) == 4 else "independent")
    else:
        subprocess.run([sys.executable, HERE / "panel.py"], cwd=out, env=env, check=True)
        folder = out / "panel"
    manifest = json.loads((folder / "manifest.json").read_text(encoding="utf-8"))
    with tempfile.TemporaryDirectory() as classes:
        modules = ("core", "extension-api", "measurement-core", "solver-ir", "validation", "egraph", "search", "math-algorithms")
        cp = os.pathsep.join([classes] + [str(REPO / ("regelsuche-" + name) / "target/classes") for name in modules])
        subprocess.run(["javac", "-proc:none", "-cp", cp, "-d", classes, HERE / "Compare.java", HERE / "Stages.java"], check=True)
        with (out / "stages.tsv").open("x", encoding="utf-8") as stages:
            lines = "".join(f"{key}\t{folder / (key + '.train')}\t{folder / (key + '.external')}\n"
                            for key in manifest)
            subprocess.run(["java", "-Xmx512m", "-XX:ActiveProcessorCount=1", "-cp", cp,
                            "de.regelsuche.math.algorithms.scientific.Stages"],
                           check=True, input=lines, text=True, stdout=stages)
        with (out / "results.tsv").open("x", encoding="utf-8", newline="") as stream:
            writer = csv.writer(stream, delimiter="\t")
            writer.writerow(["key", "arm", "status", "model", "success", "relativeRMSE",
                             "providers", "hits", "extraHits", "expression"])
            for index, (key, case) in enumerate(manifest.items()):
                paths = []
                for split in ("train", "external"):
                    path = folder / (key + "." + split)
                    if hashlib.sha256(path.read_bytes()).hexdigest() != case[split]:
                        raise ValueError(f"Data mismatch for {key}")
                    paths.append(path)
                for arm in (ARMS[::-1] if folder.name == "development" and index % 2 else ARMS):
                    cmd = ["java", "-XX:-UsePerfData", "-XX:ActiveProcessorCount=1", "-Xmx768m",
                           "-cp", cp, "Compare", *paths, arm]
                    try:
                        result = subprocess.run(cmd, check=True, timeout=45, capture_output=True, text=True)
                        fields = result.stdout.strip().splitlines()[-1].split("\t")
                    except subprocess.TimeoutExpired:
                        fields = ["TIMEOUT", "-", "false", "Infinity", "0", "0", "0", "-"]
                    writer.writerow([key, arm, *fields])
                    stream.flush()


if __name__ == "__main__":
    main()
