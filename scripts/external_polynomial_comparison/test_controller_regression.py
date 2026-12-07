import io
import unittest

from external_polynomial_comparison import controller_regression as regression


def named_case(identity, skip=False):
    class NamedCase(unittest.TestCase):
        def id(self):
            return identity

        def runTest(self):
            if skip:
                self.skipTest('fixture skip')

    return NamedCase()


class ControllerRegressionSelectionTest(unittest.TestCase):
    def test_nested_inventory_retains_every_other_case_in_order(self):
        first = named_case('first')
        last = named_case('last')
        suite = unittest.TestSuite([first, unittest.TestSuite([
            named_case(regression.GRADLE_FIXTURE), last])])
        self.assertEqual([first, last], regression.select(suite))

    def test_missing_gradle_fixture_is_rejected(self):
        with self.assertRaises(ValueError):
            regression.select(unittest.TestSuite([named_case('only')]))

    def test_duplicate_identity_is_rejected(self):
        with self.assertRaises(ValueError):
            regression.select(unittest.TestSuite([
                named_case(regression.GRADLE_FIXTURE), named_case('same'), named_case('same')]))

    def test_skipped_or_incomplete_execution_is_not_parity(self):
        runner = unittest.TextTestRunner(stream=io.StringIO())
        result = runner.run(unittest.TestSuite([named_case('skip', skip=True)]))
        self.assertFalse(regression.complete(result, 1))
        result = runner.run(unittest.TestSuite([named_case('pass')]))
        self.assertTrue(regression.complete(result, 1))
        self.assertFalse(regression.complete(result, 2))
