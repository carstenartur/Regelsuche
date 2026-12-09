"""Generate aligned modular observations and their independently fitted directions."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

import sympy


def select_primes(count, step):
    primes = [998244353, 1004535809]
    k = 1_000_000_000 // step
    while len(primes) < count:
        p = step * k + 1
        k -= 1
        if p not in primes and sympy.isprime(p):
            primes.append(p)
    return primes


def generate(prime, height, order, train, root, cache):
    name = f"{prime}-{order}-{order}.tsv"
    table = cache / f"{prime}-widths.tsv"
    log = cache / f"{prime}.log"
    result = cache / name
    if all(path.is_file() for path in (result, table, log)):
        return
    with TemporaryDirectory(dir=cache) as tmp:
        folder = Path(tmp)
        with (folder / table.name).open("w") as out:
            subprocess.run([root / "widths", str(train + 50), str(height), str(prime), str(sympy.primitive_root(prime))],
                           stdout=out, check=True)
        with (folder / log.name).open("w") as out:
            subprocess.run([root / "relations", folder / table.name, str(height), str(train),
                            str(order), str(order), folder / str(prime), str(prime)], stdout=out, check=True)
        if not (folder / name).is_file():
            raise ArithmeticError(f"expected a unique validated direction at prime {prime}")
        (folder / table.name).replace(table)
        (folder / log.name).replace(log)
        (folder / name).replace(result)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("count", type=int)
    parser.add_argument("height", type=int, nargs="?", choices=(8, 9), default=8)
    parser.add_argument("--workers", type=int, default=4)
    args = parser.parse_args()
    if args.count < 3 or args.workers < 1:
        parser.error("at least three fields and one worker required")
    root = Path(__file__).resolve().parent
    order, train, step = (6, 1050, 4096) if args.height == 8 else (8, 2770, 8192)
    cache = root / ("image-cache" if args.height == 8 else "nine-image-cache")
    cache.mkdir(exist_ok=True)
    primes = select_primes(args.count, step)
    with ThreadPoolExecutor(max_workers=args.workers) as executor:
        list(executor.map(lambda p: generate(p, args.height, order, train, root, cache), primes))
    (cache / "primes.txt").write_text("".join(f"{p}\n" for p in primes), encoding="utf-8")


if __name__ == "__main__":
    main()
