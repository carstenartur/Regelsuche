#!/usr/bin/env python3
"""Read retained TSVs; never generate data, fit, choose formulas, or omit bad rows."""
import csv
import hashlib
import json
import math
from pathlib import Path
import statistics


ROOT = Path(__file__).resolve().parent


def rows(name):
    with (ROOT / 'results' / name).open(encoding='utf-8', newline='') as stream:
        return list(csv.DictReader(stream, delimiter='\t'))


def worst(row):
    return max(float(row['interpolation_nmse']), float(row['extrapolation_nmse']))


def summarize(values):
    result = {}
    for arm in sorted({row['arm'] for row in values}):
        selected = [row for row in values if row['arm'] == arm]
        item = {'draws': len(selected), 'selected_1e3': sum(worst(row) <= 1e-3 for row in selected),
                'selected_1e8': sum(worst(row) <= 1e-8 for row in selected),
                'oracle_1e3': sum(float(row['oracle_nmse']) <= 1e-3 for row in selected),
                'nonfinite': sum(not math.isfinite(worst(row)) for row in selected)}
        for field in ('fit_nodes', 'preprocessing_nodes', 'nodes', 'recorded_nodes', 'local_fits', 'distance_pairs'):
            if selected and field in selected[0]:
                item[field] = sum(int(row[field]) for row in selected)
        if selected and 'milliseconds' in selected[0]:
            times = [float(row['milliseconds']) for row in selected]
            item['total_seconds'] = sum(times) / 1000
            item['median_milliseconds'] = statistics.median(times)
        result[arm] = item
    return result


def replay(first, second, excluded):
    a, b = rows(first), rows(second)
    keys = [key for key in a[0] if key not in excluded]
    differences = [(index, key) for index in range(min(len(a), len(b))) for key in keys if a[index][key] != b[index][key]]
    return {'rows_first': len(a), 'rows_second': len(b), 'fields_per_row': len(keys),
            'differences': differences, 'equal': len(a) == len(b) and not differences}


def main():
    development = rows('projection-development-v1.tsv')
    confirmation = rows('projection-confirmation-run1.tsv')
    references = rows('projection-strong-references.tsv')
    result = {
        'provider_source_commit': 'd380af6',
        'development_signals': summarize([row for row in development if int(row['family']) < 6]),
        'boundaries': summarize(rows('projection-boundaries.tsv')),
        'balanced_development': summarize(rows('balanced-development-v1.tsv')),
        'balanced_historical': summarize(rows('balanced-historical.tsv')),
        'confirmation_clean_signals': summarize([row for row in confirmation if int(row['family']) >= 10 and row['noise'] == '0']),
        'confirmation_noisy_signals': summarize([row for row in confirmation if int(row['family']) >= 10 and row['noise'] == '1']),
        'confirmation_noise_controls': summarize([row for row in confirmation if row['family'] == '7']),
        'confirmation_affine_controls': summarize([row for row in confirmation if row['family'] == '6']),
        'confirmation_irrelevant_columns': summarize([row for row in confirmation if row['family'] == '8']),
        'strong_references_clean': summarize([row for row in references if row['noise'] == '0']),
        'strong_references_noisy': summarize([row for row in references if row['noise'] == '1']),
        'strong_references_all': summarize(references),
        'confirmation_replay': replay('projection-confirmation-run1.tsv', 'projection-confirmation-run2.tsv', {'milliseconds'}),
        'strong_reference_replay': replay('projection-strong-references.tsv', 'projection-strong-references-run2.tsv', {'milliseconds'}),
        'sha256': {path.name: hashlib.sha256(path.read_bytes()).hexdigest() for path in sorted((ROOT / 'results').glob('*.tsv'))},
    }
    print(json.dumps(result, indent=2, allow_nan=False))


if __name__ == '__main__':
    main()
