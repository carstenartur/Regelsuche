"""Score exported Java models with the organizer's Silverbox loader and RMSE."""
import argparse
import csv
import hashlib
import json
import math
from pathlib import Path

import nonlinear_benchmarks
from nonlinear_benchmarks.error_metrics import RMSE

from replay import free_simulation


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path, help="TSV produced by SilverboxStudyTest")
    parser.add_argument("--cache", type=Path, help="directory containing the Silverbox download cache")
    args = parser.parse_args()
    _, mat = nonlinear_benchmarks.Silverbox(data_file_locations=True, dir_placement=args.cache)
    if hashlib.sha256(Path(mat).read_bytes()).hexdigest() != "5c7413a52255af0cb4e2f93fb6903beb92b08965ba1e6ad0a6ffedfed8477ed4":
        raise ValueError("unexpected SNLS80mV.mat checksum")
    train, tests = nonlinear_benchmarks.Silverbox(dir_placement=args.cache)
    if len(train) != 65062 or tuple(map(len, tests)) != (21688, 40475, 32000):
        raise ValueError("unexpected training or test partition sizes")
    score_columns = ("multisine_mV", "arrow_full_mV", "arrow_no_extrap_mV")
    archived = Path(__file__).with_name("official.tsv")
    with archived.open(encoding="utf-8") as source:
        reference = {row["profile"]: row for row in csv.DictReader(source, delimiter="\t")}
    seen = set()
    with args.report.open(encoding="utf-8") as source:
        for model in csv.DictReader(source, delimiter="\t"):
            profile = model["profile"]
            if profile not in reference or profile in seen:
                raise ValueError(f"unexpected model profile {profile}")
            seen.add(profile)
            shape = tuple(int(model[key]) for key in ("outputLags", "inputLag", "degree"))
            shape += (model["implicit"] == "true",)
            coefficients = json.loads(model["coefficients_V"])
            scores = []
            for series, column in zip(tests, score_columns, strict=True):
                warm = series.state_initialization_window_length
                if warm != 50:
                    raise ValueError("changed initialization protocol")
                predicted = free_simulation(coefficients, shape, series.u, series.y[:warm])
                score = 1000 * RMSE(series.y[warm:], predicted[warm:])
                for expected in (model[column], reference[profile][column]):
                    if not math.isclose(score, float(expected), abs_tol=1e-7, rel_tol=0):
                        raise ValueError(f"{profile} {column}: {score} vs {expected}")
                scores.append(score)
            print(profile, "[" + "; ".join(f"{score:.3f}" for score in scores) + "] mV")
            print("  full precision", *(f"{score:.15g}" for score in scores))
    if seen != reference.keys():
        raise ValueError("missing model profile")


if __name__ == "__main__":
    main()
