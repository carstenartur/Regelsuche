#!/usr/bin/env python3
"""Compare the learned and catalogue implementations with Dana Scott's independent order-nine law."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess


def native(interpreter, program, length, *extra):
    command = [interpreter, "eval", str(program), "-t", str(length), "-b", "-l", "error", *extra]
    result = subprocess.run(command, text=True, capture_output=True, check=True)
    rows = [tuple(map(int, row.split())) for row in result.stdout.splitlines()]
    if len(rows) != length or any(len(row) != 2 or row[0] != i for i, row in enumerate(rows)):
        raise ValueError(f"incomplete native table for {program.name}")
    return [value for _, value in rows]


def measure(interpreter, program, reference):
    if native(interpreter, program, len(reference)) != reference:
        raise ValueError(f"{program.name} disagrees with the order-nine reference")
    raw = program.read_bytes()
    instructions = [line for line in raw.decode().splitlines() if line.strip() and not line.lstrip().startswith((";", "#"))]
    steps = native(interpreter, program, len(reference), "-s")
    return dict(sha256=hashlib.sha256(raw).hexdigest(), instructions=len(instructions), steps=sum(steps),
                matched=len(reference), last_index=len(reference)-1)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("loda")
    parser.add_argument("learned", type=Path)
    parser.add_argument("catalogue", type=Path)
    parser.add_argument("--count", type=int, default=256)
    args = parser.parse_args()
    if args.count < 9:
        parser.error("at least nine values are needed")
    terms = [1, 1, 1, 1, 2, 3, 5, 13, 22]
    while len(terms) < args.count:
        terms.append(10 * (terms[-3] - terms[-6]) + terms[-9])
    print(json.dumps({name: measure(args.loda, program, terms)
                      for name, program in (("sdk", args.learned), ("catalogue", args.catalogue))}, indent=2))
