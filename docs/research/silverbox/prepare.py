"""Convert the recorded Silverbox MAT file to big-endian input/output pairs for Java."""
import argparse
import hashlib
from pathlib import Path

import numpy as np
from scipy.io import loadmat

parser = argparse.ArgumentParser()
parser.add_argument("mat", type=Path)
parser.add_argument("binary", type=Path)
args = parser.parse_args()
if hashlib.sha256(args.mat.read_bytes()).hexdigest() != "5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4":
    parser.error("unexpected SHA-256 for SNLS80mV.mat")
data = loadmat(args.mat)
samples = np.column_stack([data[key].ravel() for key in ("V1", "V2")])
if samples.shape != (131072, 2):
    parser.error("unexpected channel dimensions")
args.binary.write_bytes(samples.astype(">f8").tobytes())
