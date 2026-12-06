"""Replay two submitted exports and two previously rejected exports using pinned catalogue sources."""
import argparse
import json
from pathlib import Path
import subprocess
import sys
import tempfile
from types import SimpleNamespace

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parent))
sys.path.insert(0, str(here.parents[3] / "scripts"))
from check_definitions import beatty, prime_values
from loda_verify import judge

OEIS = "bad7b4f6390ba97a8a74ae5622c6dd7da5606216"
SUBMISSION = "d86d30cf788da68fe7c850d82d89ce1ce9002cfc"
CATALOGUE = "f1b383b2344ab03ae8f79f41289360a6bd4394bd"


def git(repo, *args):
    return subprocess.check_output(["git", "-C", repo, *args])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("programs", "oeis", "submission", "recent", "tm"):
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--loda", default="loda")
    args = parser.parse_args()
    if git(args.programs, "rev-parse", "HEAD").decode().strip() != CATALOGUE:
        parser.error("use the original LODA catalogue revision")
    results = []
    with tempfile.TemporaryDirectory() as directory:
        tmp = Path(directory)
        for key in ("A400618", "A401353", "A059557", "A060981"):
            positive = key in ("A400618", "A401353")
            terms = (args.recent if positive else args.tm) / (key + ".txt")
            candidate = tmp / (key + ".asm")
            entry = extended = None
            if positive:
                candidate.write_bytes(git(args.submission, "show", f"{SUBMISSION}:oeis/{key[1:4]}/{key}.asm"))
                entry = tmp / (key + ".seq")
                entry.write_bytes(git(args.oeis, "show", f"{OEIS}:seq/{key[:4]}/{key}.seq"))
            else:
                candidate = args.tm / (key + ".asm")
                extended = tmp / (key + ".txt")
                offset = int(terms.read_text().split()[0])
                values = beatty(2500) if key == "A059557" else prime_values(100)
                extended.write_text("".join(f"{i} {v}\n" for i, v in enumerate(values, offset)))
            result = judge(SimpleNamespace(identifier=key, candidate=candidate, terms=terms,
                           programs=args.programs, observed=25, oeis_entry=entry, extended_reference=extended,
                           loda=args.loda, timeout=120))
            if "candidate" in result:
                del result["candidate"]["native_time"]
            results.append(result)
    print(json.dumps(results, indent=2, ensure_ascii=False))


if __name__ == "__main__":
    main()
