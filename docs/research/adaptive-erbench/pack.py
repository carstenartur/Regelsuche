"""Package complete frozen evidence with a portable, independently checked hash manifest."""
import argparse
from datetime import datetime, timezone
import hashlib
import io
import json
from pathlib import Path
import re
import tarfile

from study import sha, verify, write_json

RUNTIME_SOURCE_PATHS = (
    "docs/research/adaptive-erbench/evaluate.py", "docs/research/adaptive-erbench/pack.py",
    "docs/research/adaptive-erbench/study.py", "scripts/erbench/equations.py",
    "scripts/erbench/external.py", "scripts/erbench/prepare.py", "scripts/erbench/score.py")


def runtime_source_hashes(evaluator=None):
    import equations
    import external
    import prepare
    import score
    import study
    files = {
        "docs/research/adaptive-erbench/evaluate.py": evaluator or Path(__file__).with_name("evaluate.py"),
        "docs/research/adaptive-erbench/pack.py": Path(__file__),
        "docs/research/adaptive-erbench/study.py": Path(study.__file__),
        "scripts/erbench/equations.py": Path(equations.__file__),
        "scripts/erbench/external.py": Path(external.__file__),
        "scripts/erbench/prepare.py": Path(prepare.__file__),
        "scripts/erbench/score.py": Path(score.__file__),
    }
    return {name: sha(path) for name, path in files.items()}


def verify_runtime_sources(runtime, source, correction=None):
    if set(runtime) != set(RUNTIME_SOURCE_PATHS):
        raise ValueError("scoring runtime source set is incomplete")
    for name, digest in runtime.items():
        expected = {value for path, value in source["files"].items() if path.endswith("/" + name)}
        if expected == {digest}:
            continue
        if correction is not None and correction["files"].get("scorer-correction/" + Path(name).name) == digest:
            continue
        raise ValueError("scoring runtime source differs without a matching reviewed correction: " + name)


def verify_correction(record, hashes, source, source_digest):
    if record["schema"] != 1 or record["source_freeze_sha256"] != source_digest:
        raise ValueError("scorer correction has the wrong source freeze")
    if source["files"].get(record["original_evaluator_source_path"]) != record["original_evaluator_sha256"]:
        raise ValueError("scorer correction does not identify the frozen original evaluator")
    for name, digest in record["files"].items():
        if not name.startswith("scorer-correction/") or ".." in Path(name).parts:
            raise ValueError("invalid scorer correction evidence path")
        if hashes.get(name) != digest:
            raise ValueError("scorer correction evidence changed: " + name)
    for role in ("original_evaluator", "corrected_evaluator"):
        if record["files"].get(record[role]) != record[role + "_sha256"]:
            raise ValueError("scorer correction evaluator hash is inconsistent")
    if record["original_failed_log"] not in record["files"]:
        raise ValueError("scorer correction is missing the original failure log")


def correction_members(work, evaluator=None):
    frozen = json.loads((work / "frozen.json").read_text())
    source_path = Path(frozen["source_freeze"])
    source = json.loads(source_path.read_text())
    path = work / "scorer-correction.json"
    if not path.exists():
        verify_runtime_sources(runtime_source_hashes(evaluator), source)
        return {}
    record = json.loads(path.read_text())
    members = {name: work / name for name in record["files"]}
    verify_correction(record, {name: sha(file) for name, file in members.items()}, source, sha(source_path))
    if evaluator is not None and sha(evaluator) != record["corrected_evaluator_sha256"]:
        raise ValueError("running evaluator differs from the frozen scorer correction")
    verify_runtime_sources(runtime_source_hashes(evaluator), source, record)
    return {"scorer-correction.json": path, **members}


def native_hashes(work):
    native = json.loads((work / "native-frozen.json").read_text())
    actual = {"native-status.tsv", *(str(p.relative_to(work)) for p in (work / "native").rglob("*") if p.is_file())}
    if set(native) != actual:
        raise ValueError("native evidence file set changed")
    for name, digest in native.items():
        if sha(work / name) != digest: raise ValueError("native evidence changed")
    return native


def supplemental_paths(work):
    return {str(p.relative_to(work)): p for folder in ("failed", "logs")
            for p in (work / folder).rglob("*") if p.is_file()}


def scoring_members(work):
    frozen = json.loads((work / "frozen.json").read_text())
    native_hashes(work)
    record = json.loads((work / "scoring-inputs.json").read_text())
    bindings = {"frozen.json", "native-frozen.json"}
    if (work / "scorer-correction.json").exists(): bindings.add("scorer-correction.json")
    if set(record["bindings"]) != bindings:
        raise ValueError("scoring input manifest has the wrong provenance bindings")
    for name in bindings:
        if record["bindings"].get(name) != sha(work / name):
            raise ValueError("scoring input binding changed: " + name)
    if record["runtime_sources"] != runtime_source_hashes():
        raise ValueError("executing scoring runtime differs from its input manifest")
    expected = {"panel/scoring/manifest.json", *(f"panel/scoring/{key}.bin" for key in frozen["ids"])}
    actual = {str(p.relative_to(work)) for p in (work / "panel/scoring").iterdir() if p.is_file()}
    if set(record["files"]) != expected or actual != expected:
        raise ValueError("scoring input file set changed")
    for name, digest in record["files"].items():
        if sha(work / name) != digest: raise ValueError("scoring input changed: " + name)
    supplemental = supplemental_paths(work)
    if {name: sha(path) for name, path in supplemental.items()} != record.get("supplemental_files", {}):
        raise ValueError("supplemental failure or worker evidence changed")
    return {**supplemental, **{name: work / name for name in ("scoring-inputs.json", "panel/scoring/manifest.json")}}


def freeze_inputs(work, upstream_path, phase):
    from prepare import REVISION, upstream
    verify(work)
    native_hashes(work)
    correction_members(work, evaluator=Path(__file__).with_name("evaluate.py"))
    upstream(upstream_path)
    files = sorted((work / "panel/scoring").iterdir())
    bindings = ["frozen.json", "native-frozen.json"]
    if (work / "scorer-correction.json").exists(): bindings.append("scorer-correction.json")
    write_json(work / "scoring-inputs.json", dict(
        schema="adaptive-erbench-scoring-inputs/v1", upstream_revision=REVISION,
        captured_at_utc=datetime.now(timezone.utc).isoformat(), capture_phase=phase,
        bindings={name: sha(work / name) for name in bindings}, runtime_sources=runtime_source_hashes(),
        supplemental_files={name: sha(path) for name, path in supplemental_paths(work).items()},
        files={str(p.relative_to(work)): sha(p) for p in files if p.is_file()}))
    scoring_members(work)


def archive_members(work, baseline):
    frozen = json.loads((work / "frozen.json").read_text())
    if baseline:
        for name, digest in frozen["files"].items():
            if sha(work / name) != digest: raise ValueError("actual-main evidence changed")
        return {name: work / name for name in ("frozen.json", *frozen["files"])}
    verify(work)
    native = native_hashes(work)
    names = {"frozen.json", "native-frozen.json", "panel.json", "scores.tsv", "availability.tsv", "summary.json",
             *frozen["evidence"], *native}
    if (work / "main-equivalence.json").exists(): names.add("main-equivalence.json")
    members = {name: work / name for name in names}
    members["source-freeze.json"] = Path(frozen["source_freeze"])
    members.update(correction_members(work))
    members.update(scoring_members(work))
    return members


def order(name):
    match = re.search(r"(?:^|/)([0-9a-f]{24})\.", name)
    # Nearby identical per-draw portfolios compress together without altering their original gzip bytes.
    return (1, match[1], name) if match else (0, "", name)


def pack(work, output, baseline):
    members = archive_members(work, baseline)
    hashes = {name: sha(path) for name, path in members.items()}
    if output.exists(): raise ValueError("archive output already exists")
    output.parent.mkdir(parents=True, exist_ok=True)
    with tarfile.open(output, "w:xz", preset=6) as archive:
        for name in sorted(members, key=order):
            path = members[name]
            info = tarfile.TarInfo(name)
            info.size, info.mode, info.mtime = path.stat().st_size, 0o644, 0
            with path.open("rb") as stream: archive.addfile(info, stream)
        manifest = "".join(f"{digest}  {name}\n" for name, digest in sorted(hashes.items())).encode()
        info = tarfile.TarInfo("contents.sha256")
        info.size, info.mode, info.mtime = len(manifest), 0o644, 0
        archive.addfile(info, io.BytesIO(manifest))
    audit(output)
    print(json.dumps({"archive": str(output), "files": len(members), "bytes": output.stat().st_size,
                      "sha256": sha(output), "raw_bytes": sum(p.stat().st_size for p in members.values())}))


def audit(path):
    actual, manifest, frozen, source_digest, native, source, correction, inputs = {}, None, None, None, None, None, None, None
    with tarfile.open(path, "r:xz") as archive:
        for member in archive:
            if not member.isfile() or Path(member.name).is_absolute() or ".." in Path(member.name).parts:
                raise ValueError("only relative regular evidence files are allowed")
            if member.name in actual: raise ValueError("duplicate archive member")
            stream = archive.extractfile(member)
            digest = hashlib.sha256()
            retained = bytearray() if member.name in {"contents.sha256", "frozen.json", "native-frozen.json",
                                                     "source-freeze.json", "scorer-correction.json", "scoring-inputs.json"} else None
            for block in iter(lambda: stream.read(1024 * 1024), b""):
                digest.update(block)
                if retained is not None: retained.extend(block)
            actual[member.name] = digest.hexdigest()
            if member.name == "contents.sha256": manifest = retained.decode()
            elif member.name == "frozen.json": frozen = json.loads(retained)
            elif member.name == "native-frozen.json": native = json.loads(retained)
            elif member.name == "source-freeze.json":
                source_digest, source = digest.hexdigest(), json.loads(retained)
            elif member.name == "scorer-correction.json": correction = json.loads(retained)
            elif member.name == "scoring-inputs.json": inputs = json.loads(retained)
    if manifest is None or frozen is None: raise ValueError("missing archive manifests")
    expected = {}
    for line in manifest.splitlines():
        digest, name = line.split("  ", 1)
        if name in expected: raise ValueError("duplicate manifest name")
        expected[name] = digest
    del actual["contents.sha256"]
    if actual != expected: raise ValueError("archive content does not match portable hash manifest")
    for name, digest in frozen.get("evidence", frozen.get("files", {})).items():
        if actual.get(name) != digest: raise ValueError("initial frozen evidence was altered")
    if frozen.get("schema") == "adaptive-erbench-fit/v1":
        if source is None or native is None or inputs is None:
            raise ValueError("complete study archive requires source, native and scoring-input manifests")
        if actual.get("panel.json") != frozen["panel_sha256"]:
            raise ValueError("frozen panel specification is absent or changed")
    if source_digest is not None and source_digest != frozen["source_freeze_sha256"]:
        raise ValueError("source/build freeze was altered")
    for name, digest in (native or {}).items():
        if actual.get(name) != digest: raise ValueError("native prediction evidence was altered")
    if native is not None and set(native) != {name for name in actual if name == "native-status.tsv" or name.startswith("native/")}:
        raise ValueError("archived native evidence file set changed")
    if correction is not None:
        verify_correction(correction, actual, source, source_digest)
    if inputs is not None:
        expected_bindings = {"frozen.json", "native-frozen.json"}
        if correction is not None: expected_bindings.add("scorer-correction.json")
        if set(inputs["bindings"]) != expected_bindings:
            raise ValueError("archived scoring provenance bindings are incomplete")
        for name, digest in inputs["bindings"].items():
            if actual.get(name) != digest: raise ValueError("archived scoring input binding changed")
        verify_runtime_sources(inputs["runtime_sources"], source, correction)
        expected_inputs = {"panel/scoring/manifest.json", *(f"panel/scoring/{key}.bin" for key in frozen["ids"])}
        if set(inputs["files"]) != expected_inputs:
            raise ValueError("archived external matrix hash set is incomplete")
        if actual.get("panel/scoring/manifest.json") != inputs["files"]["panel/scoring/manifest.json"]:
            raise ValueError("archived scoring manifest is absent or changed")
        supplemental = {name: digest for name, digest in actual.items() if name.startswith(("failed/", "logs/"))}
        if supplemental != inputs.get("supplemental_files", {}):
            raise ValueError("archived supplemental failure or worker evidence changed")
    return actual


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="action", required=True)
    create = sub.add_parser("create")
    create.add_argument("work", type=Path)
    create.add_argument("output", type=Path)
    create.add_argument("--baseline", action="store_true")
    check = sub.add_parser("verify")
    check.add_argument("archive", type=Path)
    inputs = sub.add_parser("freeze-inputs")
    inputs.add_argument("work", type=Path)
    inputs.add_argument("upstream", type=Path)
    inputs.add_argument("--phase", required=True)
    args = parser.parse_args()
    if args.action == "create": pack(args.work, args.output, args.baseline)
    elif args.action == "verify": print(json.dumps({"verified_files": len(audit(args.archive))}))
    else: freeze_inputs(args.work, args.upstream, args.phase)
