"""Fit one solver on a directory of anonymous numeric matrices, with a wall limit on one core."""
import argparse
import csv
from contextlib import ExitStack
import hashlib
import os
import queue
import signal
import subprocess
import struct
import tempfile
import sys
import threading
import time
from pathlib import Path


class Worker:
    def __init__(self, command):
        self.start = time.monotonic()
        self.process = subprocess.Popen(command, text=True, bufsize=1, stdin=subprocess.PIPE,
                                        stdout=subprocess.PIPE, start_new_session=True)
        self.messages = queue.Queue()
        threading.Thread(target=self.read, daemon=True).start()
        try:
            if self.next(900) != "READY":
                raise RuntimeError("worker did not initialize")
        except BaseException:
            self.close()
            raise
        self.startup = time.monotonic() - self.start

    def read(self):
        for line in self.process.stdout:
            if line.startswith("ERBENCH\t"):
                self.messages.put(line.rstrip("\n").split("\t", 1)[1])
        self.messages.put(None)

    def next(self, timeout):
        message = self.messages.get(timeout=timeout)
        if message is None:
            raise RuntimeError("worker exited")
        return message

    def solve(self, path, seconds):
        self.process.stdin.write(str(path.resolve()) + "\n")
        self.process.stdin.flush()
        return self.next(seconds)

    def close(self):
        if self.process.poll() is None:
            os.killpg(self.process.pid, signal.SIGKILL)
        self.process.wait()
        self.process.stdin.close()
        self.process.stdout.close()


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("train", type=Path)
    p.add_argument("output", type=Path)
    java_solvers = ("baseline", "joint", "stable", "recombined", "expanded", "expanded-stable", "projected", "decimal", "nested",
                    "inner", "shared", "translated", "recovered", "exact", "multi", "observed", "rounded")
    p.add_argument("solver", choices=(*java_solvers, "ols", "affine", "pysr", "udfs", "zero", "mean", "median", "interpolation"))
    p.add_argument("--java-classpath", help="include SDK test-classes and reactor classes")
    p.add_argument("--portfolio", type=Path, help="new directory for every ranked formula of a Java solver")
    p.add_argument("--audit", type=Path, help="save the ordinary choice and all rational replay ranks (observed profile)")
    p.add_argument("--seconds", type=float, default=45)
    p.add_argument("--core", type=int, default=min(os.sched_getaffinity(0)))
    args = p.parse_args()
    if args.audit and args.solver != "observed":
        p.error("--audit requires the observed profile")
    if args.seconds <= 0:
        p.error("positive time limit required")
    os.sched_setaffinity(0, {args.core})
    for name in ["OMP_NUM_THREADS", "OPENBLAS_NUM_THREADS", "MKL_NUM_THREADS", "JULIA_NUM_THREADS"]:
        os.environ[name] = "1"
    if args.solver not in java_solvers:
        if args.portfolio:
            p.error("--portfolio requires a Java solver")
        cmd = [sys.executable, str(Path(__file__).with_name("external.py")), args.solver]
    else:
        if not args.java_classpath:
            p.error("Java solver requires --java-classpath")
        cmd = ["java", "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp", args.java_classpath,
               "de.regelsuche.sdk.discovery.ErbenchRegressor", args.solver]
        if args.portfolio:
            args.portfolio.mkdir(exist_ok=False)
            cmd.append(str(args.portfolio.resolve()))
    paths = sorted(args.train.glob("*.bin"))
    if not paths:
        p.error("no training matrices")
    worker = None
    warm = tempfile.NamedTemporaryFile(prefix="erbench-startup-", suffix=".bin", delete=False)
    with warm:
        warm.write(struct.pack(">ii", 64, 2))
        for i in range(64):
            a, b = i / 63., ((17 * i) % 64) / 63.
            warm.write(struct.pack(">ddd", a, b, a + b))
    try:
        with ExitStack() as files:
            stream = files.enter_context(args.output.open("x", newline=""))
            header = ["id", "train_sha256", "solver", "status", "startup_seconds", "fit_seconds", "expression"]
            audit = None
            if args.audit:
                header.extend(["ranked_count", "observed_ranks"])
                audit = csv.writer(files.enter_context(args.audit.open("x", newline="")), delimiter="\t", lineterminator="\n")
                audit.writerow(header)
            out = csv.writer(stream, delimiter="\t", lineterminator="\n")
            out.writerow(header)
            for path in paths:
                startup = 0
                if worker is None:
                    worker = Worker(cmd)
                    warmup = worker.solve(Path(warm.name), 300)
                    if args.portfolio:
                        (args.portfolio / (Path(warm.name).name + ".tsv")).unlink(missing_ok=True)
                    if warmup == "FIT_ERROR" or (not warmup and args.solver not in ("interpolation", "affine")):
                        raise RuntimeError("solver failed the initialization fit; verify the installation")
                    startup = time.monotonic() - worker.start
                start = time.monotonic()
                ordinary = ranked_count = ranks = ""
                try:
                    model = worker.solve(path, args.seconds)
                    if args.solver == "observed" and model != "FIT_ERROR":
                        model, ordinary, ranked_count, ranks = model.split("\t")
                    status = "ok" if model else "abstain"
                    if model == "FIT_ERROR":
                        status, model = "error", ""
                except (queue.Empty, BrokenPipeError, RuntimeError) as err:
                    status = "timeout" if isinstance(err, queue.Empty) else "error"
                    model = ""
                    worker.close()
                    worker = None
                digest = hashlib.sha256(path.read_bytes()).hexdigest()
                times = [round(startup, 6), round(time.monotonic() - start, 6)]
                evidence = [ranked_count, ranks] if audit else []
                if audit:
                    audit.writerow([path.stem, digest, "multi", status, *times, ordinary, *evidence])
                out.writerow([path.stem, digest, args.solver, status, *times, model, *evidence])
                stream.flush()
    finally:
        Path(warm.name).unlink(missing_ok=True)
        if worker is not None:
            worker.close()


if __name__ == "__main__":
    main()
