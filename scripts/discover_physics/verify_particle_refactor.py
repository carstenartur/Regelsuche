"""Compare old/new Java fits on the 30 preserved public conditions, without any evaluator."""
import argparse
import hashlib
import json
from pathlib import Path
import tarfile

from particle_adapter import Runtime, observations


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def canonical(value):
    return json.dumps(value, sort_keys=True, separators=(",", ":"), allow_nan=False).encode("utf-8")


def archived(run):
    index = json.loads((run / "artifact-index.json").read_text(encoding="utf-8"))
    archive = run / index["archive"]
    if sha256(archive.read_bytes()) != index["archive_sha256"]:
        raise ValueError("archive differs from its publication index")
    entries = {}
    with tarfile.open(archive, "r:xz") as stream:
        for member in stream.getmembers():
            expected = index["entries"][member.name]
            if not member.isfile() or member.name in entries or member.mode != expected["mode"]:
                raise ValueError("unexpected archive entry")
            data = stream.extractfile(member).read()
            if len(data) != expected["bytes"] or sha256(data) != expected["sha256"]:
                raise ValueError("trial bytes differ from their publication index")
            entries[member.name] = data
    if set(entries) != set(index["entries"]):
        raise ValueError("incomplete trial archive")
    return entries


def conditions(evidence):
    original = archived(evidence / "public-v1")
    paired = archived(evidence / "public-v2")
    cases = []
    for name in sorted(original):
        if name.endswith(".json"):
            cases.append(("public-v1/" + name[:-5], original[name], 2, False, None))
    for name in sorted(paired):
        if name.endswith("-uniform.json"):
            prefix = name.removesuffix("-uniform.json")
            for arm, window, weak in (("velocity_w2", 2, False), ("velocity_w8", 8, False),
                                      ("weak_position_w8", 8, True)):
                frozen = json.loads(paired[prefix + "-" + arm + ".fit.json"])
                cases.append(("public-v2/" + prefix + "-" + arm, paired[name], window, weak, frozen))
    if len(cases) != 30:
        raise ValueError("expected all 12 original and 18 paired conditions")
    return cases


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", required=True)
    parser.add_argument("--old-classpath", required=True)
    parser.add_argument("--new-classpath", required=True)
    parser.add_argument("--evidence", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.output.exists():
        parser.error("comparison output must be new")
    old = Runtime((args.java, "-Xmx384m", "-cp", args.old_classpath, "ParticleBridge"))
    new = Runtime((args.java, "-Xmx384m", "-cp", args.new_classpath, "ParticleBridge"))
    rows = []
    for label, tape_bytes, window, weak, frozen in conditions(args.evidence):
        request = dict(mode="fit", trajectories=[observations(record["response"])
                                                for record in json.loads(tape_bytes)],
                       windowIntervals=window, weakPosition=weak)
        before, after = old.call(request), new.call(request)
        row = dict(condition=label, tape_sha256=sha256(tape_bytes), request_sha256=sha256(canonical(request)),
                   old_response_sha256=sha256(canonical(before)), new_response_sha256=sha256(canonical(after)),
                   exact_match=canonical(before) == canonical(after))
        if frozen is not None:
            row["recorded_response_sha256"] = sha256(canonical(frozen))
            row["matches_recorded_fit"] = canonical(before) == canonical(frozen)
        rows.append(row)
        print(label + ": " + ("exact match" if row["exact_match"] else "DIFFERENCE"), flush=True)
    report = dict(schema="regelsuche-particle-refactor-comparison-v1",
                  purpose="post-measurement exact fit regression; no simulator or evaluator access",
                  old_command=list(old.command), new_command=list(new.command),
                  comparison="canonical JSON bytes; no numerical tolerance", conditions=rows,
                  expected_conditions=30, exact_matches=sum(row["exact_match"] for row in rows),
                  recorded_fits_checked=sum("matches_recorded_fit" in row for row in rows),
                  recorded_fits_matched=sum(row.get("matches_recorded_fit", False) for row in rows))
    args.output.write_text(json.dumps(report, sort_keys=True, indent=2) + "\n", encoding="utf-8")
    if report["exact_matches"] != 30 or report["recorded_fits_matched"] != 18:
        raise SystemExit("old/new or recorded fits differ")


if __name__ == "__main__":
    main()
