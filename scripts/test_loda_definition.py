import unittest

from loda_definition import catalogue_definition, compare_definition


def entry(statement, offset=0):
    raw = (statement + f"\n%O A123456 {offset},1\n").encode()
    return catalogue_definition(raw, "A123456", offset)


class DefinitionTest(unittest.TestCase):
    def test_integer_valued_polynomial_with_offset(self):
        ref = entry("%F A123456 a(n) = (n^2 - n)/2.", -3)
        code = "#offset -3\nmov $1,$0\nsub $1,1\nmul $0,$1\ndiv $0,2"
        rows = [(n, n * (n-1) // 2) for n in range(-3, 1)]
        self.assertEqual("proved", compare_definition(ref, code, rows)["status"])
        self.assertEqual("finite-match", compare_definition(ref, code + "\ndiv $0,4", [])["status"])

    def test_hidden_polynomial_mismatch(self):
        ref = entry("%F A123456 a(n) = 0.")
        code = "mov $1,$0\nsub $1,1\nmul $0,$1"
        result = compare_definition(ref, code, [(0, 0), (1, 0)])
        self.assertEqual(("counterexample", 2, 2), (result["status"], result["index"], result["actual"]))

    def test_complete_period_states(self):
        ref = entry("%N A123456 Period 2: repeat [0, 1].")
        rows = [(n, n % 2) for n in range(6)]
        code = "mod $0,6\nmod $0,2"
        self.assertEqual("proved", compare_definition(ref, code, rows)["status"])
        for text, given in [(code, rows[:4]), ("mov $1,$0\n" + code, rows),
                            (code + "\nseq $0,1", rows)]:
            self.assertEqual("finite-match", compare_definition(ref, text, given)["status"])

    def test_radix_recurrence_requires_initial_value_divisor_and_full_domain(self):
        source = "%S A123456 0,1,4,9\n%F A123456 a(10n+k) = a(n)+k^2, 0 <= k < 10."
        code = "#offset 0\nlpb $0\nmov $2,$0\nmod $2,10\npow $2,2\nadd $1,$2\ndiv $0,10\nlpe\nmov $0,$1"
        ref = entry(source)
        self.assertEqual(27, ref.term(333))
        self.assertEqual("proved", compare_definition(ref, code, [(0, 0)])["status"])
        for damage in ("div $0,0", "div $0,1", "div $0,11", "mul $0,10"):
            self.assertEqual("finite-match", compare_definition(ref, code.replace("div $0,10", damage), [])["status"])
        for damaged in (source.replace("< 10", "< 9"), source.replace("%S", "%T"),
                        source.replace("0 <=", "1 <="), source + " except at n=100."):
            self.assertIsNone(entry(damaged))
        self.assertEqual("counterexample", compare_definition(ref, code, [(0, 1)])["status"])
        self.assertIsNone(entry(source, 2))

    def test_carryless_definition_requires_matching_radix_and_complete_program(self):
        ref = entry("%N A123456 Nimsum n + 22.")
        self.assertEqual(121 ^ 22, ref.term(121))
        self.assertEqual("proved", compare_definition(ref, "bxo $0,22", [(0, 22)])["status"])
        for code in ("bxo $0,23", "bxo $0,22\nadd $0,1", "#offset 1\nbxo $0,22"):
            self.assertEqual("finite-match", compare_definition(ref, code, [])["status"])
        ternary = entry("%N A123456 Tersum n + 3.")
        self.assertEqual(0, ternary.term(6))
        self.assertEqual("finite-match", compare_definition(ternary, "bxo $0,3", [])["status"])

    def test_reject_partial_or_different_definitions(self):
        for suffix in (" for n > 5.", " + sin(n).", " when n is even.", " + n^-1.", " + +x."):
            self.assertIsNone(entry("%F A123456 a(n) = n^2" + suffix))
        self.assertIsNone(entry("%F A123456 a(n) = (n + 1)/2."))
        self.assertIsNone(entry("%F A123456 a(n) = 1 2."))
        self.assertIsNone(entry("%F A123456 a(n) = n^1 2."))
        self.assertIsNone(entry("%F A123456 Conjecture:\n%F A123456 a(n) = n^2."))
        self.assertIsNone(entry("%F A123456 a(n) = n^2.\n%F A123456 for n > 3."))
        with self.assertRaises(ValueError):
            catalogue_definition(b"%N A123456 Period 2: repeat [0, 1].", "A123456", 0)


if __name__ == "__main__":
    unittest.main()
