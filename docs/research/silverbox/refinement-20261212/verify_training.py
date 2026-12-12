"""Independently replay frozen models on the exported Silverbox training rows only."""

import argparse
import ast
import csv
import hashlib
import json
import math
from pathlib import Path

import numpy as np


def simulate(row, coefficients, inputs, outputs):
    nout, nin, degree = (int(row[key]) for key in ('output_lags', 'input_lag', 'degree'))
    implicit = row['implicit'] == 'true'
    values = list(outputs[:50])
    for index in range(50, len(inputs)):
        terms = [coefficients[0]]
        terms.extend(coefficients[1 + lag] * inputs[index - lag] for lag in range(nin + 1))
        offset = 2 + nin
        for lag in range(1, nout + 1):
            value = values[index - lag]
            for power in range(1, degree + 1):
                terms.append(coefficients[offset] * value ** power)
                offset += 1
        right = math.fsum(terms)
        gamma = coefficients[-1] if implicit else 0
        # Closed-form monotone cubic inverse; Java uses iterative Newton updates.
        value = (2 * math.sinh(math.asinh(1.5 * right * math.sqrt(3 * gamma)) / 3)
                 / math.sqrt(3 * gamma)) if gamma else right
        values.append(value)
    return np.asarray(values)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('training', type=Path)
    parser.add_argument('models', type=Path)
    args = parser.parse_args()
    payload = args.training.read_bytes()
    if hashlib.sha256(payload).hexdigest() != 'ce8406d138c0ae825cf2c3b0e0450698f90cf248aef0fa4044b2160c21d8ed3f':
        parser.error('unexpected training-only binary')
    data = np.frombuffer(payload, dtype='>f8').reshape((65062, 2))
    rows = list(csv.DictReader(args.models.open(encoding='utf-8'), delimiter='\t'))
    errors = []
    for row in rows:
        for model_field, data_range, reported in (
            ('fitting_seed', (0, 48000), 'fitting_initial_mV'),
            ('fitting_refined', (0, 48000), 'fitting_final_mV'),
            ('fitting_seed', (48000, 65062), 'baseline_validation_mV'),
            ('fitting_refined', (48000, 65062), 'refined_validation_mV'),
            ('refitting_seed', (0, 65062), 'refitting_initial_mV'),
            ('final_model', (0, 65062), 'refitting_final_mV'),
        ):
            if row[reported] == 'NA':
                continue
            first, last = data_range
            inputs, outputs = data[first:last, 0], data[first:last, 1]
            predicted = simulate(row, ast.literal_eval(row[model_field]), inputs, outputs)
            delta = predicted[50:] - outputs[50:]
            rmse = math.sqrt(math.fsum(float(value) ** 2 for value in delta) / len(delta)) * 1000
            difference = abs(rmse - float(row[reported]))
            if difference > 1e-7:
                raise AssertionError((row['profile'], reported, rmse, row[reported], difference))
            errors.append({'profile': row['profile'], 'field': reported,
                           'independent_mV': rmse, 'absolute_difference_mV': difference})
        chosen = float(row['refined_validation_mV']) < float(row['baseline_validation_mV'])
        if chosen != (row['refinement_selected'] == 'true'):
            raise AssertionError('validation arm mismatch')
        for prefix, count in (('fitting', 48000 - 50), ('refitting', 65062 - 50)):
            expected = count * (int(row[f'{prefix}_evaluations'])
                                 + int(row[f'{prefix}_sensitivities']) * int(row['coefficients']))
            if int(row[f'{prefix}_work']) != expected:
                raise AssertionError('work count mismatch')
    print(json.dumps({'training_only': True, 'profiles': len(rows), 'replayed_errors': errors,
                      'maximum_error_difference_mV': max(value['absolute_difference_mV'] for value in errors)}, indent=2))


if __name__ == '__main__':
    main()
