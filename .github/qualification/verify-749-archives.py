import hashlib
import io
import json
import os
import shutil
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import tarfile
import tempfile
import xml.etree.ElementTree as ET
import zipfile

REPO = "repos/carstenartur/Regelsuche"
RUNS = {"scalar": 48006655047, "lifecycle": 48002607243}
SCALAR_REV = "8e537329abf7132c860a3d3b842475f9d480d550"
SCALAR_MANIFEST = "2c94cfc2cc84ab535768d2c6c5747b7d6ee7d8495a1666caf2b4b4bfb32839bc"

def digest(data):
    return hashlib.sha256(data).hexdigest()

def write(msg):
    print(msg, flush=True)

def archive(run_id, name, directory):
    response = subprocess.check_output(["gh", "api", f"{REPO}/actions/runs/{run_id}/artifacts?per_page=100"])
    records = [a for a in json.loads(response)["artifacts"] if a["name"] == name and not a["expired"]]
    assert len(records) == 1, (name, records)
    metadata = records[0]
    path = directory / (str(metadata["id"]) + ".zip")
    with path.open("wb") as stream:
        subprocess.run(["gh", "api", f"{REPO}/actions/artifacts/{metadata['id']}/zip"], stdout=stream, check=True)
    with path.open("rb") as stream:
        checksum = hashlib.sha256()
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            checksum.update(block)
        actual = "sha256:" + checksum.hexdigest()
    assert metadata["digest"] == actual and metadata["size_in_bytes"] == path.stat().st_size, (name, actual)
    zf = zipfile.ZipFile(path)
    assert zf.testzip() is None and len(zf.namelist()) == len(set(zf.namelist()))
    write(f"{name} id={metadata['id']} bytes={path.stat().st_size} {actual}")
    return zf

def test_xml(zf, classname, count):
    path, = [p for p in zf.namelist() if p.endswith("/TEST-" + classname + ".xml") or p == "TEST-" + classname + ".xml"]
    report = ET.fromstring(zf.read(path))
    assert report.attrib["name"] == classname
    assert [int(report.attrib[a]) for a in ("tests", "failures", "errors", "skipped")] == [count, 0, 0, 0]
    cases = [tc.attrib["name"] for tc in report.findall("testcase")]
    assert len(set(cases)) == count
    write(f"{classname}: {count}/{count}, {report.attrib.get('time')}s, {cases}")

def scalar(directory):
    a = archive(RUNS["scalar"], "native-scalar-reproduction", directory)
    b = archive(RUNS["scalar"], "legacy-scalar-compatibility", directory)
    ref = {}
    manifest = a.read("checksums.txt")
    assert digest(manifest) == SCALAR_MANIFEST and b.read("checksums.txt") == manifest
    inventory = dict((p[2:], h) for h, p in (x.split("  ", 1) for x in manifest.decode("ascii").splitlines()))
    assert len(inventory) == 22
    diagnostic_count = 0
    for zf in (a, b):
        assert zf.read("source-revision.txt").decode().strip() == SCALAR_REV
        image = zf.read("container-image-id.txt").decode().strip()
        assert re.fullmatch("sha256:[0-9a-f]{64}", image)
        for name in ("first", "second", "container"):
            prefix = name + "/"
            files = {p.removeprefix(prefix): zf.read(p) for p in zf.namelist() if p.startswith(prefix) and not p.endswith("/")}
            assert inventory == {p: digest(data) for p, data in files.items()}
            if not ref:
                ref = files
            assert files == ref
            comparison = json.loads(files["comparison.json"])
            assert comparison["sourceRevision"] == SCALAR_REV
            panel = comparison["panelHash"]
            ids = {(c["id"], run["schedule"], mode) for c in comparison["cases"] for run in c["native"] for mode in ("FIXED_WORK", "FIXED_TIME")}
            assert len(ids) == 20
            diag = json.loads(zf.read("diagnostics/" + name + ".json"))
            assert diag["sourceRevision"] == SCALAR_REV and diag["panelHash"] == panel
            assert diag["schema"] == "regelsuche.native-scalar-diagnostics/v1" and len(diag["rows"]) == 20
            assert ids == {(row["case"], row["schedule"], row["regime"]) for row in diag["rows"]}
            if name == "container":
                assert diag["environment"]["ociImageId"] == image
            diagnostic_count += len(diag["rows"])
    for name, classname, count in [
        ("native-scalar-failsafe","de.regelsuche.release.NativeScalarReproductionIT",1),
        ("native-scalar-transport","de.regelsuche.benchmarks.NativeScalarReferenceTransportTest",2),
        ("native-scalar-worker-transfer","de.regelsuche.release.NativeScalarWorkerTransferTest",2),
    ]:
        test_xml(archive(RUNS["scalar"], name, directory), classname, count)
    assert diagnostic_count == 120
    write(f"Six identical canonical trees, 22 files each, 120 bound diagnostics, double independently reproduced manifest {SCALAR_MANIFEST}")

def public_study(zf, fragment, verification=None):
    located = [p for p in zf.namelist() if fragment in p and p.endswith("/evidence.tgz")]
    assert len(located) == 1, (fragment, located)
    with tarfile.open(fileobj=io.BytesIO(zf.read(located[0])), mode="r:gz") as tf:
        candidates = [entry for entry in tf.getmembers() if entry.isfile() and PurePosixPath(entry.name).name == "sequences.json"]
        assert len(candidates) == 1, [(p.name, p.size) for p in candidates]
        sequences = json.load(tf.extractfile(candidates[0]))
        if verification is not None:
            output = verification / fragment
            output.mkdir()
            prefix = PurePosixPath(candidates[0].name).parent
            for member in tf.getmembers():
                name = PurePosixPath(member.name)
                assert not name.is_absolute() and ".." not in name.parts
                if not name.is_relative_to(prefix) or member.isdir():
                    continue
                assert member.isfile(), name
                target = output / name.relative_to(prefix)
                target.parent.mkdir(parents=True, exist_ok=True)
                with target.open("xb") as dest:
                    shutil.copyfileobj(tf.extractfile(member), dest)
            metadata = json.loads((output / "metadata.json").read_text())
            assert metadata["sourceRevision"] == "f726c48b1f41039862979daa6452f14a77df2c3f", metadata["sourceRevision"]
            assert metadata["sourceTreeHash"] == "git:754aa461cd318b73cb10dabf462409e8d2777a6d", metadata["sourceTreeHash"]
            receipt, = [entry for entry in tf.getmembers() if entry.isfile() and PurePosixPath(entry.name).name == "evidence.command-receipt.json"]
            assert json.load(tf.extractfile(receipt))["exitCode"] == 0
            program = "run_historical" if fragment == "historical" else "run_knowledge_lifecycle"
            environment = dict(os.environ, PYTHONPATH=str(Path("scripts").resolve()))
            subprocess.run([sys.executable, "-B", "-m", "external_polynomial_comparison." + program,
                            "--verify", "--output", str(output)], env=environment, check=True, stdout=subprocess.DEVNULL)
            write(f"{program} independently accepted the extracted current evidence")
    return sequences

def lifecycle(directory):
    old = archive(47989719585, "sympy-runtime-verification", directory)
    new = archive(RUNS["lifecycle"], "public-lifecycle-comparisons", directory)
    coverage = archive(RUNS["lifecycle"], "sympy-runtime-verification", directory)
    xml = ET.fromstring(coverage.read("site/jacoco/jacoco.xml"))
    assert xml.tag == "report" and len(xml.findall("package")) > 0
    write("Standalone JaCoCo XML is at site/jacoco/jacoco.xml")
    test_xml(new, "de.regelsuche.release.PublicLifecycleComparisonContainerIT", 2)
    for fragment, field, nseq, nrow, solved in [("historical","length",27,819,624),("knowledge","blocks",36,2448,2142)]:
        baseline = public_study(old, fragment)
        current = public_study(new, fragment, directory)
        assert len(baseline) == len(current) == nseq
        rows = total = 0
        for left,right in zip(baseline, current):
            assert [left[k] for k in ("id","profile",field,"repetition")] == [right[k] for k in ("id","profile",field,"repetition")]
            assert [left["accounting"][k] for k in ("complete","queries","solved")] == [right["accounting"][k] for k in ("complete","queries","solved")]
            assert len(left["rows"]) == len(right["rows"]) == right["accounting"]["queries"]
            for before,after in zip(left["rows"],right["rows"]):
                assert [before[k] for k in ("index","case","task","judgment")] == [after[k] for k in ("index","case","task","judgment")]
                rows += 1
                total += int(after["judgment"]["solved"])
        assert (rows,total) == (nrow,solved), (rows,total)
        write(f"{fragment}: {len(current)} sequences, {total}/{rows} solved; complete inputs/judgments exactly match the verified original evidence")
        
if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        {"scalar": scalar,"lifecycle": lifecycle}[sys.argv[1]](Path(tmp))
