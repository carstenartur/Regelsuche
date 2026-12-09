"""Rebuild only the 352 previously used ERBench families from the pinned public upstream checkout."""
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

import prepare


def generate(source, path, split, start, count):
    subprocess.run([sys.executable, prepare.__file__, source, path, "--split", split,
                    "--skip-families", str(start), "--families", str(count)], check=True)


def main(source, out):
    out.mkdir()
    for tag, count in (("532", 64), ("728", 64), ("440", 48)):
        generate(source, out / tag, "holdout", int(tag), count)
    generate(source, out / "transfer", "development", 1800, 128)
    # This historical panel combined three non-contiguous ranges, all in family digest order.
    panel = out / "792"
    for folder in ("train", "scoring"):
        (panel / folder).mkdir(parents=True)
    records = {}
    with tempfile.TemporaryDirectory(dir=out) as directory:
        for first, count in ((792, 8), (864, 16), (1040, 24)):
            part = Path(directory) / str(first)
            generate(source, part, "holdout", first, count)
            meta = json.loads((part / "scoring" / "manifest.json").read_text())
            if records.keys() & meta.keys() or len(meta) != count * 2:
                raise ValueError("Invalid ERBench panel")
            records.update(meta)
            for key in meta:
                for folder in ("train", "scoring"):
                    name = key + ".bin"
                    shutil.move(part / folder / name, panel / folder / name)
    (panel / "scoring" / "manifest.json").write_text(json.dumps(records, sort_keys=True, indent=2) + "\n")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]))
