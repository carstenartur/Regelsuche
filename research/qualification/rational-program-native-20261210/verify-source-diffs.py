#!/usr/bin/env python3
"""Reconstruct the recorded source trees without changing a worktree or ref."""

import argparse
import gzip
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repository", type=Path)
    arguments = parser.parse_args()
    evidence = Path(__file__).resolve().parent
    history = json.loads((evidence / "source-history.json").read_text())
    results = []

    with tempfile.TemporaryDirectory(prefix="rational-source-proof-") as temporary:
        environment = dict(os.environ, GIT_INDEX_FILE=str(Path(temporary) / "index"))

        def git(*command):
            return subprocess.check_output(
                ["git", "-c", "core.sparseCheckout=false", "-c",
                 "core.sparseCheckoutCone=false", *command],
                cwd=arguments.repository.resolve(), env=environment,
                text=True,
            ).strip()

        def expect_tree(expected, phase):
            actual = git("write-tree")
            if actual != expected:
                raise RuntimeError(f"{phase}: expected {expected}, got {actual}")
            results.append({"phase": phase, "tree": actual})

        def checked_patch(step):
            patch = evidence / step["path"]
            packed = patch.read_bytes()
            if hashlib.sha256(packed).hexdigest() != step["sha256"]:
                raise RuntimeError(f"Patch hash mismatch: {patch}")
            content = gzip.decompress(packed)
            if hashlib.sha256(content).hexdigest() != step["originalSha256"]:
                raise RuntimeError(f"Original patch hash mismatch: {patch}")
            if len(packed) != step["bytes"] or len(content) != step["originalBytes"]:
                raise RuntimeError(f"Patch size mismatch: {patch}")
            unpacked = Path(temporary) / patch.name.removesuffix(".gz")
            unpacked.write_bytes(content)
            return unpacked

        git("read-tree", history["baseTree"])
        expect_tree(history["baseTree"], "original")
        for step in history["steps"]:
            patch = checked_patch(step)
            git("apply", "--cached", "--binary", "--whitespace=nowarn", str(patch))
            expect_tree(step["to"]["tree"], "forward: " + step["path"])

        for step in reversed(history["steps"]):
            patch = checked_patch(step)
            git("apply", "--cached", "--binary", "--reverse",
                "--whitespace=nowarn", str(patch))
            expect_tree(step["from"]["tree"], "reverse: " + step["path"])

    print(json.dumps({"status": "PASSED", "treeChecks": results}, indent=2))


if __name__ == "__main__":
    main()
