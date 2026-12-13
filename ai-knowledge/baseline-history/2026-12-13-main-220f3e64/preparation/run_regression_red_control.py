#!/usr/bin/env python3
"""NEW controlled mutant, never an old verifier or qualification receipt.

Reproduce the reviewed missing/non-numeric-to-zero risk without running Java or
modifying the verifier: temporarily replace only its numeric binding guard.
The selected regression tests must FAIL; expected process exit is 1.
"""
import sys
import unittest
from unittest.mock import patch
import verify_checkpoint as v
import test_verify_checkpoint as tests


def permissive_native_fallback(complexity):
    return {'schemaVersion': 1, **{key: float(complexity[key]) if type(complexity.get(key)) in (int, float) else 0.0
                                  for key in v.NATIVE_METRICS}, 'contextDebtModelVersion': 'context-footprint-v3'}


suite = unittest.TestSuite(tests.NumericAndNativeControls(name) for name in (
    'test_missing_every_original_numeric_field_rejected',
    'test_missing_and_wrong_concept_radius_rejected_before_projection'))
with patch.object(v, 'original_snapshot_binding', permissive_native_fallback):
    result = unittest.TextTestRunner(verbosity=2).run(suite)
sys.exit(0 if result.wasSuccessful() else 1)
