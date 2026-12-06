#!/usr/bin/env python3
"""Compare a frozen LODA export with independent terms and a pinned loda-programs checkout, locally."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

from loda_definition import catalogue_definition, compare_definition

IDENTIFIER = re.compile(r"A[0-9]{6}")


def git(repo, *args):
    return subprocess.run(["git", "-C", repo, *args], check=True, capture_output=True, text=True).stdout


def listed_ids(repo, revision, name):
    rows = git(repo, "show", f"{revision}:oeis/{name}.txt").splitlines()
    return {line.split(":")[0].strip() for line in rows}


def reference_rows(raw, limit):
    rows = []
    for line in raw.decode("utf-8").splitlines():
        fields = line.partition("#")[0].split()
        if fields:
            index, value = map(int, fields)
            if rows and index != rows[-1][0] + 1:
                raise ValueError("nonconsecutive reference indices")
            rows.append((index, value))
            if len(rows) == limit:
                break
    return rows


def judge(args):
    seq = args.identifier
    if not IDENTIFIER.fullmatch(seq) or args.observed < 1 or args.timeout < 1:
        raise ValueError("invalid sequence id or bounds")
    rev = git(args.programs, "rev-parse", "--verify", "HEAD^{commit}").strip()
    report = {"sequence": seq, "catalogue_revision": rev, "observed": args.observed}
    incumbent = f"oeis/{seq[1:4]}/{seq}.asm"
    exists = bool(git(args.programs, "ls-tree", rev, "--", incumbent).strip())
    if seq in listed_ids(args.programs, rev, "deny"):
        return dict(report, status="denied")
    if seq in listed_ids(args.programs, rev, "protect"):
        return dict(report, status="protected")
    cap = 100000 if seq in listed_ids(args.programs, rev, "full_check") else 1000
    rows = reference_rows(args.terms.read_bytes(), cap)
    if len(rows) <= args.observed:
        raise ValueError("reference must extend beyond the training prefix")
    report.update(incumbent=exists, terms_checked=len(rows), target_cap=cap, held_out=len(rows)-args.observed)
    definition = None
    entry = getattr(args, "oeis_entry", None)
    if entry is not None:
        definition = catalogue_definition(entry.read_bytes(), seq, rows[0][0])
        if definition is None:
            report["definition_check"] = {"status": "unsupported-catalogue-form"}
    if definition and any(definition.term(n) != value for n, value in rows):
        raise ValueError("independent definition disagrees with supplied reference terms")
    extended = []
    long_path = getattr(args, "extended_reference", None)
    if long_path:
        raw = long_path.read_bytes()
        extended = reference_rows(raw, 100000)
        if len(extended) <= len(rows) or extended[:len(rows)] != rows:
            raise ValueError("extended reference must agree with and extend the checked catalogue prefix")
        report["extended_reference"] = dict(sha256=hashlib.sha256(raw).hexdigest(), terms=len(extended))
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        # Populate a private interpreter cache so 'check' compares the supplied reference under its actual offset.
        home = tmp / "home"
        ref = home / "seqs" / "oeis"
        cached = ref / "b" / seq[1:4] / f"b{seq[1:]}.txt"
        cached.parent.mkdir(parents=True)
        cached.write_text("".join(f"{i} {a}\n" for i,a in rows))
        (ref / "offsets").write_text(f"{seq}: {rows[0][0]}\n")
        (home / "programs").symlink_to(args.programs.resolve(), target_is_directory=True)
        env = dict(os.environ, LODA_HOME=str(home))
        def native(command, path, *options):
            proc = subprocess.run([args.loda, command, path, *options], timeout=args.timeout, env=env,
                                  capture_output=True, text=True, check=True)
            return proc.stdout.strip()

        def table(path, steps=False, count=len(rows)):
            params = ["-t", str(count), "-b"]
            if steps:
                params.append("-s")
            return [tuple(map(int,line.split())) for line in native("eval", path, *params).splitlines()]

        def profile(path):
            steps = table(path, True)
            if [n for n,_ in steps] != [n for n,_ in rows]:
                raise ValueError("incomplete step profile")
            code = [s.split(";")[0].strip() for s in path.read_text().splitlines()]
            return {"instructions": sum(bool(s) and not s.startswith("#") for s in code),
                    "steps": sum(v for _,v in steps), "native_time": native("profile", path, "-t", str(len(rows)))}

        candidate = tmp / (seq + ".asm")
        frozen_program = args.candidate.read_bytes().decode("utf-8")
        candidate.write_text(f"; {seq}: Regelsuche candidate\n" + frozen_program, encoding="utf-8")
        try:
            values = table(candidate)
        except subprocess.CalledProcessError as exc:
            return dict(report, status="candidate-execution-error", diagnostic=exc.stdout.strip().splitlines()[-1:])
        except subprocess.TimeoutExpired:
            return dict(report, status="candidate-timeout")
        if values != rows:
            mismatched = next((expected[0] for expected, actual in zip(rows, values) if expected != actual), None)
            return dict(report, status="mismatch", first_mismatch=mismatched)
        if extended:
            try:
                later = table(candidate, count=len(extended))
            except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
                return dict(report, status="extended-reference-inconclusive")
            for expected, actual in zip(extended, later):
                if expected != actual:
                    return dict(report, status="extended-reference-mismatch", first_mismatch=expected[0],
                                expected=expected[1], actual_index=actual[0], actual_value=actual[1])
            if len(later) != len(extended):
                return dict(report, status="extended-reference-inconclusive")
            report["extended_reference"]["status"] = "finite-match"
        if definition:
            evidence = compare_definition(definition, frozen_program, later if extended else values)
            report["definition_check"] = evidence
            if evidence["status"] == "counterexample":
                return dict(report, status="definition-mismatch", first_mismatch=evidence["index"])
        official = native("check", candidate)
        report.update(native_check=official, candidate=profile(candidate))
        if official != "ok":
            return dict(report, status="native-check-inconclusive")
        if not exists:
            return dict(report, status="vacant-reference-match")
        reference = tmp / "incumbent.asm"
        reference.write_text(git(args.programs, "show", f"{rev}:{incumbent}"))
        if table(reference) != rows:
            return dict(report, status="incumbent-mismatch")
        report["existing_program"] = profile(reference)
        metrics = ["instructions", "steps"]
        better = all(report["candidate"][k] <= report["existing_program"][k] for k in metrics)
        strict = any(report["candidate"][k] < report["existing_program"][k] for k in metrics)
        return dict(report, status="pareto-improvement" if better and strict else "verified-existing")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("identifier")
    parser.add_argument("candidate", type=Path)
    parser.add_argument("terms", type=Path, help="independent OEIS-format b-file, indices and values")
    parser.add_argument("--programs", required=True, type=Path, help="loda-programs git checkout")
    parser.add_argument("--observed", required=True, type=int, help="length of fitting prefix")
    parser.add_argument("--extended-reference", type=Path, help="independent longer b-file, up to 100,000 terms")
    parser.add_argument("--oeis-entry", type=Path, help="independent OEIS .seq entry containing a formula or period")
    parser.add_argument("--loda", default="loda")
    parser.add_argument("--timeout", type=int, default=60, help="wall seconds per native command")
    print(json.dumps(judge(parser.parse_args()), indent=2))


if __name__ == "__main__":
    main()
