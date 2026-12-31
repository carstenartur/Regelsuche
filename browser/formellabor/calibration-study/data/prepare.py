"""Reproduce the 30 DS18B20 curves from Janne Erik Torvela's chamber data (CC BY 4.0)."""
import argparse
import csv
from decimal import Decimal
import hashlib
import io
from pathlib import Path
import sys
import urllib.request


REVISION = "5d4454c31f01f53b00e375eccb74f92336bc7df6"
SOURCE = f"https://raw.githubusercontent.com/JTorvela/nested_chamber_calibrate/{REVISION}/inputs/example_data.csv"
SHA256 = "6d1e225242f7448e51c2ef511a5519975566f3f44f97cc724f94646bf4057338"
SENSORS = [f"g{group}.ID{unit}" for group in range(5) for unit in range(6)]
LEVELS = [-40, -30, -25, -20, -15, -10, -7, -5, -3, -1, 0, 1, 3, 5, 7, 10, 15, 20, 25, 30, 40]
REFERENCE = "temp.vai"


def prepare(raw, held_out=False):
    if hashlib.sha256(raw).hexdigest() != SHA256:
        raise ValueError("Source SHA-256 mismatch (use the pinned CSV with original CRLF)")
    sensors = SENSORS
    if held_out:
        header = next(csv.reader(io.StringIO(raw.decode("utf-8"))))
        sensors = [name for name in header if ".ID" in name and name not in SENSORS]
        if len(set(sensors)) != 105:
            raise ValueError("Unexpected held-out sensor count")
    columns = sensors + [REFERENCE]
    totals = {level: dict.fromkeys(columns, Decimal(0)) for level in LEVELS}
    counts = dict.fromkeys(LEVELS, 0)
    for row in csv.DictReader(io.StringIO(raw.decode("utf-8"), newline="")):
        level = int(row["temp.nom"])
        counts[level] += 1
        for column in columns:
            reading = Decimal(row[column])
            if not reading.is_finite():
                raise ValueError(f"Non-finite reading in {column} at {level}")
            totals[level][column] += reading
    if set(counts.values()) != {400}:
        raise ValueError(f"Unexpected count per plateau: {counts}")
    # Input has at most six fractional digits. Dividing by 400 needs at most ten.
    output = io.StringIO(newline="")
    writer = csv.writer(output, lineterminator="\n")
    writer.writerow(["sensor", "level", "x", "y", "n"])
    for sensor in sensors:
        for level in LEVELS:
            n = counts[level]
            x = totals[level][sensor] / n
            y = totals[level][REFERENCE] / n
            writer.writerow([sensor, level, format(x, ".10f"), format(y, ".10f"), n])
    return output.getvalue().encode("ascii")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--source", type=Path, help="Local copy of inputs/example_data.csv")
    source.add_argument("--download", action="store_true", help="Download the pinned CSV from GitHub")
    parser.add_argument("--held-out", action="store_true", help="Use the other 105 sensors")
    args = parser.parse_args()
    if args.download:
        with urllib.request.urlopen(SOURCE, timeout=60) as response:
            raw = response.read(10_000_000)
    else:
        raw = args.source.read_bytes()
    sys.stdout.buffer.write(prepare(raw, args.held_out))


if __name__ == "__main__":
    main()
