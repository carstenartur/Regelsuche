#!/usr/bin/env python3
"""Verify preserved original evidence, measured metadata and the limit-fix replay."""
import collections
import csv
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent
read = lambda name: list(csv.DictReader((ROOT / name).open(encoding='utf-8'), delimiter='\t'))
old = read('run-1.tsv')
fixed = read('fixed-run-1.tsv')
repeat = read('fixed-run-2.tsv')
metadata = read('complexity-frozen.tsv')
metadata_replay = read('complexity-replay.tsv')
fixed_metadata = read('complexity-fixed.tsv')
assert len(old) == len(fixed) == len(repeat) == len(metadata) == len(fixed_metadata) == 104
nontime = lambda rows: [{k: v for k, v in row.items() if k != 'elapsed_ns'} for row in rows]
assert nontime(fixed) == nontime(repeat)
assert nontime(old) == nontime(metadata_replay)
key_fields = ['family', 'seed', 'noise', 'arm']
score_fields = ['selected_inside', 'selected_outside', 'formula']
for records, sidecar in [(old, metadata), (fixed, fixed_metadata)]:
    for row, details in zip(records, sidecar):
        assert all(row[field] == details[field] for field in key_fields + score_fields)
        assert int(details['selected_complexity']) >= 1
        assert int(details['selected_parameters']) >= -1
original_summary = json.loads((ROOT / 'summary.json').read_text(encoding='utf-8'))
for name, digest in original_summary['files'].items():
    assert hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == digest
changes = []
fields = collections.Counter()
for before, after in zip(old, fixed):
    assert all(before[field] == after[field] for field in key_fields)
    different = {field: {'before': before[field], 'after': after[field]}
                 for field in before if field != 'elapsed_ns' and before[field] != after[field]}
    if different:
        changes.append({'key': [before[field] for field in key_fields], 'fields': different})
        fields.update(different.keys())
report = {
    'historical_source': '30d6531', 'historical_metadata_instrumentation': '81389bc',
    'fixed_source': 'b7d9fce', 'rows_per_run': 104, 'fixed_non_time_replay_cells_equal': 1872,
    'original_raw_hashes_unchanged': True,
    'complexity_sidecars_match_keys_formulas_and_scores': True,
    'original_and_fixed_metadata_equal': metadata == fixed_metadata,
    'changed_non_time_fields': dict(fields), 'changed_rows': changes, 'arms': {}}
for arm in ['broad', 'broad_plus_modulation']:
    rows = [r for r in fixed if r['arm'] == arm]
    report['arms'][arm] = {
        'selected': sum(r['selected_success'] == 'true' for r in rows),
        'available': sum(int(r['available_success']) > 0 for r in rows),
        'provider_work': sum(int(r['provider_work']) for r in rows),
        'common_evaluations': sum(int(r['common_evaluations']) for r in rows),
        'seconds_run_1': sum(int(r['elapsed_ns']) for r in rows) / 1e9,
        'seconds_run_2': sum(int(r['elapsed_ns']) for r in repeat if r['arm'] == arm) / 1e9}
report['files'] = {name: hashlib.sha256((ROOT / name).read_bytes()).hexdigest() for name in
                   ['complexity-frozen.tsv', 'complexity-replay.tsv', 'complexity-fixed.tsv', 'fixed-run-1.tsv', 'fixed-run-2.tsv']}
(ROOT / 'revision-verification.json').write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
print(json.dumps({k: v for k, v in report.items() if k not in ('changed_rows', 'files')}, indent=2))
