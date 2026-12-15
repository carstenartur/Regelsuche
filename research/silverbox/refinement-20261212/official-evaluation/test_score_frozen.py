"""Exercise the real scorer CLI on archived vectors and one damaged copy.

Run from a clean committed checkout with the pinned author's dependencies:

SILVERBOX_AUTHOR_REPO=/path/to/nonlinear_benchmarks \
SILVERBOX_CACHE=/path/to/cache \
SILVERBOX_TEST_OUTPUT=/path/to/new/test-output \
python -m unittest discover -s \
  docs/research/silverbox/refinement-20261212/official-evaluation \
  -p test_score_frozen.py -v

The original archived vectors, coefficients and measured data are never changed.
No fitting, model selection or additional benchmark result is performed.
"""

import csv
import gzip
import hashlib
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
import unittest


HERE = Path(__file__).resolve().parent
REPO = HERE.parents[4]
CONFIGURED = all(os.environ.get(name) for name in ('SILVERBOX_AUTHOR_REPO', 'SILVERBOX_CACHE'))


@unittest.skipUnless(CONFIGURED, 'set SILVERBOX_AUTHOR_REPO and SILVERBOX_CACHE for the recorded-data CLI test')
class FrozenScoreCliTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.loader = Path(os.environ['SILVERBOX_AUTHOR_REPO']).resolve()
        cls.cache = Path(os.environ['SILVERBOX_CACHE']).resolve()
        destination = os.environ.get('SILVERBOX_TEST_OUTPUT')
        if destination:
            cls.output = Path(destination).resolve()
            cls.output.mkdir(parents=True, exist_ok=False)
        else:
            temporary = tempfile.TemporaryDirectory(prefix='silverbox-score-cli-')
            cls.addClassCleanup(temporary.cleanup)
            cls.output = Path(temporary.name)

    def setUp(self):
        self.output = self.output / self._testMethodName
        self.output.mkdir()
        planned = self.run_cli('plan')
        self.assertEqual(0, planned.returncode, planned.stderr)
        shutil.copyfile(HERE / 'evidence/native-index.tsv', self.output / 'native-index.tsv')
        with gzip.open(HERE / 'evidence/native-predictions.bin.gz', 'rb') as source:
            (self.output / 'native-predictions.bin').write_bytes(source.read())

    def run_cli(self, phase):
        command = [sys.executable, str(HERE / 'score_frozen.py'), phase,
                   '--loader', str(self.loader), '--cache', str(self.cache),
                   '--output', str(self.output)]
        completed = subprocess.run(command, cwd=REPO, capture_output=True, text=True, timeout=120)
        (self.output / (phase + '.stdout.txt')).write_text(completed.stdout, encoding='utf-8')
        (self.output / (phase + '.stderr.txt')).write_text(completed.stderr, encoding='utf-8')
        (self.output / (phase + '.command.json')).write_text(json.dumps({
            'command': command, 'returncode': completed.returncode,
        }, indent=2) + '\n', encoding='utf-8')
        return completed

    def test_archived_native_vectors_pass(self):
        completed = self.run_cli('score')
        self.assertEqual(0, completed.returncode, completed.stderr)
        result = json.loads((self.output / 'results.json').read_text(encoding='utf-8'))
        self.assertTrue(result['all_vectors_verified'])
        self.assertEqual(12, len(result['results']))
        self.assertTrue(all(row['verified'] for row in result['results']))

    def test_numerical_discrepancy_fails_after_retaining_all_results(self):
        index_path = self.output / 'native-index.tsv'
        with index_path.open(encoding='utf-8', newline='') as source:
            reader = csv.DictReader(source, delimiter='\t')
            fields = reader.fieldnames
            rows = list(reader)
        target = next(row for row in rows if (row['profile'], row['arm'], row['segment'])
                      == ('feedback', 'refined', 'multisine'))
        binary_path = self.output / 'native-predictions.bin'
        payload = bytearray(binary_path.read_bytes())
        start = int(target['offset_doubles']) * 8
        position = start + int(target['warmup']) * 8
        original = struct.unpack_from('>d', payload, position)[0]
        changed = original + 0.001
        struct.pack_into('>d', payload, position, changed)
        end = start + int(target['length']) * 8
        # Keep the vector checksum consistent so the numerical verification,
        # rather than the earlier transport-integrity check, detects the damage.
        target['prediction_sha256'] = hashlib.sha256(payload[start:end]).hexdigest()
        binary_path.write_bytes(payload)
        with index_path.open('w', encoding='utf-8', newline='') as destination:
            writer = csv.DictWriter(destination, fields, delimiter='\t', lineterminator='\n')
            writer.writeheader()
            writer.writerows(rows)
        (self.output / 'test-mutation.json').write_text(json.dumps({
            'purpose': 'negative CLI regression only; not a new benchmark result',
            'profile': target['profile'], 'arm': target['arm'], 'segment': target['segment'],
            'segment_sample': int(target['warmup']), 'original_V': original, 'changed_V': changed,
            'prediction_sha256': target['prediction_sha256'],
        }, indent=2) + '\n', encoding='utf-8')

        completed = self.run_cli('score')
        result = json.loads((self.output / 'results.json').read_text(encoding='utf-8'))
        self.assertEqual(12, len(result['results']))
        self.assertFalse(result['all_vectors_verified'])
        failures = [row for row in result['results'] if not row['verified']]
        self.assertEqual(1, len(failures))
        self.assertEqual(('feedback', 'refined', 'multisine'),
                         tuple(failures[0][key] for key in ('profile', 'arm', 'segment')))
        self.assertGreater(failures[0]['maximum_prediction_difference_V'], 0.0009)
        self.assertEqual(12, len((self.output / 'scores.jsonl').read_text(encoding='utf-8').splitlines()))
        self.assertNotEqual(0, completed.returncode, 'numerical verification failure must fail the CLI')


if __name__ == '__main__':
    unittest.main()
