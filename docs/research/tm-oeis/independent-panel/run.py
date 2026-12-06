#!/usr/bin/env python3
"""Prepare an isolated, deduplicated OEIS transfer panel, run the pinned Java worker, and score it."""
import argparse
from collections import Counter
import csv
import hashlib
import heapq
import json
import math
from pathlib import Path
import re
import subprocess
import sys

HERE = Path(__file__).resolve()
REPO = HERE.parents[4]
sys.path.insert(0, str(REPO / "scripts"))
from oeis_prefix import published_row

OEIS = "bad7b4f6390ba97a8a74ae5622c6dd7da5606216"
LODA = "f1b383b2344ab03ae8f79f41289360a6bd4394bd"
SDK_TREE = "907d3934891d4d771fa91b68c77122c60c872c41"
TM_SHA = "77b1a4d202e1e3bd489fbc2b860be4b9b1c1d438e83094ebe1137d153fc0f98e"
PRIOR_LIST_SHA = "17b223c38cedb77c6b2cbbe2313a89e9b5ca7443ffa45a32cfb65742dad3d265"
MAIN = "de.regelsuche.sdk.discovery.SequenceCompetitionRun"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def git(repo, *args, data=None):
    return subprocess.check_output(["git", "-C", str(repo), *args], input=data)


def keys(repo):
    blobs = {}
    command = ["git", "-C", str(repo), "ls-tree", "-r", OEIS, "--", "seq"]
    with subprocess.Popen(command, stdout=subprocess.PIPE) as proc:
        for line in proc.stdout:
            meta, path = line.rstrip(b"\n").split(b"\t")
            match = re.fullmatch(rb"seq/A\d{3}/(A\d{6})\.seq", path)
            if match:
                blobs[match[1].decode()] = meta.split()[-1].decode()
        if proc.wait():
            raise ValueError("could not list the frozen catalogue")
    return blobs


def previous_panel(identifiers, loda):
    paths = git(loda, "ls-tree", "-r", "--name-only", LODA, "--", "oeis").decode().splitlines()
    blocked = {Path(path).stem for path in paths}
    for name in ("deny", "protect"):
        lines = git(loda, "show", f"{LODA}:oeis/{name}.txt").decode().splitlines()
        blocked.update(line.split(":")[0].strip() for line in lines)
    ids = sorted((k for k in identifiers if k >= "A400000" and k not in blocked),
                 key=lambda k: (sha(("Regelsuche-LODA-20261206/" + k).encode()), k))[:512]
    paths = "".join(f"seq/{k[:4]}/{k}.seq\n" for k in ids)
    if sha(paths.encode()) != PRIOR_LIST_SHA:
        raise ValueError("previous 512-entry selection differs from the recorded selection")
    return ids


def prefetch(repo, object_ids):
    # A partial clone can obtain precisely the missing, content-addressed blobs in one request.
    batch = "".join(oid + "\n" for oid in dict.fromkeys(object_ids)).encode()
    check = git(repo, "--no-lazy-fetch", "cat-file", "--batch-check", data=batch)
    missing = [line.split()[0] for line in check.splitlines() if line.endswith(b" missing")]
    if missing:
        git(repo, "-c", "fetch.negotiationAlgorithm=noop", "fetch", "origin", "--no-tags",
            "--no-write-fetch-head", "--recurse-submodules=no", "--filter=blob:none",
            "--stdin", data=b"\n".join(missing) + b"\n")


def read_entries(repo, ids, blobs):
    query = "".join(blobs[key] + "\n" for key in ids).encode()
    content = git(repo, "--no-lazy-fetch", "cat-file", "--batch", data=query)
    pos = 0
    for key in ids:
        end = content.index(b"\n", pos)
        oid, kind, length = content[pos:end].split()
        if oid.decode() != blobs[key] or kind != b"blob":
            raise ValueError(f"unexpected object for {key}")
        size = int(length)
        row = published_row(key, content[end+1:end+1+size], None)
        pos = end + size + 2
        if row is None:
            yield key, None, []
        else:
            yield key, row[1], list(map(int, row[3].split(",")))


def signatures(values):
    diffs = [b - a for a, b in zip(values, values[1:])]
    for i in range(len(diffs) - 19):
        window = diffs[i:i+20]
        divisor = math.gcd(*window)
        sign = next((1 if d > 0 else -1 for d in window if d), 1)
        normalized = tuple(d // (divisor * sign) for d in window) if divisor else ()
        yield hashlib.sha256(repr(normalized).encode("ascii")).digest()


def write_tsv(path, headings, rows):
    with path.open("w", encoding="utf-8", newline="") as f:
        writer = csv.writer(f, delimiter="\t", lineterminator="\n")
        writer.writerow(headings)
        writer.writerows(rows)


def prepare(args):
    raw = args.tm.read_bytes()
    if sha(raw) != TM_SHA:
        raise ValueError("invalid TM-OEIS snapshot")
    old_values = {k: list(map(int, v.strip(",").split(",")))
                  for k, v in (line.split(maxsplit=1) for line in raw.decode().splitlines())}
    blobs = keys(args.oeis)
    prior = previous_panel(blobs, args.loda)
    research = git(args.sdk, "grep", "-IhoE", r"A[0-9]{6}", SDK_TREE, "--", "docs/research")
    documented = set(research.decode().splitlines())
    excluded = set(old_values).union(prior, documented)
    candidates = heapq.nsmallest(4096 if args.continue_after_implicit else 2048,
            (key for key in blobs if key not in excluded),
            key=lambda k: (sha(("Regelsuche-OEIS-external-transfer-v1/" + k).encode()), k))
    # Fetch all prior entries. Fetch candidate blobs lazily by batches while scanning in frozen order.
    prefetch(args.oeis, (blobs[k] for k in prior))
    signatures_old = set()
    for values in old_values.values():
        signatures_old.update(signatures(values))
    for _, _, values in read_entries(args.oeis, prior, blobs):
        signatures_old.update(signatures(values))
    target = 512
    if args.continue_after:
        previous = args.continue_after / "manifest.tsv"
        if sha(previous.read_bytes()) != "9e42c3231092940840faca2aeb9565b8b1bf16fdee243c2602ca06827ceddc18":
            raise ValueError("expected the frozen independent 512-entry panel")
        known = [r["identifier"] for r in read_tsv(previous)]
        if candidates[1045] != known[-1]:
            raise ValueError("unexpected cut between catalogue panels")
        prefetch(args.oeis, (blobs[k] for k in known))
        for _, _, values in read_entries(args.oeis, known, blobs):
            signatures_old.update(signatures(values))
        candidates = candidates[1046:]
        target = 128
    if args.continue_after_products:
        if not args.continue_after:
            raise ValueError("supply the earlier 512-entry panel as well")
        manifest = args.continue_after_products / "manifest.tsv"
        if sha(manifest.read_bytes()) != "1e2c609c6c30ec1937c523ce1dbecc9e99ba9b5372f556cf6a48a790d5224bb7":
            raise ValueError("expected the frozen 128-entry difference-product panel")
        earlier = [r["identifier"] for r in read_tsv(manifest)]
        if candidates[258] != earlier[-1]:
            raise ValueError("unexpected end of the difference-product panel")
        prefetch(args.oeis, (blobs[k] for k in earlier))
        for _, _, values in read_entries(args.oeis, earlier, blobs):
            signatures_old.update(signatures(values))
        candidates = candidates[259:]
    if args.continue_after_implicit:
        if not args.continue_after_products:
            raise ValueError("supply both preceding transfer panels")
        manifest = args.continue_after_implicit / "manifest.tsv"
        if sha(manifest.read_bytes()) != "21b719fd820f3aca4c5f7e56e932b1df98bb50d5035cc94d28fa250d096c51e2":
            raise ValueError("expected the published sparse-implicit transfer panel")
        earlier = [row["identifier"] for row in read_tsv(manifest)]
        if candidates[263] != earlier[-1]:
            raise ValueError("unexpected end of the sparse-implicit panel")
        prefetch(args.oeis, (blobs[key] for key in earlier))
        for _, _, values in read_entries(args.oeis, earlier, blobs):
            signatures_old.update(signatures(values))
        candidates = candidates[264:]
        target = 1000
    signatures_panel = set()
    counts = Counter(dict.fromkeys(("examined", "insufficient_or_inactive", "previous_affine_window",
                                    "within_panel_affine_window", "included"), 0))
    inputs, answers, manifest = [], [], []
    for batch in range(0, len(candidates), 256):
        group = candidates[batch:batch+256]
        prefetch(args.oeis, (blobs[k] for k in group))
        for key, offset, values in read_entries(args.oeis, group, blobs):
            counts["examined"] += 1
            if offset is None or len(values) < 35:
                counts["insufficient_or_inactive"] += 1
                continue
            fingerprints = set(signatures(values[:25]))
            if fingerprints & signatures_old:
                counts["previous_affine_window"] += 1
                continue
            if fingerprints & signatures_panel:
                counts["within_panel_affine_window"] += 1
                continue
            signatures_panel.update(fingerprints)
            anonymous = f"hold{len(inputs)+1:04d}"
            inputs.append((anonymous, offset, ",".join(map(str, values[:25]))))
            answers.append((anonymous, ",".join(map(str, values[25:35]))))
            manifest.append((anonymous, key, blobs[key]))
            counts["included"] += 1
            if len(inputs) == target:
                break
        if len(inputs) == target:
            break
    args.output.mkdir(parents=True, exist_ok=False)
    write_tsv(args.output / "inputs.tsv", ("case", "first_index", "prefix"), inputs)
    write_tsv(args.output / "answers.tsv", ("case", "suffix"), answers)
    write_tsv(args.output / "manifest.tsv", ("case", "identifier", "catalogue_blob"), manifest)
    output = dict(catalogue_size=len(blobs), prior_tm=len(old_values), prior_loda=len(prior),
                  prior_documented=len(documented), excluded_ids_in_catalogue=len(excluded & set(blobs)),
                  selection=dict(counts), hashes={f"{n}.tsv": sha((args.output / f"{n}.tsv").read_bytes())
                                               for n in ("inputs", "answers", "manifest")})
    (args.output / "selection.json").write_text(json.dumps(output, indent=2) + "\n")
    print(json.dumps(output, indent=2))


def read_tsv(path):
    with path.open(encoding="utf-8", newline="") as f:
        return list(csv.DictReader(f, delimiter="\t"))


def score(directory):
    frozen = json.loads((directory / "selection.json").read_text())
    for name, digest in frozen["hashes"].items():
        if sha((directory / name).read_bytes()) != digest:
            raise ValueError(f"frozen {name} changed")
    answers = {r["case"]: r["suffix"] for r in read_tsv(directory / "answers.tsv")}
    forecasts = [r for r in read_tsv(directory / "predictions.tsv") if r["horizon"] == "10"]
    if [r["case"] for r in forecasts] != list(answers):
        raise ValueError("missing, repeated or reordered forecasts")
    manifest = read_tsv(directory / "manifest.tsv")
    if [r["case"] for r in manifest] != list(answers):
        raise ValueError("manifest and answers differ")
    counts = {arm: Counter() for arm in ("interleaved", "delayed")}
    transitions = Counter()
    details = []
    for row, entry in zip(forecasts, manifest, strict=True):
        results = []
        for arm in counts:
            evidence = row[arm]
            if evidence != "-" and len(evidence.split(",")) != 10:
                raise ValueError("partial forecast")
            outcome = "abstain" if evidence == "-" else "correct" if evidence == answers[row["case"]] else "wrong"
            counts[arm][outcome] += 1
            results.append(outcome)
        transitions[tuple(results)] += 1
        details.append((row["case"], entry["identifier"], entry["catalogue_blob"], *results))
    write_tsv(directory / "cases.tsv",
              ("case", "identifier", "catalogue_blob", "interleaved", "delayed"), details)
    summary = dict(selection=frozen, forecasts_sha256=sha((directory/"predictions.tsv").read_bytes()),
                   counts=counts, paired={f"{a}_to_{b}": c for (a,b),c in sorted(transitions.items())})
    (directory / "results.json").write_text(json.dumps(summary, indent=2) + "\n")
    print(json.dumps(summary, indent=2))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    first = sub.add_parser("prepare")
    for flag in ("tm","oeis","loda","sdk","output"):
        first.add_argument("--" + flag, required=True, type=Path)
    first.add_argument("--continue-after", type=Path, help="continue the frozen order after the earlier 512 cases")
    first.add_argument("--continue-after-products", type=Path, help="also exclude the next 128 published cases")
    first.add_argument("--continue-after-implicit", type=Path, help="select 1,000 cases after all three frozen panels")
    fit = sub.add_parser("fit")
    fit.add_argument("--java",default="java")
    fit.add_argument("--classpath",required=True)
    fit.add_argument("inputs",type=Path)
    fit.add_argument("predictions",type=Path)
    last = sub.add_parser("score")
    last.add_argument("directory",type=Path)
    args = parser.parse_args()
    if args.command == "prepare":
        prepare(args)
    elif args.command == "fit":
        if args.predictions.exists():
            raise ValueError("provide a fresh output for the frozen predictions")
        subprocess.run([args.java, "-Xmx256m", "-XX:ActiveProcessorCount=2","-cp",args.classpath,MAIN,
                        str(args.inputs),str(args.predictions)],check=True)
    else:
        score(args.directory)


if __name__ == "__main__":
    main()
