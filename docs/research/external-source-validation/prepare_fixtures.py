"""Extract the pinned, data-only test inputs with Python 3.10+ and its standard library."""

import argparse
import hashlib
import io
import pickle
import re
import urllib.request
import zipfile
import zlib
from fractions import Fraction
from pathlib import Path

MATHREPO = "https://mathrepo.mis.mpg.de/_downloads/"
SOURCES = {
    "mass.zip": ("https://zenodo.org/records/23121777/files/mass_spring_data.zip",
                 "f56d4d597311bb5cb8b53512a5d1108f36409794d383fbb9070f0d7ebdc5e6e6"),
    "counterexample-A.sobj": (MATHREPO + "6485c8fcec046823b7ca1dfba4cddb3f/counterexample-A.sobj",
                              "80e2cfd2dfb2e12a17c4e95b6d9023c82bbff732ae02e3790d6d59804ae4654d"),
    "counterexample-P.sobj": (MATHREPO + "bef8c82feea9bc83566a98a8f10cf004/counterexample-P.sobj",
                              "9307cc54babf06246f85b61663acd2807f58c0962e0b85e15e0e4013820742c6"),
}


def source(cache, name):
    url, expected = SOURCES[name]
    path = cache / name
    if path.exists():
        data = path.read_bytes()
    else:
        with urllib.request.urlopen(url, timeout=45) as response:
            data = response.read()
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"SHA-256 mismatch for {name}")
    if not path.exists():
        path.write_bytes(data)
    return data


class Scalar:
    """Capture a Sage symbolic rational's archive as data, without creating Sage objects."""

    def __setstate__(self, state):
        version, variables, archive = state
        if version != 0 or variables:
            raise ValueError("expected a rational constant")
        literal = archive.split(b"\x00", 2)[1]
        if not re.fullmatch(rb"-?\d+(?:/[1-9]\d*)?", literal):
            raise ValueError("expected a rational constant")
        self.value = Fraction(literal.decode("ascii"))


class DataReader(pickle.Unpickler):
    """Represent Sage constructors as tuples of their arguments; never import one."""

    def find_class(self, module, name):
        if (module, name) == ("sage.symbolic.expression", "Expression"):
            return Scalar
        if module.startswith("sage."):
            return lambda *args: (name, args)
        raise ValueError(f"unexpected global {module}.{name}")


def entries(cache, name):
    payload = zlib.decompress(source(cache, name))
    constructor, args = DataReader(io.BytesIO(payload), encoding="bytes").load()
    if constructor != "unpickle" or args[-1] != 0:
        raise ValueError("unexpected matrix encoding")
    return args[-2]


def gram_table(cache):
    # The authors' notebook computes C=P^T A P and applies the same P^T to the basis.
    size = 45
    matrix = entries(cache, "counterexample-A.sobj")
    perm = list(map(int, entries(cache, "counterexample-P.sobj").split()))
    if len(matrix) != size**2 or len(perm) != size**2 or set(perm) != {0, 1}:
        raise ValueError("invalid source dimensions")
    columns = [perm[j::size] for j in range(size)]
    if any(sum(col) != 1 for col in columns):
        raise ValueError("invalid permutation")
    order = [col.index(1) for col in columns]
    if sorted(order) != list(range(size)):
        raise ValueError("repeated permutation row")
    basis = [(x, y, 8 - x - y) for x in range(8, -1, -1) for y in range(8 - x, -1, -1)]
    rows = []
    for i in order:
        cells = list(basis[i]) + [matrix[i * size + j].value for j in order]
        rows.append("\t".join(map(str, cells)))
    return "\n".join(rows) + "\n"


def time_table(cache):
    with zipfile.ZipFile(io.BytesIO(source(cache, "mass.zip"))) as archive:
        rows = archive.read("mass_spring_data/fig4_damped_record/record_fig4.txt").decode("ascii").splitlines()
    return "time_s\tdisplacement_px\n" + "".join("\t".join(r.split()[:2]) + "\n" for r in rows[2:] if r.strip())


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cache", type=Path, help="directory for the three SHA-256-checked source downloads")
    args = parser.parse_args()
    args.cache.mkdir(parents=True, exist_ok=True)
    root = Path(__file__).resolve().parents[3]
    outputs = [
        (root / "regelsuche-optimization-sdk/src/test/resources/mathrepo-sos/gram.tsv", gram_table(args.cache)),
        (root / "regelsuche-discovery-sdk/src/test/resources/zenodo23121777/time-displacement.tsv", time_table(args.cache)),
    ]
    for path, table in outputs:
        data = table.encode("ascii")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        print(hashlib.sha256(data).hexdigest(), path.relative_to(root))


if __name__ == "__main__":
    main()
