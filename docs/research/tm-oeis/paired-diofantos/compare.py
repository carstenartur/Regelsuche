"""Freeze inputs, run either solver, then score only complete ten-term forecasts."""
import argparse
import csv
import hashlib
import os
import select
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SHA = "77b1a4d202e1e3bd489fbc2b860be4b9b1c1d438e83094ebe1137d153fc0f98e"
FIB = [0, 1]
for _ in range(33):
    FIB.append(sum(FIB[-2:]))


def write(path, columns, rows):
    with path.open("x", newline="", encoding="utf-8") as stream:
        writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
        writer.writerow(columns)
        writer.writerows(rows)


def read(path):
    with path.open(encoding="utf-8", newline="") as stream:
        return list(csv.DictReader(stream, delimiter="\t"))


def prepare(source, directory, count, salt="Regelsuche-paired-diofantos-20261206/"):
    raw = source.read_bytes()
    if hashlib.sha256(raw).hexdigest() != SHA:
        raise ValueError("unknown source")
    records = {}
    for line in raw.decode().splitlines():
        identifier, numbers = line.split(maxsplit=1)
        key = hashlib.sha256((salt + identifier).encode()).hexdigest()
        if key in records:
            raise ValueError("duplicate identifier")
        records[key] = (identifier, numbers.strip(",").split(","))
    if len(records) != 10_000:
        raise ValueError("incomplete source")
    keys = sorted(records)[:count]
    directory.mkdir(parents=True, exist_ok=False)
    write(directory / "inputs.tsv", ["case", "prefix"], ((k[:24], ",".join(records[k][1][:25])) for k in keys))
    write(directory / "answers.tsv", ["case", "identifier", "truth"],
          ((k[:24], records[k][0], ",".join(records[k][1][25:35])) for k in keys))


def receive(proc, seconds):
    deadline = time.monotonic() + seconds
    chunks = bytearray()
    while True:
        remaining = deadline - time.monotonic()
        if remaining <= 0 or not select.select([proc.stdout], [], [], remaining)[0]:
            raise TimeoutError()
        chunk = os.read(proc.stdout.fileno(), 65536)
        if not chunk:
            raise RuntimeError("worker exited")
        chunks.extend(chunk)
        if chunks.endswith(b"\n"):
            return chunks.decode().strip()


def send(proc, values, seconds):
    proc.stdin.write((values + "\n").encode())
    proc.stdin.flush()
    return receive(proc, seconds)


def stop(proc):
    if proc.poll() is None:
        proc.kill()
    proc.wait()
    proc.stdin.close()
    proc.stdout.close()


def run(args):
    os.sched_setaffinity(0, {args.core})
    env = {**os.environ, "OPENBLAS_NUM_THREADS": "1", "MKL_NUM_THREADS": "1", "OMP_NUM_THREADS": "1"}
    cmd = ([args.java, "-XX:ActiveProcessorCount=1", "-Xmx256m", "-cp", args.classpath, "SequenceWorker", args.arm]
           if args.arm in ("sdk", "implicit", "radix", "polynomial") else [sys.executable, str(ROOT / "dio_worker.py"), str(args.source)])
    proc = None
    try:
        with args.output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.writer(stream, delimiter="\t", lineterminator="\n")
            writer.writerow(["case", "arm", "state", "forecast", "seconds", "startup_seconds"])
            for row in read(args.inputs):
                startup = 0
                if proc is None:
                    start = time.monotonic()
                    proc = subprocess.Popen(cmd, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE)
                    if receive(proc, 45) != "ready" or send(proc, ",".join(map(str,FIB[:25])), 45) != ",".join(map(str,FIB[25:])):
                        raise RuntimeError("worker failed the Fibonacci initialization")
                    startup = time.monotonic() - start
                start = time.monotonic()
                try:
                    result = send(proc, row["prefix"], args.seconds)
                    elapsed = time.monotonic() - start
                    if elapsed > args.seconds:
                        raise TimeoutError()
                    if result != "-" and len(list(map(int, result.split(",")))) != 10:
                        raise ValueError("expected ten integers")
                    state = "abstain" if result == "-" else "forecast"
                except (TimeoutError, RuntimeError, BrokenPipeError, ValueError) as error:
                    elapsed = time.monotonic() - start
                    state, result = ("timeout" if isinstance(error, TimeoutError) else "error"), "-"
                    stop(proc)
                    proc = None
                writer.writerow([row["case"], args.arm, state, result, f"{elapsed:.6f}", f"{startup:.6f}"])
                stream.flush()
    finally:
        if proc is not None:
            stop(proc)


def score(answers, files, output):
    truths = read(answers)
    rows = []
    if len(truths) not in (8, 48, 256) or len({t['case'] for t in truths}) != len(truths):
        raise ValueError("expected a complete registered panel")
    arms = set()
    for path in files:
        predictions = read(path)
        names = {trial["arm"] for trial in predictions}
        if len(names) != 1 or arms.intersection(names):
            raise ValueError("duplicate or mixed arm")
        arms.update(names)
        for trial, truth in zip(predictions, truths, strict=True):
            if trial["case"] != truth["case"]:
                raise ValueError("unpaired prediction")
            state = trial["state"]
            if state == "forecast":
                state = "exact" if truth["truth"] == trial["forecast"] else "wrong"
            rows.append([truth["identifier"], truth["case"], trial["arm"], state, truth["truth"], trial["forecast"],
                         trial["seconds"], trial["startup_seconds"]])
    if "diofantos" not in arms or not {"sdk", "radix"}.intersection(arms) or arms - {"sdk", "diofantos", "implicit", "radix", "polynomial"}:
        raise ValueError("missing or unexpected arm")
    write(output, ["identifier", "case", "arm", "outcome", "truth", "forecast", "seconds", "startup_seconds"], rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest="action", required=True)
    prep = actions.add_parser("prepare")
    prep.add_argument("source", type=Path)
    prep.add_argument("directory", type=Path)
    prep.add_argument("--count", type=int, default=48, choices=(8, 48, 256))
    prep.add_argument("--salt", default="Regelsuche-paired-diofantos-20261206/")
    fit = actions.add_parser("fit")
    fit.add_argument("arm", choices=("sdk", "diofantos", "implicit", "radix", "polynomial"))
    fit.add_argument("inputs", type=Path)
    fit.add_argument("output", type=Path)
    fit.add_argument("--core", type=int, required=True)
    fit.add_argument("--seconds", type=int, default=5, choices=(5, 30))
    fit.add_argument("--source", type=Path)
    fit.add_argument("--java", default="java")
    fit.add_argument("--classpath")
    evaluate = actions.add_parser("score")
    evaluate.add_argument("answers", type=Path)
    evaluate.add_argument("output", type=Path)
    evaluate.add_argument("files", nargs="+", type=Path)
    options = parser.parse_args()
    if options.action == "prepare":
        prepare(options.source, options.directory, options.count, options.salt)
    elif options.action == "fit":
        if options.arm in ("sdk", "implicit", "radix", "polynomial") and not options.classpath or options.arm == "diofantos" and not options.source:
            parser.error("supply --classpath for the SDK and --source for Diofantos")
        run(options)
    else:
        score(options.answers, options.files, options.output)
