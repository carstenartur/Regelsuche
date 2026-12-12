"""Extract only the hash-pinned official Silverbox training interval for Java."""

import argparse
import hashlib
import json
from pathlib import Path

import numpy as np
from scipy.io import loadmat


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mat", type=Path)
    parser.add_argument("binary", type=Path)
    args = parser.parse_args()
    source_hash = hashlib.sha256(args.mat.read_bytes()).hexdigest()
    if source_hash != "5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4":
        parser.error("unexpected SHA-256 for SNLS80mV.mat")
    data = loadmat(args.mat, variable_names=["V1", "V2"])
    for channel in ("V1", "V2"):
        if data[channel].size != 131072:
            parser.error("unexpected source channel dimensions")
    start, stop = 40650, 105712
    training = np.column_stack([data[key].ravel()[start:stop] for key in ("V1", "V2")])
    if training.shape != (65062, 2) or not np.isfinite(training).all():
        parser.error("unexpected or nonfinite training partition")
    payload = training.astype(">f8").tobytes()
    args.binary.parent.mkdir(parents=True, exist_ok=True)
    args.binary.write_bytes(payload)
    manifest = {
        "source_sha256": source_hash,
        "training_indices": [start, stop],
        "training_rows": len(training),
        "columns": ["V1", "V2"],
        "dtype": ">f8",
        "training_sha256": hashlib.sha256(payload).hexdigest(),
        "official_test_rows_exported": 0,
    }
    args.binary.with_suffix(".json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(manifest, indent=2))


if __name__ == "__main__":
    main()
