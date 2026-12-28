#!/usr/bin/env python3
"""Check the research catalogs offline, optionally against a staged Pages tree."""

import argparse
import hashlib
import re
from functools import lru_cache
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
NOTES = DOCS / "forschungsnotizen"
REVIEW = NOTES / "golomb-keller"


class Document(HTMLParser):
    def __init__(self):
        super().__init__()
        self.urls = []
        self.anchors = set()

    def handle_starttag(self, tag, attrs):
        for key, value in attrs:
            if key in ("href", "src") and value:
                self.urls.append(value)
            if key == "id" or (tag == "a" and key == "name"):
                self.anchors.add(value)


@lru_cache(maxsize=None)
def document(path):
    doc = Document()
    text = path.read_text(encoding="utf-8")
    if path.suffix == ".md":
        # Inline links and ATX headings used in the repository's Markdown notes.
        text = re.sub(r"^ {0,3}(\x60{3,}|~{3,})[^\n]*\n.*?^ {0,3}\1\s*$", "", text,
                      flags=re.MULTILINE | re.DOTALL)
        doc.urls.extend(re.findall(r"\]\(\s*<?([^\s)>]+)", text))
        for title in re.findall(r"^#{1,6}\s+(.+)$", text, re.MULTILINE):
            doc.anchors.add(re.sub(r"[^\w -]", "", title.lower()).replace(" ", "-"))
    else:
        doc.feed(text)
        doc.close()
    return doc


def local_link(page, url):
    link = urlsplit(url)
    path = unquote(link.path)
    if link.netloc or link.scheme or path.startswith("/"):
        if link.netloc not in ("", "carstenartur.github.io") or not path.startswith("/Regelsuche/"):
            return None
        target = DOCS / path.removeprefix("/Regelsuche/")
    else:
        target = page.parent / path if path else page
    target = target.resolve()
    if not target.is_relative_to(ROOT):
        raise SystemExit(f"{page} links outside the checkout via {url}")
    if target.is_dir() and target.is_relative_to(DOCS):
        target /= "index.html"
    return target, unquote(link.fragment)


def check_links():
    catalogs = {NOTES / "index.html", NOTES / "README.md"}
    destinations = {}
    for page in sorted(NOTES.rglob("*")):
        if page.suffix not in (".html", ".md"):
            continue
        destinations[page] = set()
        for url in document(page).urls:
            link = local_link(page, url)
            if link is None:
                continue
            target, anchor = link
            if not target.exists():
                raise SystemExit(f"{page.relative_to(ROOT)} has a missing target {url}")
            if anchor and target.suffix in (".html", ".md") and anchor not in document(target).anchors:
                raise SystemExit(f"{page.relative_to(ROOT)} has a missing anchor {url}")
            destinations[page].add(target)
    return {catalog: destinations[catalog] for catalog in catalogs}, destinations


def check_reachability(catalogs, destinations, downloads):
    """Catch a PDF or archive that exists but cannot be found from a catalog."""
    for catalog in catalogs:
        reached = {catalog}
        pending = [catalog]
        while pending:
            for target in destinations.get(pending.pop(), ()):
                if target not in reached:
                    reached.add(target)
                    pending.append(target)
        for missing in downloads - reached:
            raise SystemExit(f"{missing.name} cannot be reached from {catalog.name}")


def check_manifest(path):
    entries = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        match = re.fullmatch(r"([0-9a-f]{64}) [ *](.+)", line)
        if not match:
            raise SystemExit(f"Invalid checksum entry in {path} for {line!r}")
        target = (path.parent / match[2]).resolve()
        if not target.is_relative_to(path.parent) or target in entries or not target.is_file():
            raise SystemExit(f"Invalid, duplicate or missing file in {path} for {match[2]}")
        if hashlib.sha256(target.read_bytes()).hexdigest() != match[1]:
            raise SystemExit(f"Checksum mismatch for {target.relative_to(ROOT)}")
        entries.add(target)
    return entries


def check_downloads(catalogs, destinations):
    entries = check_manifest(NOTES / "SHA256SUMS")
    downloads = {path for path in NOTES.rglob("*") if path.suffix.lower() in (".zip", ".pdf")}
    for missing in downloads - entries:
        raise SystemExit(f"Missing SHA256SUMS entry for {missing.name}")
    check_reachability(catalogs, destinations, downloads)
    for manifest in NOTES.glob("*/SHA256SUMS"):
        check_manifest(manifest)

    # The historical v6 archive remains available. Require a complete v7 and
    # automatically promote a newer version as soon as any of its files appears.
    versions = {7}
    for path in REVIEW.glob("Golomb_Keller_v*"):
        match = re.match(r"Golomb_Keller_v(\d+)_", path.name)
        if match and int(match[1]) >= 7:
            versions.add(int(match[1]))
    for version in sorted(versions):
        prefix = f"Golomb_Keller_v{version}_"
        sums = REVIEW / (prefix + "SHA256SUMS.txt")
        downloads = {REVIEW / (prefix + name) for name in ("Review_Draft.pdf", "Source_Verification.zip")}
        package = downloads | {sums}
        if not package <= entries or check_manifest(sums) != downloads:
            raise SystemExit(f"Incomplete release or checksums for Golomb–Keller v{version}")
        if version == max(versions):
            for catalog, links in catalogs.items():
                for missing in package - links:
                    raise SystemExit(f"{catalog.name} must link to {missing.name}")


def check_staging(site):
    for path in NOTES.rglob("*"):
        if path.is_file():
            copy = site / path.relative_to(DOCS)
            if not copy.is_file() or path.read_bytes() != copy.read_bytes():
                raise SystemExit(f"Missing or stale Pages file {copy}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("site", type=Path, nargs="?", help="assembled Pages root")
    args = parser.parse_args()
    check_downloads(*check_links())
    if args.site:
        check_staging(args.site)
    print("Research catalogs, links and release files verified.")
