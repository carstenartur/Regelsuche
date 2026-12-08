"""Run the pinned upstream evaluator on its two published fixtures, without target tuning."""
import json
import sys
from pathlib import Path

from evaluate_model import evaluate_model
from methods.regelsuche import regressor


def main():
    directory = Path(sys.argv[1]).resolve()
    directory.mkdir(parents=True, exist_ok=True)
    for dataset in ("192_vineyard_small", "strogatz_shearflow1"):
        output = evaluate_model(
            dataset=f"test/{dataset}.tsv.gz",
            results_path=str(directory),
            random_state=42,
            est_name="regelsuche",
            est=regressor.RegelsucheRegressor(),
            algorithm=regressor,
            model=regressor.model,
            fit_time_limit=45,
            **regressor.eval_kwargs,
        )
        result = json.loads(Path(output).read_text())
        print(dataset, result["symbolic_model"], result["r2_test"], result["time_time"])


if __name__ == "__main__":
    main()
