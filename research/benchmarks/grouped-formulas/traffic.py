"""Six-hour traffic forecast data for MN DOT traffic counter 301 on westbound I-94.

J. Hogue (2019), Metro Interstate Traffic Volume, https://doi.org/10.24432/C5X60B
CC BY 4.0, https://creativecommons.org/licenses/by/4.0/
Data audit and consecutive-window rule adapted from sections 3.1–3.2 of
https://doi.org/10.3389/ffutr.2026.1942649. This uses a new calendar split,
a weekly history and fewer inputs. It does not reproduce the study's test score.
"""
import hashlib
from pathlib import Path
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile

import numpy as np
import pandas as pd

URL = "https://archive.ics.uci.edu/static/public/492/metro+interstate+traffic+volume.zip"
SHA256 = "b99aeabcbd6cc86f642da3a79d90883425798f58abd3b3302da2fa19dda73768"
START, VALID, TEST, END = np.array(["2017-03-01", "2018-03-01", "2018-06-01", "2018-10-01"],
                                    dtype="datetime64[h]")
FEATURES = ("last", "yesterday", "last_week", "median_three_weeks", "last_week_change",
            "hourly_change", "hour_sin", "hour_cos", "weekday_sin", "weekday_cos",
            "month_sin", "month_cos", "weekend", "holiday")


def download(path):
    if path.exists():
        if hashlib.sha256(path.read_bytes()).hexdigest() != SHA256:
            raise ValueError(f"{path}: unexpected SHA-256")
        return
    with urlopen(URL, timeout=60) as response:
        payload = response.read(2_000_000)
    if hashlib.sha256(payload).hexdigest() != SHA256:
        raise ValueError("Unexpected UCI download")
    path.parent.mkdir(exist_ok=True, parents=True)
    with tempfile.TemporaryDirectory(dir=path.parent) as tmp:
        candidate = Path(tmp) / path.name
        candidate.write_bytes(payload)
        candidate.replace(path)


def load(path="data/traffic.zip"):
    """Return features, vehicles per hour and target hour, preserving source local time."""
    path = Path(path)
    download(path)
    with ZipFile(path) as archive, archive.open("Metro_Interstate_Traffic_Volume.csv.gz") as stream:
        raw = pd.read_csv(stream, compression="gzip", keep_default_na=False, parse_dates=["date_time"])
    frame = raw.drop_duplicates()
    hours = frame.groupby("date_time", sort=True)
    sizes = hours.size()
    repeated = sizes[sizes > 1]
    if (len(raw), len(raw) - len(frame), len(sizes), len(repeated), repeated.sum()) != (
            48204, 17, 40575, 5430, 13042) or hours.traffic_volume.nunique().max() != 1:
        raise ValueError("Unexpected I-94 duplicates or conflicting vehicle counts")
    # Multiple weather labels share the same traffic count. Exclude the single
    # failed rain sensor hour in 2016 only for consistency with the study audit.
    counts = hours.traffic_volume.first()[hours.rain_1h.max() != 9831.30]
    times = counts.index
    if len(times) != 40574 or sum(np.diff(times.to_numpy()) > np.timedelta64(1, "h")) != 2589:
        raise ValueError("Unexpected count of usable hours or gaps")
    # The source records holiday names at midnight. This calendar is known in
    # advance. No observed future weather or traffic enters the feature matrix.
    holidays = frame.loc[frame.holiday != "None", "date_time"].dt.normalize().unique()
    # Require the preceding 24 input hours and the intervening 6-hour path
    # through target t. The path is checked for time coverage only.
    valid = (times.to_series().diff(29) == pd.Timedelta(hours=29)).to_numpy()
    dates = times.to_numpy(dtype="datetime64[h]")
    valid &= (dates >= START) & (dates < END)
    # Embargo the last six target hours before each change of model-fitting
    # period so no fitted labels extend into the next period's first forecast.
    for boundary in (VALID, TEST):
        valid &= (dates < boundary - np.timedelta64(6, "h")) | (dates >= boundary)
    target = times[valid]

    def lag(h):
        # Timestamp lookup, never a row offset or an interpolated value.
        return counts.reindex(target - pd.Timedelta(hours=h)).to_numpy(float)

    last, yesterday, week = lag(6), lag(24), lag(168)
    weekly = np.median([week, lag(336), lag(504)], axis=0)
    cols = [last, yesterday, week, weekly, last - lag(174), last - lag(7)]
    for values, period in [(target.hour, 24), (target.weekday, 7), (target.month - 1, 12)]:
        angle = 2 * np.pi * values / period
        cols.extend((np.sin(angle), np.cos(angle)))
    cols.extend((target.weekday >= 5, target.normalize().isin(holidays)))
    x = np.column_stack(cols)
    complete = np.isfinite(x).all(axis=1)
    return x[complete], counts.to_numpy(float)[valid][complete], dates[valid][complete]


if __name__ == "__main__":
    features, y, dates = load()
    print(features.shape, dates.dtype)
    for lower, upper in [(START, VALID), (VALID, TEST), (TEST, END)]:
        block = dates[(lower <= dates) & (dates < upper)]
        print(len(block), block.min(), block.max())
