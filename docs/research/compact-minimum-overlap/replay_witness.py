"""Independently score a pinned equal-cell i64le witness (GMP integer product, NumPy digit storage)."""
import argparse
import gzip
import hashlib
import json
from fractions import Fraction
from pathlib import Path

import gmpy2
import numpy as np


def load_witness(path, change_path=None):
    compressed = path.read_bytes()
    known = {
        'b8a792bd6e99e391babcc16a325b04af752eadc42724ebfec8b1c2a230a90358': (2_408_448, 10**18),
        '51a20d6936c29fe4e7dfcf3eefcb71b09aa0abcebbd44934582129f1a13db8a8': (4_816_896, 10**18),
    }
    digest = hashlib.sha256(compressed).hexdigest()
    if digest not in known:
        raise ValueError('unexpected compressed witness')
    n, d = known[digest]
    q = np.frombuffer(gzip.decompress(compressed), dtype='<i8')
    if len(q) != n or q.min() < 0 or q.max() > d or sum(map(int, q)) * 2 != n * d:
        raise ValueError('invalid witness shape, heights or mass')
    if change_path:
        offsets = json.loads(change_path.read_text())
        if len({i for i, change in offsets}) != len(offsets) or sum(change for i, change in offsets) != 0:
            raise ValueError('changes must be mass preserving and have distinct indices')
        q = q.copy()
        for i, change in offsets:
            if type(i) is not int or type(change) is not int or not 0 <= i < n or not 0 <= int(q[i])+change <= d:
                raise ValueError('invalid height update')
            q[i] = int(q[i])+change
    return q, d


def exact_digits(q, d):
    n = len(q)
    words = ((n * d * d).bit_length() + 63) // 64

    def pack(values):
        padded = np.zeros((n, words), dtype='<u8')
        padded[:, 0] = values
        return gmpy2.mpz.from_bytes(padded.tobytes(), byteorder='little')

    product = pack(q[::-1]) * pack(d - q)
    packed = product.to_bytes((2*n - 1)*words*8, byteorder='little')
    return np.frombuffer(packed, dtype='<u8').reshape(-1, words)


def digit_value(row):
    return sum(int(v) << (64*j) for j, v in enumerate(row))


def replay(path, change_path=None, export=None):
    q, d = load_witness(path, change_path)
    if export is not None:
        with export.open('xb') as stream:
            stream.write(q.tobytes())
    report_maximum(q, d)


def report_maximum(q, d):
    n = len(q)
    digits = exact_digits(q, d)
    candidates = np.arange(2*n-1)
    for column in reversed(range(digits.shape[1])):
        values = digits[candidates, column]
        candidates = candidates[values == values.max()]
    lag = int(candidates[0]) - (n-1)
    numerator = digit_value(digits[candidates[0]])
    # Confirm the deciding column by summing original height products in signed-lag order.
    a = q[max(0, -lag):min(n, n-lag)]
    b = q[max(0, lag):min(n, n+lag)]
    if sum(int(x)*(d-int(y)) for x, y in zip(a, b, strict=True)) != numerator:
        raise ArithmeticError('packed and direct peak disagree')
    print('cells', n, 'lags', len(digits), 'attaining shifts', (candidates - (n-1)).tolist())
    print('integer overlap', numerator)
    print('certified fraction', Fraction(2*numerator, n*d*d))


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("source", type=Path)
    cli.add_argument("changes", type=Path, nargs="?")
    cli.add_argument("--write-heights", type=Path, help="new file for uncompressed i64le heights")
    options = cli.parse_args()
    replay(options.source, options.changes, options.write_heights)
