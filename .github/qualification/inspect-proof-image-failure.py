import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile

allowed = {"14507265760", "14527374881"}
if len(sys.argv) != 2 or sys.argv[1] not in allowed:
    raise SystemExit("Select an original failed repository-verification artifact.")
artifact = "repos/carstenartur/Regelsuche/actions/artifacts/" + sys.argv[1]
print("Original artifact",sys.argv[1])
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

        error_pattern = re.compile(
            r"(?:\b[EW]:\s*(?:Failed|Unable|Could not|The repository|GPG error|Some index|Error|Release|"
            r"The list|dpkg|You don't|Lists directory)|\bErr:\d+|\bNO_PUBKEY\b|\bEXPKEYSIG\b|\bBADSIG\b|"
            r"Temporary failure resolving|Could not resolve [^ ]*ubuntu|TLS connection was non-properly terminated|"
            r"Hash Sum mismatch|File has unexpected size|has no installation candidate|No space left on device|"
            r"repository is not signed|does not have a Release file|is not valid yet|Unmet dependencies|"
            r"Failed to fetch .*ubuntu|Connection (?:timed out|refused) \[IP:|Network is unreachable \[IP:)", re.I)
        considered = []
        for entry in files.infolist():
            name = entry.filename
            lower = name.lower()
            if entry.is_dir() or entry.file_size > 64 * 1024 * 1024:
                continue
            docker_suite = ("/test-results/dockere2etest/" in lower or "/reports/tests/dockere2etest/" in lower)
            proof_test = "proofdockerimageintegrationtest" in lower
            process_log = (lower.startswith("build/logs/") or any(x in lower for x in ["docker-build","docker-event","docker-diagnostic","daemon.log","build-progress","image-build"]))
            if not ((docker_suite and (proof_test or "binary/output.bin" in lower)) or process_log):
                continue
            if not lower.endswith((".log",".xml",".txt",".html",".json",".bin",".stderr",".stdout")):
                continue
            raw = files.read(entry)
            if name in paths:
                report = ET.fromstring(raw)
                for stream in ("system-out","system-err"):
                    data = report.findtext(stream,"") or ""
                    print("Proof JUnit stream", stream, "bytes",len(data.encode()),"APT diagnostics",bool(error_pattern.search(data)))
            text = raw.decode("utf-8","replace")
            considered.append((name,len(raw)))
            matches = []
            for line in text.splitlines():
                match = error_pattern.search(line)
                if match is None or len(matches) >= 8:
                    continue
                clean = re.sub(r"https?://[^\s<]+","[URL]",line[max(0,match.start()-10):match.start()+350])
                clean = re.sub(r"(?i)(password|credential|authorization|secret|access.token|api.key|token)[=:]\S+",r"\1=[redacted]",clean)
                clean = "".join(ch if 32 <= ord(ch) < 127 else " " for ch in clean)
                matches.append(clean)
            print("Diagnostic candidates",name,"bytes",len(raw),"matches",len(matches))
            for match in matches:
                print("Candidate from",name,match)
        print("Checked original streams",len(considered),"total bytes",sum(size for _,size in considered))
        print("Available paths explicitly named for Docker daemon or build diagnostics:",
              [n for n in files.namelist() if any(x in n.lower() for x in ["docker-build","docker-event","docker-diagnostic","daemon.log","build-progress","image-build"])][:28])
