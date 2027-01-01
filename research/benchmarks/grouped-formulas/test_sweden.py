"""Run with python3 -m unittest test_sweden.py. No prediction models required."""
import csv
from pathlib import Path
import tempfile
import unittest

import numpy as np
import sweden


class CheckSweden(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.x, cls.y, cls.dates, cls.forecasts, cls.winner = sweden.load()
        cls.folder = Path(sweden.__file__).resolve().parent

    def test_calendar_and_duplicate_selection(self):
        dates = self.dates
        self.assertEqual(len(dates), 1044)
        self.assertEqual(np.count_nonzero(dates < sweden.VALID_START), 626)
        self.assertEqual(np.count_nonzero(dates < sweden.TEST_START), 783)
        self.assertTrue(np.all(np.diff(dates) == np.timedelta64(7, "D")))
        self.assertEqual(self.y[dates == np.datetime64("2017-06-13")].item(), 241.58)

    def test_no_current_day_or_future_weather(self):
        days = np.arange(np.datetime64("2000-01-01"), np.datetime64("2004-01-01"))
        dates = days[[800, 900]]
        data = np.ones((3, len(days)))
        original = sweden._features(dates, days, *data)
        data[:, 800:] = -10
        changed = sweden._features(dates, days, *data)
        np.testing.assert_array_equal(original[0], changed[0])
        self.assertFalse(np.array_equal(original[1], changed[1]))

    def test_independent_lagged_features(self):
        with (self.folder / "data_Sweden_1_input_data.csv").open(encoding="utf-8") as file:
            by_date = {r["time"]: r for r in csv.DictReader(file)}
        for index in (0, 625, 782, 783, 1043):
            day = self.dates[index]
            past = [by_date[str(day - np.timedelta64(i, "D"))] for i in range(1,731)]
            def total(key, length):
                return sum(float(r[key]) for r in past[:length])
            expected = [total("rr", n) for n in (7, 30, 180)]
            expected += [total("et", n) for n in (30, 180)]
            expected += [total("rr", n) - total("et", n) for n in (365, 730)]
            expected += [total("tg", 7) / 7,
                         sum(float(r["rr"]) for r in past[:120] if float(r["tg"]) <= 0),
                         sum(max(0, float(r["tg"])) for r in past[:30])]
            np.testing.assert_allclose(self.x[index, :10], expected, rtol=0, atol=1e-8)

    def test_references(self):
        self.assertEqual(len(self.forecasts), 11)
        self.assertEqual(self.winner, "MxNl")
        y = self.y[self.dates >= sweden.TEST_START]
        for pred in self.forecasts.values():
            self.assertEqual(len(pred), 261)
            self.assertGreater(np.sum((pred-y)**2), np.sum((y-y.mean())**2))
        err = self.forecasts["MxNl"] - y
        self.assertAlmostEqual(np.mean(abs(err)), .28172715509677937, places=11)
        self.assertAlmostEqual(np.sqrt(np.mean(err**2)), .32961032, places=7)

    def test_resists_corrupt_cache(self):
        with tempfile.TemporaryDirectory() as tmp:
            name = "data/Sweden_1/heads.csv"
            (Path(tmp) / name.replace("/", "_")).write_bytes(b"corrupt")
            with self.assertRaises(ValueError):
                sweden._source(name, Path(tmp))


if __name__ == "__main__":
    unittest.main()
