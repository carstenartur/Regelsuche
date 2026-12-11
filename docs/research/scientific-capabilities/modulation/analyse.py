#!/usr/bin/env python3
"""Summarize every frozen modulation row and check the deterministic replay."""
import collections
import csv
import hashlib
import json
from pathlib import Path
import statistics

ROOT = Path(__file__).resolve().parent
rows = list(csv.DictReader((ROOT / 'run-1.tsv').open(encoding='utf-8'), delimiter='\t'))
replay = list(csv.DictReader((ROOT / 'run-2.tsv').open(encoding='utf-8'), delimiter='\t'))
assert len(rows) == len(replay) == 104
nontime = lambda row: {k: v for k, v in row.items() if k != 'elapsed_ns'}
assert [nontime(row) for row in rows] == [nontime(row) for row in replay]
errors = lambda row: max(float(row['selected_inside']), float(row['selected_outside']))
result = {'source': '30d6531', 'rows_per_run': len(rows), 'non_time_replay_identical': True,
          'families': {}, 'arms': {}, 'threshold_wins': [], 'threshold_losses': [], 'material_wins': [], 'material_losses': []}
for family in dict.fromkeys(row['family'] for row in rows):
    result['families'][family] = {}
    for arm in ['broad', 'broad_plus_modulation']:
        group = [r for r in rows if r['family'] == family and r['arm'] == arm]
        result['families'][family][arm] = {
            'tasks': len(group), 'selected': sum(r['selected_success'] == 'true' for r in group),
            'available': sum(int(r['available_success']) > 0 for r in group),
            'clean_selected': sum(r['selected_success'] == 'true' and r['noise'] == '0' for r in group),
            'noisy_selected': sum(r['selected_success'] == 'true' and r['noise'] == '1' for r in group),
            'maximum_errors': [errors(r) for r in group]}
for arm in ['broad', 'broad_plus_modulation']:
    group = [r for r in rows if r['arm'] == arm]
    result['arms'][arm] = {
        'selected': sum(r['selected_success'] == 'true' for r in group),
        'available': sum(int(r['available_success']) > 0 for r in group),
        'nonfinite_pool_predictions': sum(int(r['nonfinite']) for r in group),
        'common_evaluations': sum(int(r['common_evaluations']) for r in group),
        'provider_work': sum(int(r['provider_work']) for r in group),
        'provider_fits': sum(int(r['provider_fits']) for r in group),
        'provider_systems': sum(int(r['provider_systems']) for r in group),
        'provider_stop': dict(collections.Counter(r['provider_stop'] for r in group)),
        'seconds_run_1': sum(int(r['elapsed_ns']) for r in group) / 1e9,
        'seconds_run_2': sum(int(r['elapsed_ns']) for r in replay if r['arm'] == arm) / 1e9,
        'median_seconds_run_1': statistics.median(int(r['elapsed_ns']) for r in group) / 1e9}
for base, treatment in zip(rows[::2], rows[1::2]):
    key = [base['family'], int(base['seed']), int(base['noise'])]
    assert key == [treatment['family'], int(treatment['seed']), int(treatment['noise'])]
    old, new = errors(base), errors(treatment)
    item = {'case': key, 'before': old, 'after': new}
    if old > 1e-3 >= new: result['threshold_wins'].append(item)
    if old <= 1e-3 < new: result['threshold_losses'].append(item)
    if new <= .5 * old and old - new >= 1e-4: result['material_wins'].append(item)
    if old <= .5 * new and new - old >= 1e-4: result['material_losses'].append(item)
result['files'] = {name: hashlib.sha256((ROOT / name).read_bytes()).hexdigest()
                   for name in ['PROTOCOL.md', 'run-1.tsv', 'run-2.tsv']}
(ROOT / 'summary.json').write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
print(json.dumps({k: v for k, v in result.items() if k not in ('families', 'files')}, indent=2))
