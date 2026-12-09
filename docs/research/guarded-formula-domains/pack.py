"""Combine frozen training decisions and independently scored metrics in a deterministic archive."""
from pathlib import Path
import hashlib
import zipfile


def main():
    with zipfile.ZipFile("decisions/frozen.zip") as archive:
        files = {name: archive.read(name) for name in archive.namelist()}
    for line in files["frozen.sha256"].decode().splitlines():
        digest, name = line.split()
        if hashlib.sha256(files[name]).hexdigest() != digest:
            raise ValueError("Decision archive changed")
    for name in ("summary.json", "changed.tsv", "outcomes.tsv"):
        files[name] = (Path("results") / name).read_bytes()
    with zipfile.ZipFile("evidence.zip", "x") as archive:
        for name, raw in sorted(files.items()):
            info = zipfile.ZipInfo(name, date_time=(2026, 12, 9, 0, 0, 0))
            archive.writestr(info, raw, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
    with zipfile.ZipFile("evidence.zip") as archive:
        if archive.testzip() is not None or any(archive.read(k) != v for k, v in files.items()):
            raise ValueError("Archive verification failed")
    print(hashlib.sha256(Path("evidence.zip").read_bytes()).hexdigest(), " evidence.zip")


if __name__ == "__main__":
    main()
