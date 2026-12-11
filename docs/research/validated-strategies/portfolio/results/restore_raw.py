#!/usr/bin/env python3
"""Verify and restore the lossless portfolio evidence archive using the standard library."""

import argparse
import base64
import hashlib
import io
import json
import lzma
from pathlib import Path, PurePosixPath
import re
import tarfile


MAX_ENCODED_BYTES = 32 * 1024 * 1024
MAX_COMPRESSED_BYTES = 16 * 1024 * 1024
MAX_TAR_BYTES = 64 * 1024 * 1024
MAX_FILE_BYTES = 16 * 1024 * 1024
MAX_FILES = 64


def bounded_integer(value, maximum, label, minimum=0):
    if type(value) is not int or not minimum <= value <= maximum:
        raise ValueError(f"invalid {label}")
    return value


def verify_hash(data, expected, label):
    if not isinstance(expected, str) or re.fullmatch(r"[0-9a-f]{64}", expected) is None:
        raise ValueError(f"invalid {label} digest")
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"{label} SHA-256 mismatch")


def relative_name(name):
    if not isinstance(name, str) or not name or len(name) > 240 or re.fullmatch(r"[A-Za-z0-9._/-]+", name) is None:
        raise ValueError("invalid archive path")
    if PurePosixPath(name).is_absolute() or any(part in ("", ".", "..") for part in name.split("/")):
        raise ValueError("archive paths must stay below the destination")
    return name


def read_payload(directory, manifest):
    archive = manifest["archive"]
    if manifest.get("format") != "regelsuche-raw-evidence-v1" or archive["file"] != "raw-runs.tar.xz.b64":
        raise ValueError("unsupported evidence format")
    encoded_size = bounded_integer(archive["base64_bytes"], MAX_ENCODED_BYTES, "encoded size", 1)
    compressed_size = bounded_integer(archive["compressed_bytes"], MAX_COMPRESSED_BYTES, "compressed size", 1)
    tar_size = bounded_integer(archive["tar_bytes"], MAX_TAR_BYTES, "tar size", 1)
    source = directory / archive["file"]
    if source.stat().st_size != encoded_size:
        raise ValueError("encoded archive size mismatch")
    encoded = source.read_bytes()
    verify_hash(encoded, archive["base64_sha256"], "encoded archive")
    compressed = base64.b64decode(b"".join(encoded.split()), validate=True)
    if len(compressed) != compressed_size:
        raise ValueError("compressed archive size mismatch")
    verify_hash(compressed, archive["compressed_sha256"], "compressed archive")
    decoder = lzma.LZMADecompressor(format=lzma.FORMAT_XZ, memlimit=128 * 1024 * 1024)
    payload = decoder.decompress(compressed, max_length=tar_size + 1)
    if len(payload) != tar_size or not decoder.eof or decoder.unused_data:
        raise ValueError("decompressed size or stream boundary mismatch")
    verify_hash(payload, archive["tar_sha256"], "tar archive")
    return payload


def verified_files(payload, manifest):
    entries = manifest["files"]
    if not isinstance(entries, list) or not 1 <= len(entries) <= MAX_FILES:
        raise ValueError("invalid archive file count")
    expected = {}
    for entry in entries:
        name = relative_name(entry["path"])
        if name in expected:
            raise ValueError("duplicate manifest path")
        bounded_integer(entry["bytes"], MAX_FILE_BYTES, "file size")
        expected[name] = entry
    result = {}
    with tarfile.open(fileobj=io.BytesIO(payload), mode="r:") as archive:
        for member in archive:
            name = relative_name(member.name)
            if not member.isfile() or name not in expected or name in result or len(result) >= MAX_FILES:
                raise ValueError("unexpected, duplicate or nonregular archive member")
            entry = expected[name]
            if member.size != entry["bytes"]:
                raise ValueError(f"size mismatch for {name}")
            source = archive.extractfile(member)
            if source is None:
                raise ValueError(f"missing content for {name}")
            with source:
                data = source.read(entry["bytes"] + 1)
            if len(data) != entry["bytes"]:
                raise ValueError(f"truncated content for {name}")
            verify_hash(data, entry["sha256"], name)
            result[name] = data
    if set(result) != set(expected):
        raise ValueError("archive and manifest file sets differ")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("destination", type=Path, help="a new directory below an existing parent")
    args = parser.parse_args()
    directory = Path(__file__).resolve().parent
    destination = args.destination.absolute()
    if destination.exists() or destination.is_symlink() or not destination.parent.is_dir():
        parser.error("destination must not exist and its parent must be an existing directory")
    manifest_path = directory / "raw-manifest.json"
    if manifest_path.stat().st_size > 512 * 1024:
        raise ValueError("manifest is too large")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    files = verified_files(read_payload(directory, manifest), manifest)
    # Validate all bytes and paths before creating anything; never use extractall or overwrite files.
    destination.mkdir()
    for name, data in files.items():
        target = destination.joinpath(*PurePosixPath(name).parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("xb") as output:
            output.write(data)
    print(f"Restored {len(files)} verified files ({sum(map(len, files.values())):,} bytes) to {destination}")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, TypeError, lzma.LZMAError, tarfile.TarError) as error:
        raise SystemExit(f"Cannot restore evidence: {error}") from error
