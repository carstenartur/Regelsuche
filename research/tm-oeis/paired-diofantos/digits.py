"""Post-hoc definition checks for the two exclusive exact forecasts at five seconds."""
import argparse
import subprocess
from pathlib import Path

from compare import read, write
from dio_worker import forecast, load_source


def radix_groups(n):
    output = 0
    power = 1
    while n:
        n, digit = divmod(n, 11)
        output += digit * power
        power *= 100
    return output


def diagnose(args):
    prefix = {r["case"]: r["prefix"] for r in read(args.panel / "inputs.tsv")}
    cases = {r["identifier"]: r["case"] for r in read(args.panel / "answers.tsv")}
    solver = load_source(args.source)
    rows = []
    for identifier, arm, offset, reference in (
            ("A001704", "implicit", 1, lambda n: int(str(n) + str(n + 1))),
            ("A055649", "diofantos", 0, radix_groups)):
        key = cases[identifier]
        data = prefix[key]
        if arm == "implicit":
            out = subprocess.run([args.java, "-Xmx256m", "-XX:ActiveProcessorCount=1", "-cp", args.classpath,
                                  "SequenceWorker", "implicit", "128"], input=data + "\n", text=True,
                                 capture_output=True, timeout=30, check=True)
            ready, predicted = out.stdout.strip().splitlines()
            if ready != "ready":
                raise ValueError("worker did not initialize")
        else:
            predicted = forecast(solver, list(map(int, data.split(","))), horizon=128)
        future = list(map(int, predicted.split(",")))
        if len(future) != 128:
            raise ValueError("expected 128 forecast terms")
        for n, value in enumerate(future, 25 + offset):
            expected = reference(n)
            if value != expected:
                rows.append((identifier, arm, offset, n, value, expected))
                break
    write(args.output, ["identifier", "arm", "catalogue_offset", "first_wrong_index", "forecast", "definition"], rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("panel", type=Path)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--java", default="java")
    parser.add_argument("--classpath", required=True)
    diagnose(parser.parse_args())
