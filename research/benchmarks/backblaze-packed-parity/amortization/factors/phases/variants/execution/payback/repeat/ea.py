"""Resolve only the official OpenJDK 28 EA Linux archive and verify its published digest."""
from html.parser import HTMLParser
import hashlib
from pathlib import Path
import platform
import re
import shutil
import sys
import urllib.request


class Links(HTMLParser):
    def __init__(self):
        super().__init__()
        self.links = []

    def handle_starttag(self, tag, attrs):
        if tag == 'a':
            self.links.append(dict(attrs).get('href', ''))


def fetch(url):
    return urllib.request.urlopen(url,timeout=120)


def download(dest):
    arch = {'aarch64':'aarch64','x86_64':'x64'}[platform.machine()]
    parser = Links()
    with fetch('https://jdk.java.net/28/') as response:
        parser.feed(response.read().decode('utf-8'))
    binary = re.compile(r'https://download\.java\.net/java/early_access/jdk28/[a-zA-Z0-9/]+/openjdk-28[-_+a-zA-Z0-9.]*_linux-'+arch+r'_bin\.tar\.gz')
    url, = [u for u in parser.links if binary.fullmatch(u)]
    if url+'.sha256' not in parser.links:
        raise ValueError('Missing published checksum')
    with fetch(url+'.sha256') as response:
        checksum = response.read().decode().split()[0].lower()
    print(url,checksum,flush=True)
    with fetch(url) as response, dest.open('wb') as output:
        shutil.copyfileobj(response,output)
    with dest.open('rb') as stream:
        if hashlib.file_digest(stream,'sha256').hexdigest()!=checksum:
            raise ValueError('Archive checksum mismatch')


if __name__=='__main__':
    download(Path(sys.argv[1]))
