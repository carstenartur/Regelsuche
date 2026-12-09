"""Freeze, fit and replay the registered study without opening scoring during fitting."""
import argparse
from contextlib import ExitStack
import csv
import importlib.metadata
import json
import os
from pathlib import Path
import queue
import signal
import struct
import subprocess
import sys
import threading
import time

from study import ARMS, BUDGETS, REPO, evidence_paths, git_revision, read_table, sha, source_freeze, training_ids, verify, write_json, write_table

DRIVER = "de.regelsuche.sdk.discovery.AdaptiveErbenchStudy"
FIELDS = ("id", "train_sha256", "solver", "status", "startup_seconds", "fit_seconds", "expression",
          "selected_rank", "ranked", "complexity", "parameters", "nonportable_candidates", "termination",
          "fallback", "exit_code", "diagnostic")


class Worker:
    def __init__(self, command, log):
        self.started = time.monotonic()
        self.log = log.open("xb")
        self.process = subprocess.Popen(command, text=True, bufsize=1, stdin=subprocess.PIPE,
                                        stdout=subprocess.PIPE, stderr=self.log, start_new_session=True)
        self.messages = queue.Queue()
        threading.Thread(target=self.read, daemon=True).start()
        try:
            if self.next(180) != "READY":
                raise RuntimeError("worker did not initialize")
        except BaseException:
            self.close()
            raise

    def read(self):
        for line in self.process.stdout:
            if line.startswith("ERBENCH\t"):
                self.messages.put(line.rstrip("\n").split("\t", 1)[1])
        self.messages.put(None)

    def next(self, seconds):
        value = self.messages.get(timeout=seconds)
        if value is None:
            raise RuntimeError("worker exited with code " + str(self.process.poll()))
        return value

    def request(self, text, seconds):
        self.process.stdin.write(str(text) + "\n")
        self.process.stdin.flush()
        return json.loads(self.next(seconds))

    def close(self):
        if self.process.poll() is None:
            os.killpg(self.process.pid, signal.SIGKILL)
        self.process.wait()
        self.process.stdin.close()
        self.process.stdout.close()
        self.log.close()


def command(classpath, mode, arm, directory):
    return ["java", "-XX:ActiveProcessorCount=1", "-Xmx768m", "-cp", classpath,
            DRIVER, mode, arm, str(directory.resolve())]


def freeze_source(args):
    cp = args.classpath_file.read_text().strip()
    tracked = subprocess.check_output(["git", "-C", str(REPO), "ls-files"], text=True).splitlines()
    changed = subprocess.check_output(["git", "-C", str(REPO), "diff", "--name-only", "HEAD"], text=True).splitlines()
    relevant = lambda n: n.endswith((".java", ".py", "pom.xml")) or n == "docs/research/adaptive-erbench/protocol.md"
    if any(relevant(name) for name in changed):
        raise ValueError("commit the runtime and protocol before source freeze")
    files = {str((REPO / n).resolve()): sha(REPO / n) for n in tracked if relevant(n)}
    for entry in cp.split(os.pathsep):
        path = Path(entry).resolve()
        if path.is_file():
            files[str(path)] = sha(path)
        elif path.is_dir():
            for item in sorted(path.rglob("*.class")):
                files[str(item)] = sha(item)
        else:
            raise ValueError("classpath entry is missing: " + entry)
    versions = {name: importlib.metadata.version(name) for name in ("numpy", "scipy", "pandas", "scikit-learn", "sympy", "tqdm", "zss", "six")}
    value = dict(schema="adaptive-erbench-source/v1", revision=git_revision(REPO), arms=list(ARMS), budgets=BUDGETS,
                 classpath=cp, files=files, python=sys.version, python_packages=versions,
                 java=subprocess.check_output(["java", "-version"], stderr=subprocess.STDOUT, text=True),
                 process_seconds=45, logical_cpus=1, heap_mib=768)
    write_json(args.output, value)
    print(json.dumps({"source_freeze": str(args.output), "revision": value["revision"], "hashed_files": len(files)}))


def fit(args):
    frozen = source_freeze(args.source_freeze)
    work = args.work.resolve()
    plan, ids = training_ids(work)
    warm = work / "warmup.bin"
    with warm.open("xb") as stream:
        stream.write(struct.pack(">ii", 64, 2))
        for i in range(64):
            a, b = i / 63, ((17 * i) % 64) / 63
            stream.write(struct.pack(">ddd", a, b, a + b))
    (work / "logs").mkdir()
    with ExitStack() as stack:
        outputs = {}
        for arm in ARMS:
            (work / arm).mkdir()
            stream = stack.enter_context((work / (arm + ".tsv")).open("x", newline=""))
            writer = csv.DictWriter(stream, fieldnames=FIELDS, delimiter="\t", lineterminator="\n")
            writer.writeheader()
            outputs[arm] = stream, writer
        for segment, keys in enumerate(plan["segments"]):
            arms = ARMS if segment % 2 == 0 else tuple(reversed(ARMS))
            for arm in arms:
                worker, generation = None, 0
                try:
                    for key in sorted(keys):
                        startup = 0
                        if worker is None:
                            generation += 1
                            worker = Worker(command(frozen["classpath"], "fit", arm, work / arm),
                                            work / "logs" / f"{arm}-{segment}-{generation}.stderr")
                            initialized = worker.request(warm, 120)
                            if initialized["status"] != "ok":
                                raise RuntimeError("warmup failed: " + str(initialized))
                            startup = time.monotonic() - worker.started
                            for suffix in ("portfolio/warmup.tsv.gz", "trace/warmup.json"):
                                (work / arm / suffix).unlink()
                        path = work / "panel/train" / (key + ".bin")
                        started = time.monotonic()
                        exit_code, diagnostic = "", ""
                        try:
                            result = worker.request(path, 45)
                        except (queue.Empty, BrokenPipeError, RuntimeError) as error:
                            result = {"status": "timeout" if isinstance(error, queue.Empty) else "error"}
                            diagnostic = type(error).__name__ + ": " + str(error)
                            exit_code = worker.process.poll()
                            worker.close()
                            worker = None
                        seconds = time.monotonic() - started
                        if result["status"] != "ok":
                            # Preserve unusable partial output, but keep it out of native reconstruction.
                            for suffix in (f"portfolio/{key}.tsv.gz", f"trace/{key}.json"):
                                partial = work / arm / suffix
                                if partial.exists():
                                    failed = work / "failed" / arm / suffix
                                    failed.parent.mkdir(parents=True, exist_ok=True)
                                    partial.rename(failed)
                            trace = work / arm / "trace" / (key + ".json")
                            trace.parent.mkdir(exist_ok=True)
                            write_json(trace, {"id": key, "status": result["status"], "diagnostic": diagnostic or result.get("diagnostic", ""),
                                               "train_sha256": sha(path), "exit_code": exit_code})
                        row = {field: result.get(field, "") for field in FIELDS}
                        row.update(id=key, train_sha256=sha(path), solver=arm,
                                   startup_seconds=round(startup, 6), fit_seconds=round(seconds, 6),
                                   exit_code=exit_code, diagnostic=diagnostic or result.get("diagnostic", ""))
                        outputs[arm][1].writerow(row)
                        outputs[arm][0].flush()
                    print(json.dumps({"segment": segment, "arm": arm, "completed": len(keys)}), flush=True)
                finally:
                    if worker is not None:
                        worker.close()
    warm.unlink()
    source_freeze(args.source_freeze)


def freeze(args):
    source_freeze(args.source_freeze)
    work = args.work.resolve()
    plan, ids = training_ids(work)
    value = dict(schema="adaptive-erbench-fit/v1", source_freeze=str(args.source_freeze.resolve()),
                 source_freeze_sha256=sha(args.source_freeze), arms=list(ARMS), ids=ids,
                 panel_sha256=sha(work / "panel.json"),
                 evidence={str(p.relative_to(work)): sha(p) for p in evidence_paths(work)},
                 training={"panel/train/" + key + ".bin": sha(work / "panel/train" / (key + ".bin")) for key in ids})
    write_json(work / "frozen.json", value)
    verify(work)
    print(json.dumps({"panel": plan["panel"], "frozen_draws": len(ids), "arms": len(ARMS)}))


def materialize_scoring(work):
    _, ids, _ = verify(work)
    output = work / "panel/scoring"
    output.mkdir()
    manifest = {}
    for part in sorted((work / "parts").glob("*/scoring")):
        entries = json.loads((part / "manifest.json").read_text())
        if manifest.keys() & entries.keys():
            raise ValueError("duplicate scoring ID")
        for key, entry in entries.items():
            if sha(work / "panel/train" / (key + ".bin")) != entry["train_sha256"]:
                raise ValueError("scoring/training hash mismatch")
            (output / (key + ".bin")).hardlink_to(part / (key + ".bin"))
        manifest.update(entries)
    if sorted(manifest) != ids:
        raise ValueError("incomplete scoring panel")
    write_json(output / "manifest.json", manifest)


def native(args):
    work = args.work.resolve()
    _, ids, _ = verify(work)
    frozen = source_freeze(json.loads((work / "frozen.json").read_text())["source_freeze"])
    materialize_scoring(work)
    rows = []
    worker = None
    generation = 0
    try:
        for key in ids:
            if worker is None:
                generation += 1
                worker = Worker(command(frozen["classpath"], "native", "unused", work),
                                work / "logs" / f"native-{generation}.stderr")
            start = time.monotonic()
            try:
                value = worker.request(key, 120)
            except (queue.Empty, BrokenPipeError, RuntimeError) as error:
                value = {"status": "error", "diagnostic": type(error).__name__ + ": " + str(error)}
                worker.close()
                worker = None
            row = {name: value.get(name, "") for name in ("status", "unavailable_candidates", "unavailable_selected", "arms", "diagnostic")}
            row.update(id=key, evaluation_seconds=round(time.monotonic() - start, 6))
            rows.append(row)
            if len(rows) % 32 == 0:
                print(json.dumps({"native_draws": len(rows), "total": len(ids)}), flush=True)
    finally:
        if worker is not None:
            worker.close()
    write_table(work / "native-status.tsv", rows)
    verify(work)
    files = [work / "native-status.tsv", *sorted((work / "native").rglob("*"))]
    write_json(work / "native-frozen.json", {str(p.relative_to(work)): sha(p) for p in files if p.is_file()})
    print(json.dumps({"native_completed": len(rows), "method_failures": sum(r["status"] != "ok" for r in rows)}))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="action", required=True)
    source = sub.add_parser("freeze-source")
    source.add_argument("output", type=Path)
    source.add_argument("--classpath-file", type=Path, required=True)
    for name in ("fit", "freeze", "native", "verify"):
        part = sub.add_parser(name)
        part.add_argument("work", type=Path)
        if name in ("fit", "freeze"):
            part.add_argument("--source-freeze", type=Path, required=True)
        if name in ("fit", "native"):
            part.add_argument("--core", type=int, default=min(os.sched_getaffinity(0)))
    args = parser.parse_args()
    if args.action in ("fit", "native"):
        os.sched_setaffinity(0, {args.core})
    if args.action == "verify":
        plan, ids, _ = verify(args.work)
        print(json.dumps({"verified": plan["panel"], "draws": len(ids)}))
    else:
        globals()[args.action.replace("-", "_")](args)


if __name__ == "__main__":
    main()
