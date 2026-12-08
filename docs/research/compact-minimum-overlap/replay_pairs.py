"""Rebuild a pair refinement with exact signed integer arithmetic and score every lag."""
import argparse
import hashlib
from pathlib import Path

from replay_witness import load_witness, report_maximum


def refine(heights, denominator, scale, coefficients):
    result = heights.copy()
    count = len(result) // 2
    if not 0 < len(coefficients) <= count or scale <= 0 or any(abs(c) > scale for c in coefficients):
        raise ValueError('invalid band count, scale or coefficient')
    begin = 0
    for band, coefficient in enumerate(coefficients, start=1):
        end = count * band // len(coefficients)
        for left in range(2 * begin, 2 * end, 2):
            a, b = int(heights[left]), int(heights[left + 1])
            room = min(a, b, denominator - a, denominator - b)
            delta = room * abs(coefficient) // scale
            if coefficient < 0:
                delta = -delta
            result[left], result[left + 1] = a + delta, b - delta
        begin = end
    return result


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('witness', type=Path)
    cli.add_argument('scale', type=int)
    cli.add_argument('coefficients', type=Path)
    cli.add_argument('--write-heights', type=Path)
    args = cli.parse_args()
    q, d = load_witness(args.witness)
    weights = [int(value) for value in args.coefficients.read_text().split(',')]
    result = refine(q, d, args.scale, weights)
    print('sha256', hashlib.sha256(result.tobytes()).hexdigest())
    if args.write_heights:
        with args.write_heights.open('xb') as output:
            result.tofile(output)
    report_maximum(result, d)
