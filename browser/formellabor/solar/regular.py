"""Sensitivity only: linearly interpolate current at 1,001 equally spaced voltages."""
import struct
import sys
import numpy as np

with open(sys.argv[1], 'rb') as src, open('curves.bin', 'wb') as out:
    while h := src.read(2):
        name = src.read(int.from_bytes(h, 'big'))
        n = int.from_bytes(src.read(4), 'big')
        v, i = np.frombuffer(src.read(n*16), '>f8').reshape(2, n)
        x = np.linspace(v[0], v[-1], 1001)
        out.write(h + name + struct.pack('>i', len(x)))
        out.write(np.asarray([x, np.interp(x, v, i)], dtype='>f8').tobytes())
