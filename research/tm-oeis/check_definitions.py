#!/usr/bin/env python3
"""Independently challenge short reference matches using their published OEIS definitions."""
import argparse
from decimal import Decimal, localcontext
from math import isqrt
from pathlib import Path
import subprocess


def beatty(count):
    with localcontext() as ctx:
        ctx.prec = 65
        gamma = Decimal("0.577215664901532860606512090082402431042159335939923598805767234884")
        for n in range(1, count + 1):
            yield int(n * (1 + gamma * gamma))


def prime_values(count):
    found = 0
    m = 0
    while found < count:
        v = 4*m*m - 152*m + 1487 + (6*m - 114)*((-1)**m)
        m += 1
        if v > 1 and all(v % p for p in range(2,isqrt(v) + 1)):
            yield v
            found += 1


def square_spiral(count):
    for n in range(count):
        yield (16*n**3 + 24*n**2 + 20*n + 3) // 3


def six_cycle(count):
    cycle = (1,5,3,6,2,4)
    for n in range(count):
        yield cycle[n % 6]


def compare(loda, directory, key, expected, count):
    values = list(expected(count))
    source = directory / (key + ".txt")
    reference = source.read_text().splitlines()
    offset = int(reference[0].split()[0])
    for row, value in zip(reference, values):
        if int(row.split()[1]) != value:
            raise ValueError(f"reference definition disagrees with {key} source terms")
    actual = subprocess.run([loda, "eval", directory / (key + ".asm"), "-b", "-t", str(count)], check=True,
                            capture_output=True, text=True, timeout=120).stdout.splitlines()
    if len(actual) != count:
        raise ValueError(f"incomplete LODA output for {key}")
    for i,(row, value) in enumerate(zip(actual,values), offset):
        idx, prediction = map(int, row.split())
        if i != idx:
            raise ValueError(f"wrong LODA offset for {key}")
        if prediction != value:
            return key, i, value, prediction
    return key, "all", count


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("run", type=Path, help="TM result directory produced by loda_panel.py")
    p.add_argument("--loda", default="loda")
    p.add_argument("--recent", action="store_true", help="use the independent recent-catalogue challenge")
    args = p.parse_args()
    cases = (("A400618", square_spiral, 1000), ("A401353", six_cycle, 1000)) if args.recent else (
        ("A059557", beatty, 5000), ("A060981", prime_values, 1000))
    for key, ref, n in cases:
        print(*compare(args.loda, args.run, key, ref, n), sep="\t")
