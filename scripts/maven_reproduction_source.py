"""Verify a Git commit/tree witness without a native Git checkout or executable."""

import base64
import hashlib
import json
from pathlib import Path, PurePosixPath


def git_id(kind: str, data: bytes) -> str:
    return hashlib.sha1(kind.encode("ascii") + b" " + str(len(data)).encode("ascii") + b"\0" + data).hexdigest()


def registration(path: Path) -> dict:
    def unique(pairs):
        value = {}
        for key, item in pairs:
            if key in value:
                raise ValueError(f"duplicate source registration field: {key}")
            value[key] = item
        return value
    result = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique)
    verify_registration(result)
    return result


def verify_registration(value: dict) -> tuple[str, str, dict[str, dict]]:
    if value.get("schema") != "regelsuche.quality.source-tree/v1":
        raise ValueError("unsupported source-tree registration")
    commit = base64.b64decode(value["commit"], validate=True)
    revision = git_id("commit", commit)
    if value.get("revision") != revision:
        raise ValueError("source revision differs from registered commit bytes")
    header = commit.split(b"\n\n", 1)[0].splitlines()
    trees = [line[5:].decode("ascii") for line in header if line.startswith(b"tree ")]
    if len(trees) != 1 or len(trees[0]) != 40:
        raise ValueError("source commit has no unique tree")
    root = {}
    members = {}
    for row in value["members"]:
        name = row["path"]
        path = PurePosixPath(name)
        if path.is_absolute() or path.as_posix() != name or ".." in path.parts or not path.parts or name in members:
            raise ValueError("noncanonical or duplicate source member")
        if row["mode"] not in (0o100644, 0o100755):
            raise ValueError("source member is not a regular file")
        if len(row["blob"]) != 40 or len(bytes.fromhex(row["blob"])) != 20:
            raise ValueError("invalid source blob identity")
        directory = root
        for part in path.parts[:-1]:
            directory = directory.setdefault(part, {})
            if not isinstance(directory, dict):
                raise ValueError("source file/directory collision")
        if path.name in directory:
            raise ValueError("source file/directory collision")
        directory[path.name] = (row["mode"], row["blob"])
        members[name] = row

    def tree_id(directory):
        encoded = bytearray()
        for name, child in sorted(directory.items(), key=lambda entry: (entry[0] + ("/" if isinstance(entry[1], dict) else "")).encode("utf-8")):
            mode, identity = (0o40000, tree_id(child)) if isinstance(child, dict) else child
            encoded.extend(f"{mode:o} {name}".encode("utf-8") + b"\0" + bytes.fromhex(identity))
        return git_id("tree", bytes(encoded))

    if not members or tree_id(root) != trees[0]:
        raise ValueError("registered source members do not reconstruct the commit tree")
    return revision, trees[0], members


def matches(data: bytes, row: dict, revision: str, tree: str) -> bool:
    if git_id("blob", data) == row["blob"]:
        return True
    if "template" in row:
        template = base64.b64decode(row["template"], validate=True)
        if git_id("blob", template) != row["blob"]:
            raise ValueError("export substitution template differs from its Git blob")
        expected = template.replace(b"$Format:%H$", revision.encode("ascii")).replace(b"$Format:%T$", tree.encode("ascii"))
        return data == expected
    return row["path"].endswith(".bat") and git_id("blob", data.replace(b"\r\n", b"\n")) == row["blob"]


def verify_directory(root: Path, value: dict, expected_revision: str) -> dict[str, dict]:
    revision, tree, members = verify_registration(value)
    if revision != expected_revision:
        raise ValueError("source registration differs from requested revision")
    original = root.absolute()
    if any(path.is_symlink() for path in (original, *original.parents)):
        raise ValueError("source directory has a symbolic ancestor")
    root = root.resolve()
    for name, row in members.items():
        path = root / name
        if any(parent.is_symlink() for parent in (path, *path.parents)) or not path.is_file():
            raise ValueError(f"unsafe or missing registered source: {name}")
        if bool(path.stat().st_mode & 0o111) != (row["mode"] == 0o100755):
            raise ValueError(f"registered source executable mode differs: {name}")
        if not matches(path.read_bytes(), row, revision, tree):
            raise ValueError(f"registered source bytes differ: {name}")
    return members


def verify_archive(archive, value: dict, expected_revision: str) -> None:
    revision, tree, expected = verify_registration(value)
    if revision != expected_revision:
        raise ValueError("archive source revision differs from its commit witness")
    found = set()
    names = set()
    directories = {PurePosixPath("regelsuche-source")}
    for relative in expected:
        directories.update((PurePosixPath("regelsuche-source") / relative).parents)
    for member in archive.getmembers():
        name = PurePosixPath(member.name)
        if (name.is_absolute() or ".." in name.parts or not name.parts or name.parts[0] != "regelsuche-source"
                or name.as_posix() != member.name.rstrip("/") or name in names):
            raise ValueError("unsafe or duplicate source archive member")
        names.add(name)
        if member.isdir():
            if name not in directories:
                raise ValueError("source archive has an unregistered directory")
            continue
        if not member.isfile() or not member.name.startswith("regelsuche-source/"):
            raise ValueError("source archive has a nonregular member")
        relative = name.relative_to("regelsuche-source").as_posix()
        if relative not in expected or relative in found or member.mode & 0o777 != expected[relative]["mode"] & 0o777:
            raise ValueError("source archive membership or executable mode differs")
        found.add(relative)
        with archive.extractfile(member) as data:
            if not matches(data.read(), expected[relative], revision, tree):
                raise ValueError(f"archive source bytes differ: {relative}")
    if found != set(expected):
        raise ValueError("source archive omits registered source files")
