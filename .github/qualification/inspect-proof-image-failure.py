import hashlib
import json
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

artifact = "repos/carstenartur/Regelsuche/actions/artifacts/14527374881"
metadata = json.loads(subprocess.check_output(["gh", "api", artifact]))
with tempfile.TemporaryDirectory() as tmp:
    archive = Path(tmp) / "repository-verification.zip"
    with archive.open("wb") as stream:
        subprocess.run(["gh", "api", artifact + "/zip"], stdout=stream, check=True)
    with archive.open("rb") as stream:
        checksum = hashlib.file_digest(stream, "sha256").hexdigest()
    assert metadata["digest"] == "sha256:" + checksum
    print(f"Original ZIP: {archive.stat().st_size} bytes, SHA-256 {checksum}")
    with zipfile.ZipFile(archive) as files:
        paths = [p for p in files.namelist() if "ProofDockerImageIntegrationTest" in p and p.endswith(".xml")]
        assert paths, "No JUnit original for the proof image present"
        for path in paths:
            report = ET.fromstring(files.read(path))
            print(path, report.attrib["tests"], report.attrib["failures"], report.attrib["errors"])
            for failure in report.findall(".//failure") + report.findall(".//error"):
                print("JUnit test failure type:",failure.get("type"))
                stack = failure.text or ""
                for line in stack.splitlines():
                    if "Caused by:" not in line:
                        continue
                    clean = re.sub(r"https?://\S+","[URL]",line.strip())
                    clean = re.sub(r"(?i)(password|credential|authorization|secret|access.token|api.key|token)[=:]\S+",r"\1=[redacted]",clean)
                    print("Recorded exception chain:",clean[:1400])
                categories = [("memory",r"out of memory|OOMKilled"),("disk",r"no space left on device"),("transfer",r"429|timed out|connection reset|name resolution"),
                              ("Gradle wrapper bootstrap",r"gradlew.*--version"),("Gradle build",r"gradlew[^\n]{0,120}installDist"),
                              ("APT install",r"apt-get"),("Lean setup",r"elan-init"),("daemon EOF",r"unexpected EOF|connection refused")]
                for name,pattern in categories:
                    if re.search(pattern,stack,re.I):
                        print("Match in original JUnit failure:",name)
                for status in sorted(set(re.findall(r"(?:non-zero code|exit code|exit status)[: ]+(\d+)",stack,re.I))):
                    print("Recorded process exit code:",status)
