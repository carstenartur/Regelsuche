#!/usr/bin/env python3
"""Restore archived evidence from local Git objects without unpacking archives.

Every selected file is verified in a private sibling directory before the whole
destination is created. The destination is reserved exclusively, then populated
with exclusively created regular files. Existing targets are never overwritten,
including one created while restoration is running.
"""

import argparse
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import sys
import tempfile


MANIFEST_PATH = Path("docs/maintenance/archived-evidence-20261213.json")
SCHEMA = "regelsuche.archived-evidence/v1"
GROUPS = frozenset(("erbench", "ai-history"))


class RestoreError(Exception):
    """An invalid input or incomplete restoration; no destination was published."""


@dataclass(frozen=True)
class Entry:
    group: str
    path: str
    size: int
    sha256: str
    git_blob: str


def _unique_object(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise RestoreError(f"Duplicate JSON key in manifest: {key!r}")
        result[key] = value
    return result


def _hex(value, length, label):
    if not isinstance(value, str) or re.fullmatch(r"[0-9a-fA-F]{%d}" % length, value) is None:
        raise RestoreError(f"{label} must contain exactly {length} hexadecimal characters")
    return value.lower()


def _size(value, label):
    if type(value) is not int or value < 0:
        raise RestoreError(f"{label} must be a nonnegative integer")
    return value


def _path(value):
    if (not isinstance(value, str) or not value or value.startswith("/")
            or "\\" in value or ":" in value
            or any(part in ("", ".", "..") for part in value.split("/"))
            or any(ord(char) < 32 or ord(char) == 127 for char in value)):
        raise RestoreError(f"Invalid repository-relative path in manifest: {value!r}")
    try:
        value.encode("utf-8")
    except UnicodeError as failure:
        raise RestoreError("Manifest paths must be valid UTF-8") from failure
    return value


def load_manifest(repository):
    path = repository / MANIFEST_PATH
    try:
        document = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=_unique_object)
    except (OSError, ValueError) as failure:
        raise RestoreError(f"Cannot read manifest {path}: {failure}") from failure
    if not isinstance(document, dict) or document.get("schema") != SCHEMA:
        raise RestoreError(f"Manifest schema must be {SCHEMA!r}")
    commit = _hex(document.get("sourceCommit"), 40, "sourceCommit")
    raw_entries = document.get("entries")
    if not isinstance(raw_entries, list):
        raise RestoreError("Manifest entries must be an array")
    entries = []
    paths = set()
    for raw in raw_entries:
        if (not isinstance(raw, dict) or not isinstance(raw.get("group"), str)
                or raw["group"] not in GROUPS):
            raise RestoreError("Every manifest entry must have group erbench or ai-history")
        relative = _path(raw.get("path"))
        if relative in paths:
            raise RestoreError(f"Duplicate manifest path: {relative}")
        paths.add(relative)
        entries.append(Entry(raw["group"], relative, _size(raw.get("bytes"), f"bytes for {relative}"),
                             _hex(raw.get("sha256"), 64, f"sha256 for {relative}"),
                             _hex(raw.get("gitBlob"), 40, f"gitBlob for {relative}")))
    for relative in paths:
        if any(str(parent) in paths for parent in PurePosixPath(relative).parents):
            raise RestoreError(f"Manifest file/directory path conflict: {relative}")
    total = _size(document.get("totalBytes"), "totalBytes")
    if sum(entry.size for entry in entries) != total:
        raise RestoreError("Manifest totalBytes does not equal the sum of entry byte lengths")
    return commit, entries


def _git_environment():
    environment = os.environ.copy()
    for name in ("GIT_DIR", "GIT_WORK_TREE", "GIT_COMMON_DIR", "GIT_INDEX_FILE",
                 "GIT_OBJECT_DIRECTORY", "GIT_ALTERNATE_OBJECT_DIRECTORIES", "GIT_PREFIX"):
        environment.pop(name, None)
    # cat-file can otherwise fetch missing objects automatically in partial clones.
    environment.update(GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="", GIT_TERMINAL_PROMPT="0")
    return environment


def _git_command(repository, *arguments):
    return ["git", "--no-replace-objects", "-C", os.fspath(repository), *arguments]


def _repository(path, environment):
    result = subprocess.run(_git_command(path, "rev-parse", "--show-toplevel"),
                            shell=False, env=environment, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if result.returncode:
        detail = result.stderr.decode("utf-8", errors="replace").strip()
        raise RestoreError(f"Not an accessible Git checkout: {path}\n{detail}")
    return Path(os.fsdecode(result.stdout.rstrip(b"\r\n"))).resolve()


def _require_commit(repository, commit, environment):
    result = subprocess.run(_git_command(repository, "cat-file", "-t", commit),
                            shell=False, env=environment, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    if result.returncode:
        raise RestoreError(f"Historical commit {commit} is unavailable locally in {repository}.\n"
                           f"Fetch it explicitly in that checkout, then retry:\n"
                           f"  git fetch --no-tags origin {commit}")
    if result.stdout.strip() != b"commit":
        raise RestoreError(f"sourceCommit {commit} does not identify a Git commit")


def _restore_blob(repository, commit, entry, staging, environment):
    destination = staging.joinpath(*PurePosixPath(entry.path).parts)
    destination.parent.mkdir(parents=True, exist_ok=True)
    sha256 = hashlib.sha256()
    git_hash = hashlib.sha1(usedforsecurity=False)
    git_hash.update(f"blob {entry.size}\0".encode("ascii"))
    size = 0
    with tempfile.TemporaryFile() as errors:
        process = subprocess.Popen(_git_command(repository, "cat-file", "blob", f"{commit}:{entry.path}"),
                                   shell=False, env=environment, stdout=subprocess.PIPE, stderr=errors)
        try:
            with destination.open("xb") as output:
                while chunk := process.stdout.read(1024 * 1024):
                    size += len(chunk)
                    if size > entry.size:
                        raise RestoreError(f"Byte length mismatch for {entry.path}: expected {entry.size}, read at least {size}")
                    output.write(chunk)
                    sha256.update(chunk)
                    git_hash.update(chunk)
            if process.wait():
                errors.seek(0)
                detail = errors.read(4096).decode("utf-8", errors="replace").strip()
                raise RestoreError(f"Cannot read historical blob {commit}:{entry.path}: {detail}")
        finally:
            process.stdout.close()
            if process.poll() is None:
                process.kill()
            process.wait()
    if size != entry.size:
        raise RestoreError(f"Byte length mismatch for {entry.path}: expected {entry.size}, read {size}")
    if sha256.hexdigest() != entry.sha256:
        raise RestoreError(f"SHA-256 mismatch for {entry.path}")
    if git_hash.hexdigest() != entry.git_blob:
        raise RestoreError(f"Git blob identity mismatch for {entry.path}")


def _publish(staging, output):
    # mkdir is exclusive on every supported platform, including for empty dirs.
    output.mkdir(mode=0o700)
    try:
        for source in staging.rglob("*"):
            if source.is_file():
                destination = output / source.relative_to(staging)
                destination.parent.mkdir(parents=True, exist_ok=True)
                with source.open("rb") as original, destination.open("xb") as restored:
                    shutil.copyfileobj(original, restored, length=1024 * 1024)
    except BaseException:
        # This directory was created by this call, after all input verification.
        shutil.rmtree(output)
        raise


def restore(repository, group, output, manifest_root=None):
    if group not in GROUPS | {"all"}:
        raise RestoreError(f"Unknown evidence group: {group}")
    output = Path(output).expanduser().absolute()
    if os.path.lexists(output):
        raise RestoreError(f"Output already exists; nothing was overwritten: {output}")
    environment = _git_environment()
    repository = _repository(Path(repository).expanduser().absolute(), environment)
    manifest_root = repository if manifest_root is None else Path(manifest_root).expanduser().absolute()
    commit, entries = load_manifest(manifest_root)
    selected = [entry for entry in entries if group == "all" or entry.group == group]
    if not selected:
        raise RestoreError(f"No manifest entries for group {group}")
    _require_commit(repository, commit, environment)
    output.parent.mkdir(parents=True, exist_ok=True)
    staging = Path(tempfile.mkdtemp(prefix=".restore-historical-evidence-", dir=output.parent))
    try:
        for entry in selected:
            _restore_blob(repository, commit, entry, staging, environment)
        try:
            _publish(staging, output)
        except FileExistsError as failure:
            raise RestoreError(f"Output appeared during restoration; nothing was overwritten: {output}") from failure
    finally:
        if staging.exists():
            shutil.rmtree(staging)
    return len(selected), sum(entry.size for entry in selected), commit


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--group", required=True, choices=("erbench", "ai-history", "all"))
    parser.add_argument("--output", required=True, type=Path, help="New destination directory; must not already exist")
    parser.add_argument("--repository", type=Path, default=Path(__file__).resolve().parents[2],
                        help="Existing Git checkout providing historical objects; the manifest accompanies this script")
    arguments = parser.parse_args(argv)
    try:
        count, size, commit = restore(arguments.repository, arguments.group, arguments.output,
                                     manifest_root=Path(__file__).resolve().parents[2])
    except (RestoreError, OSError) as failure:
        print(f"restore-historical-evidence: {failure}", file=sys.stderr)
        return 2
    print(f"Restored {count} files ({size:,} bytes) from {commit} to {arguments.output.expanduser().absolute()}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
