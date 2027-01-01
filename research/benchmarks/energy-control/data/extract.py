"""Reproduce the 2017 Konstanz trace with Python 3.10+ and two public inputs."""
import csv
from datetime import datetime, timedelta, timezone
from decimal import Decimal
from hashlib import sha256
from io import BytesIO, StringIO, TextIOWrapper
from pathlib import Path
import sys
from urllib.request import urlopen
from zipfile import ZipFile

OPSD = ("https://data.open-power-system-data.org/household_data/2020-04-15/"
        "household_data_60min_singleindex.csv")
DWD = ("https://opendata.dwd.de/climate_environment/CDC/observations_germany/"
       "climate/hourly/air_temperature/historical/"
       "stundenwerte_TU_02712_19710101_20251231_hist.zip")
COLUMNS = ["DE_KN_residential4_" + field for field in ("grid_import", "grid_export", "pv")]
START = datetime(2017, 1, 1, tzinfo=timezone.utc)
HOUR = timedelta(hours=1)


def temperatures(data):
    with ZipFile(BytesIO(data)) as archive:
        (name,) = [p for p in archive.namelist() if p.startswith("produkt_tu_stunde_")]
        with TextIOWrapper(archive.open(name), encoding="latin1") as file:
            return {r["MESS_DATUM"]: Decimal(r["TT_TU"])
                    for r in csv.DictReader(file, delimiter=";")
                    if r["MESS_DATUM"].startswith("2017") and Decimal(r["TT_TU"]) != -999}


def balances(data):
    records = {}
    marked = set()
    for row in csv.DictReader(StringIO(data.decode("utf-8"))):
        stamp = row["utc_timestamp"]
        if stamp.startswith("2017") or stamp == "2016-12-31T23:00:00Z":
            t = datetime.fromisoformat(stamp.replace("Z", "+00:00"))
            if t in records:
                raise ValueError(f"duplicate record at {t}")
            records[t] = tuple(Decimal(row[k]) for k in COLUMNS)
            if any(k in row["interpolated"] for k in COLUMNS):
                marked.add(t)
    return records, marked


def extract(opsd, dwd):
    meters, marked = balances(opsd)
    weather = temperatures(dwd)
    output = StringIO()
    writer = csv.writer(output, lineterminator="\n")
    writer.writerow(["timestamp", "outdoorC", "loadKwh", "pvKwh"])
    temp = None
    held = clipped = affected = 0
    correction = Decimal(0)
    for hour in range(365 * 24):
        t = START + hour * HOUR
        key = t.strftime("%Y%m%d%H")
        if key in weather:
            temp = weather[key]
        else:
            held += 1
        if temp is None or not -50 < temp < 60:
            raise ValueError(f"invalid temperature at {t}")
        imported, exported, pv = (a - b for a, b in zip(meters[t], meters[t - HOUR]))
        if min(imported, exported, pv) < 0:
            raise ValueError(f"counter reset at {t}")
        load = imported + pv - exported
        if load < 0:
            clipped += 1
            correction -= load
            load = Decimal(0)
        affected += t in marked or t - HOUR in marked
        writer.writerow([t.strftime("%Y-%m-%dT%H:00:00Z"), f"{temp:.1f}", f"{load:.3f}", f"{pv:.3f}"])
    print(f"OPSD marked={len(marked)}, endpoint flag={affected}, "
          f"clipped={clipped} (+{correction} kWh), weather held={held}", file=sys.stderr)
    return output.getvalue().encode("ascii")


def main():
    if len(sys.argv) == 1:
        with urlopen(OPSD, timeout=120) as a, urlopen(DWD, timeout=120) as b:
            result = extract(a.read(), b.read())
    elif len(sys.argv) == 3:
        result = extract(*(Path(p).read_bytes() for p in sys.argv[1:]))
    else:
        raise SystemExit("usage: python3 extract.py [household.csv station.zip]")
    digest = sha256(result).hexdigest()
    if digest != "2196db35a8d6408b04606080ec40a6c83589082675248ca355d9fccc7eae3b86":
        raise ValueError(f"unexpected time series SHA-256 {digest}")
    sys.stdout.buffer.write(result)


if __name__ == "__main__":
    main()
