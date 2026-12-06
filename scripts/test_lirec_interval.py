#!/usr/bin/env python3
import csv
from fractions import Fraction
from io import StringIO
import subprocess
import sys
from pathlib import Path
import tempfile
import unittest

from lirec_demo_pi import pi_reference
from lirec_interval import endpoint, numerical_candidates


class NamedConstantLookupTest(unittest.TestCase):
    prefix = "const_id,name,value,precision\n"

    def query(self, rows, lower, upper):
        return list(numerical_candidates(StringIO(self.prefix + rows), endpoint(lower), endpoint(upper)))

    def test_synthetic_values_closed_endpoints_precision_and_csv_quoting(self):
        rows = ('1,"example, not a database row",0.1250,4\n'
                '2,negative,-2.40E+5,3\n3,tiny,0.000123,3\n4,low,0,1\n5,unrelated,7,1\n')
        self.assertEqual(self.query(rows, "1/8", "0.125")[0]["name"], "example, not a database row")
        self.assertEqual(self.query(rows, "0.1251", "1251/10000")[0]["candidate_reason"], "reported_precision_overlap")
        self.assertEqual(self.query(rows, "0.12511", "0.12512"), [])
        self.assertEqual(self.query(rows, "-241000", "-241000")[0]["name"], "negative")
        self.assertEqual(self.query(rows, "0.000124", "0.000124")[0]["name"], "tiny")
        self.assertEqual(self.query(rows, "0", "0")[0]["name"], "low")
        self.assertEqual(self.query(rows, "1e-100", "1e-100"), [])

    def test_exact_rationals_and_consecutive_decimal_digits(self):
        rows = "1,rounded,1.0000000000000000000000000001,29\n"
        self.assertEqual(self.query(rows, "1", "1")[0]["candidate_reason"], "reported_precision_overlap")
        self.assertEqual(self.query(rows, "0.9999999999999999999999999999", "0.9999999999999999999999999999"), [])
        self.assertEqual(endpoint("-7/12"), Fraction(-7, 12))
        self.assertEqual(endpoint("2.5e-3"), Fraction(1, 400))

    def test_bad_data_fail_instead_of_false_hits(self):
        for row in ["id,x,NaN,10", "id,x,2.5,0", "id,x,,5", "id,x,1.2,2,extra"]:
            with self.subTest(row=row), self.assertRaisesRegex(ValueError, "CSV line 2"):
                self.query(row + "\n", "0", "3")
        with self.assertRaisesRegex(ValueError, "lower endpoint"):
            self.query("", "2", "1")
        with self.assertRaises(ZeroDivisionError):
            endpoint("1/0")
        with self.assertRaisesRegex(ValueError, "headers"):
            list(numerical_candidates(StringIO("name,value\npi,3.14\n"), Fraction(3), Fraction(4)))

    def test_cli_reruns_demo_at_rational_challenge_endpoints(self):
        scripts = Path(__file__).resolve().parent
        with tempfile.TemporaryDirectory() as scratch:
            csv_path = Path(scratch) / "synthetic.csv"
            with csv_path.open("w") as output:
                subprocess.run([sys.executable, scripts / "lirec_demo_pi.py"], stdout=output, check=True)
            proc = subprocess.run([sys.executable, scripts / "lirec_interval.py", csv_path,
                                   "47925629869359104/15255201789002175",
                                   "77242771223173136384/24587137716568822395"],
                                  check=True, capture_output=True, text=True)
            row, = csv.DictReader(StringIO(proc.stdout))
            self.assertEqual(row["name"], "LOCAL-DEMO-pi")
            self.assertEqual(row["candidate_reason"], "stored_value_in_interval")
            self.assertEqual(row["value"], pi_reference())
            self.assertEqual(row["value"], "3.14159265358979323846264338327950288419716939937510582097494")


if __name__ == "__main__":
    unittest.main()
