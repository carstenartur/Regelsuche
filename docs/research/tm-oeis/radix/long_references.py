#!/usr/bin/env python3
"""Extract indexed reference terms from the pinned OEIS catalogue and SHA-256-pinned b-files."""
import argparse
import concurrent.futures
import hashlib
import io
import json
from pathlib import Path
import re
import sys
import time
import urllib.error
import urllib.request

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "independent-panel"))
from run import OEIS, git, prefetch, read_entries, read_tsv, sha, write_tsv

POSITIONS = (64, 128, 256)
INPUT_SHA = "e6ac6df3079235b70c2ed900a789452cb45f229b76754a498affa00726a92e36"
MANIFEST_SHA = "40200e960cc5a061d2c0a2e591c073fe6a626078aede69ea096bf40dcdb94560"
LFS_BATCH = "https://oeis.org/lfs/objects/batch"
AGENT = "Regelsuche-OEIS-reference/1.0 (Git LFS batch)"
POINTER = re.compile(rb"version https://git-lfs.github.com/spec/v1\noid sha256:([0-9a-f]{64})\nsize ([0-9]+)\n")
TERM = re.compile(rb"([+-]?[0-9]+)\s+([+-]?[0-9]+)")


def selected_blobs(repo, paths):
    """Resolve all requested paths in one traversal, including in a partial Git clone."""
    directory = next(iter(paths)).split("/")[0]
    result = {}
    for line in git(repo, "ls-tree", "-r", OEIS, "--", directory).splitlines():
        meta, path = line.split(b"\t")
        name = path.decode()
        if name in paths:
            result[paths[name]] = meta.split()[-1].decode()
    return result


def bfile_pointers(repo, identifiers):
    paths = {f"files/{key[:4]}/b{key[1:]}.txt": key for key in identifiers}
    blobs = selected_blobs(repo, paths)
    items = sorted(blobs.items())
    for start in range(0, len(items), 64):
        prefetch(repo, (oid for _, oid in items[start:start + 64]))
    query = "".join(oid + "\n" for _, oid in items).encode()
    objects = io.BytesIO(git(repo, "--no-lazy-fetch", "cat-file", "--batch", data=query))
    pointers = {}
    for key, blob in items:
        oid, kind, length = objects.readline().split()
        data = objects.read(int(length))
        if oid.decode() != blob or kind != b"blob" or objects.read(1) != b"\n":
            raise ValueError(f"unexpected Git object for {key}")
        match = POINTER.fullmatch(data)
        if not match:
            raise ValueError(f"invalid LFS pointer for {key}")
        pointers[key] = (blob, match[1].decode(), int(match[2]))
    return pointers


def request_bytes(url, data=None, headers=None):
    request = urllib.request.Request(url, data=data, headers={"User-Agent": AGENT, **(headers or {})})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(request, timeout=25) as response:
                return response.read()
        except (OSError, TimeoutError) as error:
            if isinstance(error, urllib.error.HTTPError) and error.code in (401, 403, 404):
                raise
            if attempt == 2:
                raise
            time.sleep(1 + attempt)


def valid_object(data, digest, size):
    return len(data) == size and hashlib.sha256(data).hexdigest() == digest


def acquire(objects, cache, workers):
    """Fetch LFS download actions in batches; the digest also authenticates the OEIS HTTP fallback."""
    cache.mkdir(parents=True, exist_ok=True)
    pending = []
    for key, (_, digest, size) in objects.items():
        path = cache / digest
        if not path.is_file() or not valid_object(path.read_bytes(), digest, size):
            pending.append((key, digest, size))
    actions = {}
    for start in range(0, len(pending), 64):
        chunk = pending[start:start + 64]
        request = {"operation": "download", "transfers": ["basic"],
                   "objects": [{"oid": digest, "size": size} for _, digest, size in chunk]}
        media = "application/vnd.git-lfs+json"
        try:
            answer = json.loads(request_bytes(LFS_BATCH, json.dumps(request).encode(),
                                              {"Content-Type": media, "Accept": media}))
            for item in answer["objects"]:
                action = item.get("actions", {}).get("download")
                if action:
                    actions[item["oid"]] = action
        except (OSError, ValueError, KeyError):
            continue

    def download(item):
        key, digest, size = item
        action = actions.get(digest, {})
        urls = []
        if action:
            urls.append((action["href"], action.get("header", {})))
        urls.append((f"https://oeis.org/{key}/b{key[1:]}.txt", {}))
        reasons = []
        for url, headers in urls:
            try:
                data = request_bytes(url, headers=headers)
                if valid_object(data, digest, size):
                    path = cache / digest
                    tmp = cache / (digest + "." + key + ".part")
                    tmp.write_bytes(data)
                    tmp.replace(path)
                    return key, ""
                reasons.append("size-or-sha256-mismatch")
            except (OSError, TimeoutError) as error:
                reasons.append("http-" + str(error.code) if isinstance(error, urllib.error.HTTPError)
                               else type(error).__name__)
        return key, "download-unavailable:" + ",".join(reasons)

    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        return dict(pool.map(download, pending))


def read_bfile(path, start, catalogue):
    """Require the declared offset, contiguous indices and all overlapping catalogue terms used."""
    terms = []
    with path.open("rb") as stream:
        for raw in stream:
            line = raw.partition(b"#")[0].strip()
            if not line:
                continue
            match = TERM.fullmatch(line)
            if not match:
                raise ValueError("malformed-bfile-line")
            if int(match[1]) != start + len(terms):
                raise ValueError("bfile-offset-mismatch" if not terms else "bfile-index-gap")
            # Decimal normalization does not depend on Python's long-integer conversion limit.
            value = match[2].lstrip(b"+-").lstrip(b"0") or b"0"
            if match[2].startswith(b"-") and value != b"0":
                value = b"-" + value
            terms.append(value.decode("ascii"))
            if len(terms) == max(POSITIONS):
                break
    if len(terms) < 25:
        raise ValueError("bfile-shorter-than-prefix")
    if any(a != str(b) for a, b in zip(terms, catalogue)):
        raise ValueError("bfile-catalogue-disagreement")
    return terms


def collect(args):
    inputs = args.panel / "inputs.tsv"
    identity = args.panel / "manifest.tsv"
    if sha(inputs.read_bytes()) != INPUT_SHA or sha(identity.read_bytes()) != MANIFEST_SHA:
        raise ValueError("panel identity or visible inputs differ from the frozen panel")
    visible = read_tsv(inputs)
    identified = read_tsv(identity)
    if [r["case"] for r in visible] != [r["case"] for r in identified]:
        raise ValueError("panel order mismatch")
    identifiers = [row["identifier"] for row in identified]
    blobs = selected_blobs(args.oeis, {f"seq/{k[:4]}/{k}.seq": k for k in identifiers})
    if blobs != {row["identifier"]: row["catalogue_blob"] for row in identified}:
        raise ValueError("catalogue blob does not match pinned Git tree")
    prefetch(args.oeis, blobs.values())
    entries = list(read_entries(args.oeis, identifiers, blobs))
    pointers = bfile_pointers(args.oeis, identifiers)
    failures = acquire(pointers, args.cache, args.workers)
    snapshot_time = git(args.oeis, "show", OEIS + ":time.txt").decode().strip()
    references, manifest = [], []
    for row, (key, start, terms) in zip(visible, entries, strict=True):
        if start != int(row["first_index"]) or len(terms) < 25 or ",".join(map(str, terms[:25])) != row["prefix"]:
            raise ValueError(f"catalogue offset or 25-term prefix mismatch for {key}")
        bterms = []
        pointer, digest, size = pointers.get(key, ("-", "-", "-"))
        status = "no-pinned-bfile"
        if key in pointers:
            status = failures.get(key) or "verified"
            if status == "verified":
                try:
                    bterms = read_bfile(args.cache / digest, start, terms)
                except ValueError as error:
                    status = str(error)
        info = [row["case"], key, start, OEIS, snapshot_time, blobs[key], pointer, digest, size, status]
        for pos in POSITIONS:
            if pos <= len(terms):
                value, source, reason = str(terms[pos - 1]), "catalogue", "-"
            elif pos <= len(bterms):
                value, source, reason = bterms[pos - 1], "bfile-lfs", "-"
            else:
                value, source = "-", "-"
                reason = "bfile-too-short" if status == "verified" else status
            references.append([row["case"], pos, value])
            info.extend([source, reason])
        manifest.append(info)
    args.output.mkdir(parents=True, exist_ok=True)
    write_tsv(args.output / "long-references.tsv", ["case", "position", "expected"], references)
    fields = ["case", "identifier", "first_index", "snapshot", "snapshot_time",
              "catalogue_blob", "bfile_pointer_blob", "bfile_sha256", "bfile_bytes", "bfile_status"]
    write_tsv(args.output / "long-reference-manifest.tsv",
              fields + [f"{field}_{p}" for p in POSITIONS for field in ("source", "reason")], manifest)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("panel", "oeis", "cache", "output"):
        parser.add_argument("--" + arg, required=True, type=Path)
    parser.add_argument("--workers", type=int, default=8)
    collect(parser.parse_args())
