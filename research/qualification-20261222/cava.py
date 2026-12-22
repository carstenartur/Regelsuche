"""Use the upstream evaluator from the current working directory."""
import argparse
import sys
import traceback

sys.path.insert(0, 'experiment')
import evaluate_model
import adapter

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("noise", type=float)
parser.add_argument("files", nargs="+")
parser.add_argument("--distance", action="store_true")
parser.add_argument("--seed", type=int, default=20261222)
args = parser.parse_args()
failed = []
for path in args.files:
    try:
        evaluate_model.evaluate_model(
            dataset=path, results_path=('radial-' if args.distance else 'results-') + str(args.noise),
            random_state=args.seed, est_name='RegelsucheDistance' if args.distance else 'RegelsucheSparse',
            est=adapter.Candidate(distance=args.distance), model=adapter.model, algorithm=adapter,
            target_noise=args.noise, max_train_samples=256, scale_x=False, scale_y=False)
    except Exception:
        failed.append(path)
        traceback.print_exc()
if failed:
    raise SystemExit(f"Failed on {failed}")
