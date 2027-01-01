"""Fetch the seven study archives, or audit a pre-filled data/ directory with --check.

Research data only. Retain the source citations and check rights before redistribution.
UCI indicates CC BY 4.0 (https://creativecommons.org/licenses/by/4.0/).
For Air Quality the description additionally excludes commercial use.
CNC is CC BY-NC-SA 4.0 (https://creativecommons.org/licenses/by-nc-sa/4.0/).
The Attia repository includes an MIT LICENSE for software. That does not grant
rights to unrelated code or establish a license for the original raw data.
"""
import argparse
from hashlib import sha256
from pathlib import Path
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile

UCI = "https://archive.ics.uci.edu/static/public/"
COMMIT = "3a77c7d513126e921896315038d0f8f2645e440d"

# URL, source, SHA-256 of archive, SHA-256 of sorted member names and content digests.
FILES = {
    "concrete": (
        UCI + "165/concrete+compressive+strength.zip",
        "Yeh (1998), https://doi.org/10.24432/C5PK67",
        "dad85d14de8aee4e07479daa774e6b569a313715b71a3b92c95a07cf91c2c9a7",
        "668a5edd849abf1914fc1ecc1831bd4091866e04152ed823c93d4935201c1a2c"),
    "gas": (
        UCI + "551/gas+turbine+co+and+nox+emission+data+set.zip",
        "Gas Turbine CO and NOx (2019), https://doi.org/10.24432/C5WC95",
        "55fdb1acc25f05bd9c77aac285c424e9154ffb0dbf1bbadb56b69a1142231295",
        "35688d57817f37ae2d2858e2f453581b0baf7eea53e3cf32bfa7e0d5e443946f"),
    "airfoil": (
        UCI + "291/airfoil+self+noise.zip",
        "Brooks, Pope and Marcolini (1989), https://doi.org/10.24432/C5VW2C",
        "5c7767ba53ad827d3f48ba1eb9434117f4892df8f10bc4c99e118a9e8a7ae07c",
        "13ab4506bcf686df8c2d57ca38f591111816fe248fa106cef041b1db9bd83f3e"),
    "air": (
        UCI + "360/air+quality.zip",
        "De Vito (2008), https://doi.org/10.24432/C59K5F (research only per description)",
        "d4a64013fb385288a8a48d9d193ca7079b2e1bbddf6f8d458feb8c08ab2b8a2a",
        "47de811cf3b8b5d756bacd1184e975552930f611cb0419a1b23c4e6bf00f627f"),
    "yacht": (
        UCI + "243/yacht+hydrodynamics.zip",
        "Gerritsma, Onnink and Versluis (1981), https://doi.org/10.24432/C5XG7R",
        "aa52b68f88c4bb552187a53ef4c5753fa178f6a36035a3771c5bc04e078487ac",
        "5a7f52871cd70c2a82470c60340d397b7adbc83d6ffbd343c79d5967ea07e3a1"),
    "severson": (
        "https://codeload.github.com/petermattia/revisit-severson-et-al/zip/" + COMMIT,
        "Attia, Severson and Witmer (2021), https://doi.org/10.1149/1945-7111/ac2704",
        "09e1763c2bcc8493a6bc9c449858d508695f98c4a6793705defbb0813c37a58f",
        "2f76945d2d20f8d678d2dd6cc4f12d846922444b3c3195b205fdb2392d564925"),
    "cnc": (
        "https://www.kaggle.com/api/v1/datasets/download/adorigueto/cnc-turning-roughness-forces-and-tool-wear",
        "André Canal, Kaggle v1, https://doi.org/10.34740/kaggle/ds/2205074 (CC BY-NC-SA 4.0)",
        "f61ea3b3858664d171460286932a8edb6bef93430edd4568719cdee084feff04",
        "d10878b83c31d60e37bd345ffafb993c7baae6df316938b46b5d436fe6a5bda1"),
}


def digest(stream):
    h = sha256()
    for block in iter(lambda: stream.read(1024 * 1024), b""):
        h.update(block)
    return h


def verify(path, reference, content):
    with path.open("rb") as stream:
        actual = digest(stream).hexdigest()
    manifest = sha256()
    with ZipFile(path) as archive:
        names = archive.namelist()
        if len(set(names)) != len(names) or sum(e.file_size for e in archive.infolist()) > 180_000_000:
            raise ValueError(f"{path}: duplicate members or oversized ZIP")
        for name in sorted(names):
            with archive.open(name) as stream:
                manifest.update(name.encode("utf-8") + b"\x00" + digest(stream).digest())
    if manifest.hexdigest() != content:
        raise ValueError(f"{path}: unexpected ZIP contents, SHA-256 {actual}")
    return ("identical ZIP" if reference == actual else "identical contents only"), actual


def fetch(key, check):
    url, source, reference, content = FILES[key]
    target = Path("data") / (key + ".zip")
    if target.exists() or check:
        status, actual = verify(target, reference, content)
    else:
        target.parent.mkdir(exist_ok=True)
        with tempfile.TemporaryDirectory(dir=target.parent) as tmp:
            candidate = Path(tmp) / target.name
            with urlopen(url, timeout=90) as response, candidate.open("wb") as stream:
                for block in iter(lambda: response.read(1024 * 1024), b""):
                    if stream.tell() + len(block) > 60_000_000:
                        raise ValueError(f"{key}: download too large")
                    stream.write(block)
            status, actual = verify(candidate, reference, content)
            candidate.replace(target)
    print(f"{target}  {status}  {actual}  {source}", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="offline audit only, never write files")
    options = parser.parse_args()
    for key in FILES:
        fetch(key, options.check)
