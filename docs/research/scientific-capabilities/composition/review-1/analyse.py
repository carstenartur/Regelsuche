#!/usr/bin/env python3
"""Read and check the supplemental evidence without generating or fitting data."""
import csv
import hashlib
import json
import math
from pathlib import Path
import statistics

from collect import FROZEN


ROOT = Path(__file__).resolve().parent
RESULTS = ROOT / 'results'
ORIGINAL = ROOT.parent / 'results'
TIME_FIELDS = {'milliseconds', 'base_milliseconds', 'extra_milliseconds'}


def rows(path):
    with path.open(encoding='utf-8', newline='') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def key(row):
    return tuple(row.get(field, '') for field in ('family', 'seed', 'noise', 'arm'))


def compare(first, second):
    a, b = rows(first), rows(second)
    by_key = {key(row): row for row in b}
    assert len(by_key) == len(b), second
    assert len({key(row) for row in a}) == len(a), first
    assert set(a[0]) == set(b[0]), (first, second)
    fields = [field for field in a[0] if field not in TIME_FIELDS]
    differences = []
    for row in a:
        other = by_key.get(key(row))
        if other is None:
            differences.append({'key': key(row), 'field': 'row', 'old': 'present', 'new': 'missing'})
            continue
        for field in fields:
            if row[field] != other[field]:
                differences.append({'key': key(row), 'field': field, 'old': row[field], 'new': other[field]})
    return {'rows_first': len(a), 'rows_second': len(b), 'fields_per_row': len(fields),
            'differences': differences, 'equal': len(a) == len(b) and not differences}


def spread(values):
    return None if not values else {'min': min(values), 'median': statistics.median(values), 'max': max(values)}


def metrics(stem):
    raw = rows(RESULTS / (stem + '.tsv'))
    values = rows(RESULTS / (stem + '-metrics.tsv'))
    by_key = {key(row): row for row in values}
    assert len(by_key) == len(values) == len(raw), stem
    for row in raw:
        item = by_key[key(row)]
        assert row['expression'] == item['expression'], (stem, key(row))
        assert int(item['complexity']) > 0 or item['expression'] == 'none', (stem, key(row))
        assert int(item['fitted_parameters']) >= -1, (stem, key(row))
    result = {}
    for arm in sorted({row['arm'] for row in values}):
        selected = [row for row in values if row['arm'] == arm]
        parameters = [int(row['fitted_parameters']) for row in selected]
        result[arm] = {'draws': len(selected), 'complexity': spread([int(row['complexity']) for row in selected]),
                       'known_fitted_parameters': spread([value for value in parameters if value >= 0]),
                       'unknown_parameter_count': sum(value == -1 for value in parameters)}
    return result


def summarize(values):
    result = {}
    for arm in sorted({row['arm'] for row in values}):
        selected = [row for row in values if row['arm'] == arm]
        error = [max(float(row['interpolation_nmse']), float(row['extrapolation_nmse'])) for row in selected]
        item = {'draws': len(selected), 'selected_1e3': sum(value <= 1e-3 for value in error),
                'selected_1e8': sum(value <= 1e-8 for value in error),
                'oracle_1e3': sum(float(row['oracle_nmse']) <= 1e-3 for row in selected),
                'nonfinite': sum(not math.isfinite(value) for value in error)}
        for field in ('fit_nodes', 'preprocessing_nodes', 'recorded_nodes', 'local_fits', 'distance_pairs'):
            if field in selected[0]:
                item[field] = sum(int(row[field]) for row in selected)
        if 'milliseconds' in selected[0]:
            item['total_seconds'] = sum(float(row['milliseconds']) for row in selected) / 1000
            item['median_milliseconds'] = statistics.median(float(row['milliseconds']) for row in selected)
        result[arm] = item
    return result


def main():
    provenance = json.loads((ROOT / 'original-provenance.json').read_text())
    original_hashes = {name: hashlib.sha256((ROOT.parent / name).read_bytes()).hexdigest()
                       for name in provenance['original_files']}
    assert original_hashes == provenance['original_files'], 'original evidence was modified'
    frozen, complexity = {}, {}
    for _, _, original, panel in FROZEN:
        stem = 'frozen-' + panel
        frozen[panel] = compare(ORIGINAL / original, RESULTS / (stem + '.tsv'))
        assert frozen[panel]['equal'], ('frozen replay differs', panel)
        complexity[stem] = metrics(stem)
    original_repeats = {}
    for panel, original in [('projection-confirmation', 'projection-confirmation-run2.tsv'),
                            ('projection-references', 'projection-strong-references-run2.tsv')]:
        original_repeats[panel] = compare(ORIGINAL / original, RESULTS / ('frozen-' + panel + '.tsv'))
        assert original_repeats[panel]['equal'], ('original repeated evidence differs', panel)
    corrected = {}
    for panel, original in [('confirmation', 'projection-confirmation-run1.tsv'),
                            ('references', 'projection-strong-references.tsv')]:
        stem = 'corrected-projection-' + panel
        values = rows(RESULTS / (stem + '-run1.tsv'))
        corrected[panel] = {
            'original_comparison': compare(ORIGINAL / original, RESULTS / (stem + '-run1.tsv')),
            'corrected_replay': compare(RESULTS / (stem + '-run1.tsv'), RESULTS / (stem + '-run2.tsv')),
            'metrics_replay': compare(RESULTS / (stem + '-run1-metrics.tsv'), RESULTS / (stem + '-run2-metrics.tsv')),
            'clean_signals': summarize([row for row in values if int(row['family']) >= 10 and row['noise'] == '0']),
            'noisy_signals': summarize([row for row in values if int(row['family']) >= 10 and row['noise'] == '1']),
            'all_rows': summarize(values),
        }
        for run in (1, 2):
            complexity[stem + '-run' + str(run)] = metrics(stem + '-run' + str(run))
    result = {'original_files_preserved': len(original_hashes), 'frozen_replays': frozen,
              'frozen_original_repeats': original_repeats,
              'selected_model_metrics': complexity, 'corrected': corrected,
              'supplement_sha256': {path.name: hashlib.sha256(path.read_bytes()).hexdigest()
                                    for path in sorted(RESULTS.glob('*.tsv'))}}
    print(json.dumps(result, indent=2, allow_nan=False))


if __name__ == '__main__':
    main()
