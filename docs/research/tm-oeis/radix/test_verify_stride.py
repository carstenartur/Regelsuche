"""Tamper with certificates and machine instructions to exercise the independent verifier."""
from copy import deepcopy
from hashlib import sha256
import json
from pathlib import Path
import unittest

from verify_stride import check_certificate, verify_program


class StrideVerifierTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        study = Path(__file__).parent
        report = json.loads((study / "native-programs.json").read_bytes())["A048736"]
        cls.definition = "%N A048736 " + report["certificate"]["source_definition"]
        cls.certificate = json.loads((study / "programs/A048736.json").read_bytes())
        cls.program = (study / "programs/A048736.asm").read_bytes()
        cls.digest = next(row["sha256"] for row in report["programs"] if row["name"] == "strided.asm")

    def test_saved_native_program_has_verified_transition(self):
        self.assertEqual(sha256(self.program).hexdigest(), self.digest)
        check_certificate(self.certificate, self.definition)
        verify_program(self.program.decode(), self.certificate)

    def test_rejects_changed_implicit_equation_and_extra_columns(self):
        for field, change in (
            ("factors", lambda terms: terms + [3]),
            ("monomials", lambda terms: terms + [terms[0]]),
            ("weights", lambda weights: weights[:2] + [11]),
            ("initial", lambda seeds: [0] + seeds[1:]),
        ):
            with self.subTest(field=field):
                proof = deepcopy(self.certificate)
                proof[field] = change(proof[field])
                with self.assertRaises(AssertionError):
                    check_certificate(proof, self.definition)

    def test_rejects_changed_setup_counter_coefficient_and_destination(self):
        original = self.program.decode()
        for before, after in (
            ("mul $3,17", "mul $3,18"),
            ("sub $0,1", "sub $0,2"),
            ("mul $3,10", "mul $3,11"),
            ("mov $7,$1", "mov $7,$3"),
        ):
            with self.subTest(instruction=before):
                self.assertIn(before, original)
                with self.assertRaises(AssertionError):
                    verify_program(original.replace(before, after), self.certificate)
