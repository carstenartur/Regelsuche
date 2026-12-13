"""Exactly two fixed saved training cases, two current-source runtime modes, no scoring."""

import argparse
import base64
import hashlib
import json
import os
from pathlib import Path
import resource
import shutil
import signal
import subprocess
import time

ROOT = Path(__file__).resolve().parents[4]
PRODUCT = "ff7e1a63d138e2e395db6fdcdbf225928e466be3"
CASES = {
    "8b983b02d77225bee7481ee9": "e1dd9663c0471e053e201f7e4ea6e854b27795ada28ef3614d79a2b2453ec40d",
    "bdd9154978a72ca1845be08d": "1655259c5a1a9b0a18d22144bf2227d331655dfc7f1d3e080fa2c52e48a48687",
}
ARMS = ("full", "30000")
CAP = 45


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def write_once(path, value):
    with path.open("x", encoding="utf-8") as stream:
        json.dump(value, stream, indent=2, sort_keys=True)
        stream.write("\n")


def host_state():
    memory = {}
    for line in Path("/proc/meminfo").read_text().splitlines():
        key, value = line.split(":", 1)
        if key in ("MemAvailable", "MemTotal", "SwapFree", "SwapTotal"):
            memory[key] = value.strip()
    return {"loadavg": os.getloadavg(), "memory": memory}


def fields(path):
    result, stages, samples, warnings = {}, [], [], []
    for line in path.read_text(errors="replace").splitlines():
        parts = line.split("\t")
        if len(parts) < 2:
            continue
        if parts[0] == "SAMPLE":
            try:
                samples.append({"elapsed_nanos": int(parts[1]), "cpu_nanos": int(parts[2]), "stack": parts[3:]})
            except (IndexError, ValueError):
                warnings.append("partial sample: " + line)
        elif parts[0] == "STAGE":
            try:
                stages.append({"name": parts[1], "elapsed_nanos": int(parts[2])})
            except (IndexError, ValueError):
                warnings.append("partial stage: " + line)
        else:
            if parts[0] in result:
                warnings.append("duplicate driver field " + parts[0])
                continue
            result[parts[0]] = parts[1]
    result["stages"] = stages
    result["samples"] = samples
    result["parse_warnings"] = warnings
    if "SELECTED_EXPRESSION_BASE64" in result:
        try:
            result["selected_expression"] = base64.b64decode(result["SELECTED_EXPRESSION_BASE64"], validate=True).decode()
        except (ValueError, UnicodeDecodeError):
            warnings.append("partial selected expression")
    return result


def execute(work, training, key, arm, java, classpath, runtime_hash):
    directory = work / (key + "-" + arm)
    directory.mkdir()
    output = directory / "artifacts"
    command = ["taskset", "--cpu-list", "0", str(java), "-Xmx768m", "-XX:ActiveProcessorCount=1",
               "-cp", classpath, "TailFitProbe", str(training), str(output), arm]
    start = {"id": key, "arm": arm, "command": command, "hard_seconds": CAP,
             "training_sha256": sha(training), "runtime_sha256": runtime_hash,
             "started_utc": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()), "host": host_state()}
    write_once(directory / "start.json", start)
    rss = 0
    before_cpu = resource.getrusage(resource.RUSAGE_CHILDREN)
    begin = time.monotonic()
    timed_out = False
    with (directory / "stdout.tsv").open("xb") as stdout, (directory / "stderr.txt").open("xb") as stderr:
        process = subprocess.Popen(command, stdout=stdout, stderr=stderr, start_new_session=True)
        while process.poll() is None:
            remaining = CAP - (time.monotonic() - begin)
            if remaining <= 0:
                timed_out = True
                try:
                    os.killpg(process.pid, signal.SIGKILL)
                except ProcessLookupError:
                    pass
                process.wait()
                break
            try:
                status = Path(f"/proc/{process.pid}/status").read_text()
                for line in status.splitlines():
                    if line.startswith("VmRSS:"):
                        rss = max(rss, int(line.split()[1]) * 1024)
            except FileNotFoundError:
                pass
            try:
                process.wait(timeout=min(0.1, remaining))
            except subprocess.TimeoutExpired:
                pass
    elapsed = time.monotonic() - begin
    after_cpu = resource.getrusage(resource.RUSAGE_CHILDREN)
    report = {"id": key, "arm": arm, "status": "timeout" if timed_out else "ok" if process.returncode == 0 else "error",
              "exit_code": process.returncode, "process_seconds": elapsed, "sampled_max_rss_bytes": rss,
              "child_user_seconds": after_cpu.ru_utime - before_cpu.ru_utime,
              "child_system_seconds": after_cpu.ru_stime - before_cpu.ru_stime,
              "start_sha256": sha(directory / "start.json"), "runtime_sha256": runtime_hash,
              "host_after": host_state(), "driver": fields(directory / "stdout.tsv")}
    if report["status"] == "ok" and report["driver"].get("COMPLETE") != "true":
        report["status"] = "incomplete"
    if report["status"] == "ok" and report["driver"]["parse_warnings"]:
        report["status"] = "invalid_output"
    if report["status"] == "ok" and elapsed > CAP:
        report["status"] = "over_budget"
    if report["status"] == "ok" and report["driver"].get("TRAINING_SHA256") != sha(training):
        report["status"] = "training_mismatch"
    report["files"] = {str(path.relative_to(directory)): sha(path) for path in sorted(directory.rglob("*")) if path.is_file()}
    write_once(directory / "complete.json", report)
    print(json.dumps({k:report[k] for k in ("id", "arm", "status", "process_seconds", "sampled_max_rss_bytes")}), flush=True)
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--training-root", type=Path, required=True)
    parser.add_argument("--work", type=Path, required=True)
    parser.add_argument("--java", type=Path, required=True)
    parser.add_argument("--classpath", required=True)
    parser.add_argument("--preflight", type=Path, required=True)
    args = parser.parse_args()
    if 0 not in os.sched_getaffinity(0):
        raise ValueError("declared CPU 0 is unavailable")
    if subprocess.check_output(["git", "status", "--porcelain"], cwd=ROOT):
        raise ValueError("commit the harness and protocol before fits")
    changed = subprocess.check_output(["git", "diff", "--name-only", PRODUCT, "HEAD"], cwd=ROOT).decode().splitlines()
    if any(not name.startswith("docs/research/erbench/tail-timeout-diagnosis-20261212/")
           and name != "docs/research/strategies.md" for name in changed):
        raise ValueError("product source differs from the declared deadline commit")
    preflight = json.loads(args.preflight.read_text())
    if (preflight["status"] != "ok" or not preflight["native_transport_equal"]
            or preflight["classpath_sha256"] != hashlib.sha256(args.classpath.encode()).hexdigest()
            or preflight["java_sha256"] != sha(args.java)
            or preflight["driver_class_sha256"] != sha(Path(args.classpath.split(os.pathsep)[0]) / "TailFitProbe.class")):
        raise ValueError("a successful codec preflight for this actual runtime is required")
    work = args.work.resolve()
    work.mkdir()
    train = work / "train"
    train.mkdir()
    for key, digest in CASES.items():
        source = args.training_root / (key + ".bin")
        if sha(source) != digest:
            raise ValueError("saved training bytes differ")
        shutil.copyfile(source, train / source.name)
        if sha(train / source.name) != digest:
            raise ValueError("copied training bytes differ")
    runtime_files = {}
    for entry in args.classpath.split(os.pathsep):
        path = Path(entry).resolve()
        values = sorted(path.rglob("*")) if path.is_dir() else [path]
        runtime_files.update({str(p):sha(p) for p in values if p.is_file()})
    java = args.java.resolve()
    for path in (java, java.parent.parent / "lib/modules", java.parent.parent / "lib/server/libjvm.so", java.parent.parent / "release"):
        runtime_files[str(path)] = sha(path)
    runtime = {"schema": "erbench-two-timeout-diagnosis/v1", "product_commit": PRODUCT,
               "harness_commit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT).decode().strip(),
               "harness_sources": {p.name:sha(p) for p in sorted(Path(__file__).parent.iterdir()) if p.is_file()},
               "preflight_sha256": sha(args.preflight),
               "files": runtime_files, "inputs": CASES, "arms": ARMS, "hard_seconds": CAP,
               "heap_mib": 768, "cpu": 0, "active_processors": 1,
               "java_version": subprocess.check_output([str(java), "-version"], stderr=subprocess.STDOUT).decode(),
               "evaluation_opened": False, "entry_authorized": False,
               "historical_qualification": "NOT_QUALIFIED"}
    write_once(work / "runtime.json", runtime)
    runtime_hash = sha(work / "runtime.json")
    results = [execute(work, train / (key + ".bin"), key, arm, java, args.classpath, runtime_hash)
               for key in CASES for arm in ARMS]
    for path, digest in runtime_files.items():
        if sha(path) != digest:
            raise ValueError("runtime changed during diagnosis")
    write_once(work / "complete.json", {"schema": runtime["schema"], "runtime_sha256": runtime_hash,
               "evaluation_opened": False, "all_runtime_files_unchanged": True, "results": results,
               "historical_qualification": "NOT_QUALIFIED", "entry_authorized": False})


if __name__ == "__main__":
    main()
