"""Run the exact upstream layout checker on these two adapter directories."""

import argparse
import hashlib
import json
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path


def verify(script):
    adapter = Path(__file__).resolve().parent
    upstream = json.loads((adapter / "upstream.json").read_text(encoding="utf-8"))
    content = Path(script).read_bytes()
    if hashlib.sha256(content).hexdigest() != upstream["layout_sha256"]:
        raise ValueError("The upstream layout checker does not match the recorded revision")
    with tempfile.TemporaryDirectory(prefix="regelsuche-srbench-layout-") as temporary:
        root = Path(temporary)
        for part in ("algorithms/regelsuche", "experiment/methods/regelsuche"):
            shutil.copytree(adapter / part, root / part)
        checker = root / "check_method_layout.py"
        checker.write_bytes(content)
        run = subprocess.run([sys.executable, str(checker)], cwd=root, text=True,
                             capture_output=True, timeout=30, check=True)
    return {"status": "passed", "scope": "upstream method layout, not container execution",
            "dev_commit": upstream["dev_commit"], "master_commit": upstream["master_commit"],
            "checker_sha256": upstream["layout_sha256"], "output": run.stdout.strip()}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--script", type=Path, required=True)
    args = parser.parse_args()
    print(json.dumps(verify(args.script), indent=2))
