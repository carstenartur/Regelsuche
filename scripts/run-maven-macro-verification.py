"""Run the frozen macro protocols inside the offline Maven verification worker."""

import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
from zipfile import ZipFile


DATA = Path("research/benchmarks/candidate-independent")
SOURCE = DATA / "benchmark-source.json"
RECEIPT = DATA / "corpus-freeze-receipt.json"
INPUTS = ["--corpus", DATA / "case-corpus.json", "--profile", DATA / "macro-primitives.json"]
BENCHMARK = ["--benchmark-source", SOURCE, *INPUTS, "--freeze-receipt", RECEIPT]
RUNNERS = Path("app/src/main/java/de/regelsuche/benchmark")
OUT = Path("macro-reports")
BATCH = "candidate-independent-reusable-macro-batch"
STREAM = "downstream-task-stream"
UTILITY = "paired-task-utility"
PANEL = "macro-candidate-panel"


def invoke(*command, **kwargs):
    subprocess.run(command, check=True, timeout=360, **kwargs)


def script(name, *args):
    invoke("python", "-B", f"scripts/{name}.py", *args)


def schema(name):
    return f"docs/schemas/regelsuche-{name}-v1.schema.json"


def verify(name, *args, protocol=None):
    target = OUT / name / "verification"
    script(f"verify-{name}", *args, "--report-directory", target)
    report = json.loads((target / "verification.json").read_bytes())
    if (report.get("schema") != f"regelsuche.{protocol or name}-verification/v1"
            or report.get("publicationAuthorized") is not False
            or not any(report.get(k) for k in ("negativeCases", "verifiedMutations", "mutationTests"))):
        raise ValueError(f"invalid or incomplete verifier receipt for {name}")


def frozen_inputs():
    name = "candidate-independent-execution-foundation"
    first, second = OUT / name / "first", OUT / name / "second"
    for path in (first, second):
        script(f"generate-{name}", "--source", SOURCE, "--output", path,
               "--repository-revision", "WORKTREE")
    verify(name, "--repository-root", ".", "--first", first, "--second", second)
    verify("candidate-independent-case-corpus", "--repository-root", ".",
           protocol="candidate-independent-corpus-freeze")


def downstream():
    generator = f"generate-{STREAM}"
    inputs = [*INPUTS, "--receipt", RECEIPT]
    first, second = (OUT / STREAM / run / "stream.json" for run in ("first", "second"))
    for path in (first, second):
        script(generator, *inputs, "--repository-revision", "WORKTREE", "--output", path)
    verify(STREAM, "--generator", f"scripts/{generator}.py", "--first-stream", first,
           "--second-stream", second, *inputs, "--schema", schema(STREAM))
    return ["--downstream-stream", first]


def paired(name, runner, java_args, verification_args):
    first, second = (OUT / name / run / "run.json" for run in ("first", "second"))
    for path in (first, second):
        path.parent.mkdir(parents=True)
        raw = path.with_name("raw-run.json")
        invoke("java", "-Xmx768m", "-cp", "runtime/*", f"de.regelsuche.benchmark.{runner}",
               *java_args, "--repository-revision", "WORKTREE", "--output", raw)
        script("canonicalize-json-file", "--input", raw, "--output", path)
    if first.read_bytes() != second.read_bytes():
        raise ValueError(f"non-repeatable {name}")
    verify(name, "--first", first, "--second", second, *verification_args)
    return first


def packaged_runtime(version):
    """Use only the application and libraries delivered in this reactor's distribution."""
    directory = Path("runtime")
    directory.mkdir()
    prefix = f"regelsuche-{version}/"
    with ZipFile("distribution.zip") as archive:
        for member in archive.infolist():
            if not member.filename.startswith(prefix):
                continue
            name = member.filename[len(prefix):]
            if name != "regelsuche.jar" and not (name.startswith("lib/") and name.endswith(".jar")
                                                  and name.count("/") == 1):
                continue
            with archive.open(member) as source, (directory / Path(name).name).open("xb") as target:
                shutil.copyfileobj(source, target)
    if not (directory / "regelsuche.jar").is_file() or len(list(directory.glob("*.jar"))) < 2:
        raise ValueError("application or runtime libraries missing")


def run():
    OUT.mkdir()
    frozen_inputs()
    paired(BATCH, "CandidateIndependentReusableMacroBatchMain", BENCHMARK, ["--repository-root", "."])
    stream = downstream()
    evaluation = "CandidateIndependentExactOneMacroEvaluationMain"
    utility = paired(UTILITY, evaluation, [*BENCHMARK, *stream], [
        "--runner-source", RUNNERS / f"{evaluation}.java",
        "--selector-source", RUNNERS / "CandidateIndependentExactOneMacroSelector.java",
        *BENCHMARK, *stream, "--schema", schema(UTILITY)])
    panel = "CandidateIndependentMacroCandidatePanelRunner"
    inputs = [*INPUTS, *stream, "--paired-utility", utility]
    paired(PANEL, panel, inputs, [
        "--runner-source", RUNNERS / f"{panel}.java", *inputs, "--schema", schema(PANEL)])
    evidence = {p.parent.parent.name: hashlib.sha256(p.read_bytes()).hexdigest()
                for p in sorted(OUT.glob("*/verification/verification.json"))}
    if len(evidence) != 6:
        raise ValueError("incomplete macro evidence")
    (OUT / "verified.json").write_text(json.dumps(evidence, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--revision", required=True)
    parser.add_argument("--version", required=True)
    options = parser.parse_args()
    revision = options.revision
    if Path(".git").exists() or not Path("commits.pack").is_file():
        raise ValueError("expected an isolated worker with a commit-only pack")
    invoke("git", "init", "-q")
    with Path("commits.pack").open("rb") as pack:
        invoke("git", "index-pack", "--stdin", stdin=pack)
    invoke("git", "update-ref", "HEAD", revision)
    packaged_runtime(options.version)
    run()
