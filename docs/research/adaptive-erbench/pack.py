"""Package complete frozen evidence with a portable, independently checked hash manifest."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import tarfile

from study import sha, verify


def archive_members(work, baseline):
    frozen = json.loads((work / "frozen.json").read_text())
    if baseline:
        for name, digest in frozen["files"].items():
            if sha(work / name) != digest: raise ValueError("actual-main evidence changed")
        return {name: work / name for name in ("frozen.json", *frozen["files"])}
    verify(work)
    native = json.loads((work / "native-frozen.json").read_text())
    for name, digest in native.items():
        if sha(work / name) != digest: raise ValueError("native evidence changed")
    names = {"frozen.json", "native-frozen.json", "panel.json", "scores.tsv", "availability.tsv", "summary.json",
             *frozen["evidence"], *native}
    if (work / "main-equivalence.json").exists(): names.add("main-equivalence.json")
    members = {name: work / name for name in names}
    members["source-freeze.json"] = Path(frozen["source_freeze"])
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
    actual, manifest, frozen, source_digest, native = {}, None, None, None, None
    with tarfile.open(path, "r:xz") as archive:
        for member in archive:
            if not member.isfile() or Path(member.name).is_absolute() or ".." in Path(member.name).parts:
                raise ValueError("only relative regular evidence files are allowed")
            if member.name in actual: raise ValueError("duplicate archive member")
            stream = archive.extractfile(member)
            digest = hashlib.sha256()
            retained = bytearray() if member.name in {"contents.sha256", "frozen.json", "native-frozen.json"} else None
            for block in iter(lambda: stream.read(1024 * 1024), b""):
                digest.update(block)
                if retained is not None: retained.extend(block)
            actual[member.name] = digest.hexdigest()
            if member.name == "contents.sha256": manifest = retained.decode()
            elif member.name == "frozen.json": frozen = json.loads(retained)
            elif member.name == "native-frozen.json": native = json.loads(retained)
            elif member.name == "source-freeze.json": source_digest = digest.hexdigest()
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
    if source_digest is not None and source_digest != frozen["source_freeze_sha256"]:
        raise ValueError("source/build freeze was altered")
    for name, digest in (native or {}).items():
        if actual.get(name) != digest: raise ValueError("native prediction evidence was altered")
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
    args = parser.parse_args()
    if args.action == "create": pack(args.work, args.output, args.baseline)
    else: print(json.dumps({"verified_files": len(audit(args.archive))}))
