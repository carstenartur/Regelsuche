"""Bind the complete Maven classpath and run the entire probe on constructed training data."""

import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import struct
import subprocess
import xml.etree.ElementTree as ET

DOC = Path(__file__).resolve().parent
ROOT = DOC.parents[3]


def sha(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", type=Path, required=True)
    parser.add_argument("--work", type=Path, required=True)
    args = parser.parse_args()
    work = args.work.resolve()
    work.mkdir()
    classes = work / "classes"
    classes.mkdir()
    report = ROOT / "regelsuche-discovery-sdk/target/surefire-reports/TEST-de.regelsuche.sdk.discovery.cli.EquationDeadlineCliTest.xml"
    properties = {p.attrib["name"]:p.attrib["value"] for p in ET.parse(report).getroot().find("properties")}
    jars = [entry for entry in properties["java.class.path"].split(":") if entry.endswith(".jar")]
    if not any("jackson-core" in entry for entry in jars) or any(not Path(entry).is_file() for entry in jars):
        raise ValueError("complete built SDK dependency classpath is unavailable")
    classpath = ":".join([str(classes), *[str(p) for p in sorted(ROOT.glob("*/target/classes"))], *jars])
    subprocess.run([str(args.java.parent / "javac"), "-Xlint:all", "-Werror", "-cp", classpath,
                    "-d", str(classes), str(DOC / "TailFitProbe.java")], check=True)
    (work / "classpath.txt").write_text(classpath)
    training = work / "constructed.bin"
    rows = [(-0.5 + i/24, 2*(-0.5 + i/24)+3) for i in range(24)]
    training.write_bytes(struct.pack(">ii", len(rows), 1) + b"".join(struct.pack(">dd", *row) for row in rows))
    spec = importlib.util.spec_from_file_location("tail_runtime_probe", DOC / "run.py")
    probe = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(probe)
    result = probe.execute(work, training, "constructed-codec-preflight", "full", args.java, classpath, "constructed-only")
    if result["status"] != "ok" or result["driver"].get("NATIVE_TRANSPORT_EQUAL") != "true":
        raise ValueError("constructed full-probe codec preflight failed")
    receipt = {"schema":"tail-runtime-codec-preflight/v1", "status":"ok", "native_transport_equal":True,
               "foreign_training_cases_run":0, "synthetic_generator":"24 rows: x=-0.5+i/24; y=2*x+3",
               "training_sha256":sha(training), "driver_source_sha256":sha(DOC / "TailFitProbe.java"),
               "driver_class_sha256":sha(classes / "TailFitProbe.class"),
               "preflight_source_sha256":sha(__file__), "runner_source_sha256":sha(DOC / "run.py"),
               "classpath_sha256":hashlib.sha256(classpath.encode()).hexdigest(), "java_sha256":sha(args.java),
               "sdk_surefire_report_sha256":sha(report), "dependency_jars":{p:sha(p) for p in jars},
               "complete_receipt_sha256":sha(work / "constructed-codec-preflight-full/complete.json"),
               "process_seconds":result["process_seconds"], "driver":result["driver"]}
    probe.write_once(work / "preflight.json", receipt)
    print(json.dumps({"status":receipt["status"], "native_transport_equal":True, "dependency_jars":len(jars)}))


if __name__ == "__main__":
    main()
