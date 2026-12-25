"""Publish a digest-named link for the automatic encoder without copying the class."""
from pathlib import Path
import sys
from cached import obtain

if __name__ == '__main__':
    base, harness, root = map(Path,sys.argv[1:])
    entry = obtain(base,harness,root)
    file = root/(entry['sha256']+'.class')
    file.hardlink_to(Path(entry['folder'])/'qualification/VectorShared.class')
