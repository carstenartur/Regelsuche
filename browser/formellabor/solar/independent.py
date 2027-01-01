"""Convert the two untouched Mendeley releases into the Replay input format."""
import hashlib
import io
import struct
import sys
import zipfile
from pathlib import Path

import numpy as np
import openpyxl


def archive(name, digest):
    data = Path(name).read_bytes()
    if hashlib.sha256(data).hexdigest() != digest:
        raise ValueError(name)
    return zipfile.ZipFile(io.BytesIO(data))


def write(out, name, pairs):
    v, i = np.asarray(pairs, dtype=float).T
    if not np.isfinite(v + i).all():
        raise ValueError(name)
    grid, inverse, count = np.unique(v, return_inverse=True, return_counts=True)
    current = np.bincount(inverse, i) / count
    values = np.array([grid, current], dtype='>f8')[:, grid >= 0]
    if values.shape[1] < 10 or np.max(values[0] * values[1]) <= 0:
        raise ValueError(name)
    out.write(struct.pack('>H', len(name)) + name.encode('ascii'))
    out.write(struct.pack('>i', values.shape[1]))
    out.write(values.tobytes())


with open('curves.bin', 'wb') as out:
    with archive(sys.argv[1], 'b37fc316876b2add7381b4d3db7005642cfce0dc5f5867ef045b480bcbfbf79e') as outer:
        inner, = [f for f in outer.namelist() if f.endswith('Module_IV.zip')]
        with zipfile.ZipFile(io.BytesIO(outer.read(inner))) as z:
            for f in sorted(z.namelist()):
                if f.endswith('.csv'):
                    write(out, 'lab/' + f[:-4], np.loadtxt(z.open(f), delimiter=',', skiprows=1, usecols=(0, 1)))
    with archive(sys.argv[2], '0b59f1f585594742fff8a7d51f32eb419d3c06bfd35f5f24859c4ae4017e6aad') as z:
        for f in sorted(z.namelist()):
            if f.endswith('.xlsx'):
                book = openpyxl.load_workbook(io.BytesIO(z.read(f)), read_only=True, data_only=True)
                rows = list(book.active.values)
                assert rows[14][:2] == ('V (V)', 'I (A)')
                write(out, 'monoPoly/' + Path(f).stem.split()[0], [r[:2] for r in rows[15:]])
                book.close()
