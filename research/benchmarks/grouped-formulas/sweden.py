"""Reproducible Sweden_1 adapter for the 2022 Groundwater Time Series Modeling Challenge.

Only weather through the preceding day and the measurement date enter X.
The returned competition predictions are evaluation references, not model inputs.
"""
import csv
from hashlib import sha256
from pathlib import Path
from urllib.request import urlopen

import numpy as np


REVISION = "4b1439d5267e8d0c77ae719648b8bfa18199b082"
BASE = f"https://raw.githubusercontent.com/gwmodeling/challenge/{REVISION}/"
HASHES = {
    "data/Sweden_1/heads.csv": "0a6b8d9a2929077d794146f06aa459fd1c9ab9ec0f7d1348d66b120c8119aacf",
    "data/Sweden_1/heads_full.csv": "e314a072b6c9e6572f6dffecb737a3fb9161fd6680314f5691743fdf00d9e732",
    "data/Sweden_1/input_data.csv": "0a484e3148286082a4614df61f6ed3e9af206abe37ef9dca9271dd4737285f81",
    "data/all_results.csv": "d2ec302bd60fc45a5b0ed5b0f5395e315b20635cf182beb5dd59c3536df38b79",
}
FEATURES = ("rain7", "rain30", "rain180", "pet30", "pet180", "balance365", "balance730",
            "temp7", "coldRain120", "thaw30", "sinYear", "cosYear")
TEST_START = np.datetime64("2016-01-05", "D")
VALID_START = np.datetime64("2013-01-01", "D")


def _source(name, directory):
    path = directory / name.replace("/", "_")
    if not path.exists():
        with urlopen(BASE + name, timeout=120) as response:
            payload = response.read()
        if sha256(payload).hexdigest() != HASHES[name]:
            raise ValueError(f"Bad download: {name}")
        path.write_bytes(payload)
    if sha256(path.read_bytes()).hexdigest() != HASHES[name]:
        raise ValueError(f"Data hash mismatch: {path}")
    return path


def _heads(path):
    # The authors' scripts/03_analyse.ipynb uses first occurrence per date.
    values = {}
    with path.open(encoding="utf-8", newline="") as stream:
        for row in csv.DictReader(stream):
            values.setdefault(row["Date"], float(row["head"]))
    return values


def _features(dates, days, rain, temperature, pet):
    pos = np.searchsorted(days, dates)
    if np.any(np.diff(days).astype(int) != 1) or pos.min() < 730 or not np.array_equal(days[pos], dates):
        raise ValueError("Incomplete daily history")
    def trailing(values, window):
        # c[i] is the sum up to, but excluding, calendar day i.
        c = np.r_[0., np.cumsum(values, dtype=float)]
        return c[pos] - c[pos - window]

    origin = dates.astype("datetime64[Y]")
    year = origin.astype("datetime64[D]")
    year_length = (origin + 1).astype("datetime64[D]") - year
    phase = (2 * np.pi) * ((dates - year) / year_length)
    return np.column_stack((
        trailing(rain, 7), trailing(rain, 30), trailing(rain, 180),
        trailing(pet, 30), trailing(pet, 180),
        trailing(rain - pet, 365), trailing(rain - pet, 730),
        trailing(temperature, 7) / 7, trailing(rain * (temperature <= 0), 120),
        trailing(np.maximum(temperature, 0), 30), np.sin(phase), np.cos(phase),
    ))


def _weather(path, dates):
    with path.open(encoding="utf-8", newline="") as stream:
        rows = list(csv.DictReader(stream))
    days = np.asarray([r["time"] for r in rows], dtype="datetime64[D]")
    variables = [np.asarray([r[k] for r in rows], dtype=float) for k in ("rr", "tg", "et")]
    if not np.isfinite(variables).all():
        raise ValueError("Nonfinite weather")
    return _features(dates, days, *variables)


def _forecasts(path, test_dates):
    keys = [str(d) for d in test_dates]
    days = set(keys)
    with path.open(encoding="utf-8", newline="") as stream:
        rows = csv.reader(stream)
        teams, sites, fields = next(rows), next(rows), next(rows)
        columns = {n: t for n, t in enumerate(teams)
                   if sites[n] == "Sweden_1" and fields[n] == "Simulated Head"}
        samples = {}
        for row in rows:
            if row[0] in days:
                if row[0] in samples:
                    raise ValueError("Repeated prediction date")
                samples[row[0]] = row
    if set(samples) != days or len(columns) != 15:
        raise ValueError("Unexpected coverage or participants")
    complete = {}
    for n, team in columns.items():
        values = [samples[k][n] for k in keys]
        if all(v == "" for v in values):
            continue
        vector = np.asarray(values, dtype=float)
        if not np.isfinite(vector).all():
            raise ValueError(f"Partial forecast for {team}")
        complete[team] = vector
    if len(complete) != 11:
        raise ValueError("Unexpected number of complete forecasts")
    return complete


def load(directory=None):
    """Return X, y, dates, test predictions by team, and best archived team by NSE.

    X has FEATURES in order. y is measured hydraulic head in metres.
    Arrays in the prediction dictionary correspond to y[dates >= TEST_START].
    """
    folder = Path(__file__).resolve().parent if directory is None else Path(directory)
    folder.mkdir(parents=True, exist_ok=True)
    train = _heads(_source("data/Sweden_1/heads.csv", folder))
    full = _heads(_source("data/Sweden_1/heads_full.csv", folder))
    if len(train) != 783 or {k: v for k, v in full.items() if k < "2016"} != train:
        raise ValueError("Calibration split changed")
    dates = np.array(sorted(full), dtype="datetime64[D]")
    y = np.array([full[str(d)] for d in dates])
    test = dates >= TEST_START
    if len(dates) != 1044 or test.sum() != 261 or dates[-1] != np.datetime64("2020-12-29"):
        raise ValueError("Observed period changed")
    x = _weather(_source("data/Sweden_1/input_data.csv", folder), dates)
    if x.shape != (1044, len(FEATURES)) or not np.isfinite(x).all() or not np.isfinite(y).all():
        raise ValueError("Invalid feature matrix or measurements")
    predictors = _forecasts(_source("data/all_results.csv", folder), dates[test])
    # All teams cover identical dates, so lowest SSE and highest NSE agree.
    best = min(predictors, key=lambda team: np.sum((predictors[team] - y[test]) ** 2))
    return x, y, dates, predictors, best


if __name__ == "__main__":
    X, y, dates, forecasts, best = load()
    valid = (dates >= VALID_START) & (dates < TEST_START)
    target = y[dates >= TEST_START]
    print(X.shape, "train", (dates < VALID_START).sum(), "validation", valid.sum(),
          "test", len(target), "best archived NSE", best)
    print("team,NSE,MAE_m,RMSE_m")
    for team, prediction in forecasts.items():
        error = prediction - target
        nse = 1 - np.sum(error ** 2) / np.sum((target - target.mean()) ** 2)
        print(f"{team},{nse:.8f},{np.mean(np.abs(error)):.8f},{np.sqrt(np.mean(error**2)):.8f}")
