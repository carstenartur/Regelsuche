#!/usr/bin/env python3
"""Prepare anonymous training and held-out LLM-SRBench matrices for the Java benchmark."""
import argparse
import hashlib
import re
import struct
from pathlib import Path

import numpy as np
import pyarrow.parquet as pq


# Public pkuHaowei/llm-srbench revision f4101e201952bb35cab8332b6dcf337b6df02aa8.
SHARDS = {
    "lsr_synth_bio_pop_growth/train-00000-of-00001.parquet": "94e1d9a332e60d195cbf17b15b46d734595b6a1701baf866c0532070457bc6e8",
    "lsr_synth_chem_react/train-00000-of-00001.parquet": "c501a4e256652f27dcc5f9f89b3a14046cbe13a9d7c91f1da17501868ee3a79d",
    "lsr_synth_matsci/train-00000-of-00001.parquet": "8fed1baa370bac1f1f01d2175e1a79e9a41f99d5a7ba91a6c99e0ae8288d2f05",
    "lsr_synth_phys_osc/train-00000-of-00001.parquet": "bd2ef725293f4383e6c487d37c633368f22c3e9fec32ee80b84091700eba8cc4",
    "lsr_transform/train-00000-of-00002.parquet": "c61a7f06d160907f6cc71e31aee8d4bc87b8dbf2c5cff9cff0604ab38de1813b",
    "lsr_transform/train-00001-of-00002.parquet": "d9b50f8a6d7ff65d7faffdbe6e30c66b614a7c5ad6053a95fab7dfd5167963f8",
}
TASK_IDS_SHA = "8cb478cd7a26cf6de6bd61eeca500d1ba3e0cd9d0675145798bbeee5f4c599b7"


def checked_shards(directory):
    for name, expected in SHARDS.items():
        file = directory / name
        if not file.exists():
            file = directory / name.replace("/", "_")
        with file.open("rb") as stream:
            digest = hashlib.file_digest(stream, "sha256").hexdigest()
        if digest != expected:
            raise ValueError(f"SHA-256 mismatch for {file}")
        yield file


def as_matrix(scalar):
    rows = scalar.values
    widths = np.diff(rows.offsets.to_numpy())
    if not len(widths) or widths[0] == 0 or not np.all(widths == widths[0]):
        raise ValueError("ragged or empty matrix")
    return rows.flatten().to_numpy().reshape(len(widths), int(widths[0]))


def write_matrix(target, x, y):
    if len(x) != len(y) or y.shape[1] != 1:
        raise ValueError("a scalar target is required for each row")
    tmp = target.with_suffix(".tmp")
    with tmp.open("wb") as stream:
        stream.write(struct.pack(">II", len(x), x.shape[1]))
        np.column_stack((x, y)).astype(">f8").tofile(stream)
    tmp.replace(target)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--data-dir", type=Path, required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--seed", type=int, default=41871, help="fixed training-subsample seed")
    args = parser.parse_args()
    files = list(checked_shards(args.data_dir))
    for split in ("train", "id", "ood"):
        (args.out / split).mkdir(parents=True, exist_ok=True)
    manifest = {}
    for file in files:
        partition = pq.ParquetFile(file)
        prefixes = ["train", "test"]
        if "ood_input" in partition.schema_arrow.names:
            prefixes.append("ood")
        # Column projection keeps reference expressions and semantic labels outside the fixture.
        columns = ["instance_id", "subset"] + [f"{p}_{c}" for p in prefixes for c in ("input", "output")]
        for batch in partition.iter_batches(batch_size=1, columns=columns):
            task = batch.column("instance_id")[0].as_py()
            subset = batch.column("subset")[0].as_py()
            if not re.fullmatch(r"[A-Za-z0-9_][A-Za-z0-9._-]*", task) or task in manifest:
                raise ValueError(f"invalid or duplicate task {task!r}")
            manifest[task] = (subset, "ood" in prefixes)
            for prefix in prefixes:
                x = as_matrix(batch.column(prefix + "_input")[0])
                y = as_matrix(batch.column(prefix + "_output")[0])
                if prefix == "train":
                    indices = np.random.default_rng(args.seed).permutation(len(x))[:1024]
                    x, y = x[indices], y[indices]
                split = "id" if prefix == "test" else prefix
                write_matrix(args.out / split / (task + ".bin"), x, y)
    ids = sorted(manifest)
    fingerprint = hashlib.sha256(("\n".join(ids) + "\n").encode()).hexdigest()
    if len(ids) != 240 or fingerprint != TASK_IDS_SHA:
        raise ValueError("unexpected released task IDs")
    tmp = args.out / "manifest.tmp"
    with tmp.open("w", encoding="utf-8") as stream:
        stream.write("task\tsubset\tood\n")
        for task in ids:
            subset, ood = manifest[task]
            stream.write(f"{task}\t{subset}\t{int(ood)}\n")
    tmp.replace(args.out / "manifest.tsv")
    print(f"Prepared {len(ids)} tasks in {args.out}")


if __name__ == "__main__":
    main()
