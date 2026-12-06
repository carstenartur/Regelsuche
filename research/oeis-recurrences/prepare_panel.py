"""Rebuild the two offline SDK input files from the pinned catalogue and preregistration."""
import argparse
from pathlib import Path
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
from oeis_prefix import read_catalog


def prepare(catalog, output):
    with catalog.open() as source:
        rows = {identifier: (offset, values) for identifier, offset, values in read_catalog(source)}
    prefixes = ["case\tfirst_index\tprefix"]
    answers = ["case\tsuffix"]
    table = [line.split(" | ") for line in (HERE / "protocol.md").read_text().splitlines()
             if line.startswith("| q")]
    for first, _split, identifier, _family in sorted(table):
        case = first.removeprefix("| ")
        if identifier == "synthetic":
            offset, original = rows["A000045"]
            values = original[:16] + [term + 1 for term in original[16:20]]
        else:
            offset, values = rows[identifier]
        if len(values) < 20:
            raise ValueError(f"missing source terms for {identifier}; report before proceeding")
        prefixes.append(f"{case}\t{offset}\t" + ",".join(map(str, values[:14])))
        answers.append(f"{case}\t" + ",".join(map(str, values[14:20])))
    output.mkdir(exist_ok=True, parents=True)
    (output / "prefixes.tsv").write_text("\n".join(prefixes) + "\n")
    (output / "answers.tsv").write_text("\n".join(answers) + "\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", type=Path, default=HERE / "catalog.tsv")
    parser.add_argument("--output", type=Path, default=ROOT / "regelsuche-discovery-sdk/src/test/resources/oeis-recurrences")
    args = parser.parse_args()
    prepare(args.catalog, args.output)
