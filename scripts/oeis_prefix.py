#!/usr/bin/env python3
"""Import a pinned local OEIS Git export or match exact integers in its TSV extract."""
import argparse
import contextlib
import csv
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ID = re.compile(r"A[0-9]{6}")
SHA = re.compile(r"[0-9a-f]{40}")
INTEGER = re.compile(r"[+-]?[0-9]+")
FIELDS = ["id", "offset", "source_blob", "terms"]


def integers(text):
    fields = [value.strip() for value in text.split(",")]
    if not all(INTEGER.fullmatch(value) for value in fields):
        raise ValueError("expected a nonempty, comma-separated list of signed decimal integers")
    return [int(value) for value in fields]


def published_row(identifier, content, term_count):
    pieces = []
    offset = None
    for line in content.decode("utf-8").splitlines():
        cells = line.split(" ", 2)
        if len(cells) != 3 or cells[1] != identifier:
            continue
        field, _, body = cells
        if field in ("%S", "%T", "%U"):
            pieces.append(body)
        elif field == "%O":
            offset = integers(body.split(",", 1)[0])[0]
        elif field == "%K" and set(body.strip().split(",")) & {"dead", "allocated"}:
            return None
    if offset is None or not pieces:
        raise ValueError(f"missing terms or offset in {identifier}")
    values = integers("".join(pieces).strip(","))
    blob = hashlib.sha1(f"blob {len(content)}\0".encode() + content).hexdigest()
    return [identifier, offset, blob, ",".join(map(str, values[:term_count]))]


def header(stream, revision):
    stream.write(f"# OEIS-prefix-v1 {revision}\n")
    writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
    writer.writerow(FIELDS)
    return writer


def read_catalog(stream):
    version = stream.readline().rstrip("\n").split(" ")
    if len(version) != 3 or version[:2] != ["#", "OEIS-prefix-v1"] or not SHA.fullmatch(version[2]):
        raise ValueError("missing OEIS-prefix-v1 revision header")
    rows = csv.DictReader(stream, delimiter="\t")
    if rows.fieldnames != FIELDS:
        raise ValueError("unexpected catalogue columns")
    for row in rows:
        if not ID.fullmatch(row["id"]) or not SHA.fullmatch(row["source_blob"]):
            raise ValueError("invalid identifier or source blob")
        yield row["id"], int(row["offset"]), integers(row["terms"])


def import_catalog(repo, revision, ids, term_count, stream):
    if not SHA.fullmatch(revision):
        raise ValueError("pass the full lowercase Git commit SHA")
    if term_count is not None and term_count < 1:
        raise ValueError("term limit must be positive")
    if any(not ID.fullmatch(identifier) for identifier in ids):
        raise ValueError("invalid OEIS identifier")
    paths = [f"seq/{s[:4]}/{s}.seq" for s in sorted(set(ids))] or ["seq"]
    git = ["git", "-C", str(repo)]
    writer = header(stream, revision)
    env = dict(os.environ, GIT_NO_LAZY_FETCH="1", GIT_ALLOW_PROTOCOL="")
    seen = set()
    with subprocess.Popen([*git, "ls-tree", "-r", revision, "--", *paths], stdout=subprocess.PIPE, env=env) as tree, \
            subprocess.Popen([*git, "cat-file", "--batch"], stdin=subprocess.PIPE, stdout=subprocess.PIPE, env=env) as objects:
        with contextlib.closing(tree.stdout), contextlib.closing(objects.stdin), contextlib.closing(objects.stdout):
            for line in tree.stdout:
                metadata, raw_path = line.rstrip(b"\n").split(b"\t", 1)
                name = Path(os.fsdecode(raw_path))
                if name.suffix != ".seq" or not ID.fullmatch(name.stem):
                    continue
                oid = metadata.split()[-1]
                objects.stdin.write(oid + b"\n")
                objects.stdin.flush()
                info = objects.stdout.readline().split()
                if len(info) != 3 or info[:2] != [oid, b"blob"]:
                    raise ValueError(f"missing local OEIS blob for {name.stem}")
                content = objects.stdout.read(int(info[2]))
                if objects.stdout.read(1) != b"\n":
                    raise ValueError(f"incomplete Git object for {name.stem}")
                row = published_row(name.stem, content, term_count)
                if row is not None:
                    writer.writerow(row)
                if ids:
                    seen.add(name.stem)
        if tree.wait() != 0 or objects.wait() != 0:
            raise ValueError("could not read the local OEIS Git revision")
    if set(ids) != seen:
        raise ValueError("missing entries: " + ", ".join(sorted(set(ids) - seen)))


def matches(rows, query, index):
    for identifier, offset, values in rows:
        starts = range(len(values) - len(query) + 1) if index is None else [index - offset]
        for start in starts:
            if start >= 0 and values[start:start + len(query)] == query:
                yield identifier, offset, offset + start


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    build = commands.add_parser("import", help="stream a local revision's seq/ tree to a catalogue")
    build.add_argument("--repo", type=Path, required=True)
    build.add_argument("--revision", required=True)
    build.add_argument("--output", type=Path, required=True)
    build.add_argument("--terms", type=int, help="maximum term count per sequence (default: all listed)")
    build.add_argument("ids", nargs="*", help="optional A-numbers; default is all entries")
    lookup = commands.add_parser("lookup", help="report every occurrence, including overlapping matches")
    lookup.add_argument("--catalog", type=argparse.FileType("r", encoding="utf-8"), required=True)
    lookup.add_argument("--at", type=int, help="require this exact OEIS index of the first query term")
    lookup.add_argument("query", help="comma-separated exact integers; use -- before a negative first term")
    args = parser.parse_args()
    if args.command == "lookup":
        with args.catalog:
            rows = read_catalog(args.catalog)
            print("id\toffset\tmatch_index")
            for match in matches(rows, integers(args.query), args.at):
                print(*match, sep="\t")
        return
    with tempfile.NamedTemporaryFile(dir=args.output.parent, delete=False, mode="w",
                                     encoding="utf-8", newline="") as output:
        temporary = Path(output.name)
        try:
            import_catalog(args.repo, args.revision, args.ids, args.terms, output)
            output.close()
            os.replace(temporary, args.output)
        finally:
            temporary.unlink(missing_ok=True)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError) as error:
        sys.exit(str(error))
