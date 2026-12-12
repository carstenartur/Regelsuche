"""Exercise the pinned upstream worker runner with a real Java SDK fit.

This is a worker transport/estimator smoke, not an srbf judge evaluation.
It does not install srbf, download datasets or contact an external service.
"""

import argparse
import hashlib
import json
import os
import signal
import socket
import subprocess
import sys
import tempfile
from pathlib import Path

import numpy as np
import sympy as sp


def verify(runner):
    folder = Path(__file__).resolve().parent
    pin = json.loads((folder / "upstream.json").read_text(encoding="utf-8"))
    runner = Path(runner).resolve()
    if hashlib.sha256(runner.read_bytes()).hexdigest() != pin["runner_sha256"]:
        raise ValueError("The upstream worker runner does not match the recorded revision")
    options = {"profile": "joint", "selection": "parsimonious", "max_time": 15}
    x = np.linspace(-2., 2., 32)
    request = {"type": "fit", "id": 1, "x": x.reshape(-1, 1).tolist(),
               "y": (2*x+3).tolist(), "x_val": [[-3.25], [4.5]],
               "variables": ["position"], "meta": {"catalog": "synthetic-affine-control"}}
    with socket.socket() as listener, tempfile.TemporaryFile() as logs:
        listener.bind(("127.0.0.1", 0))
        listener.listen(1)
        listener.settimeout(30)
        process = subprocess.Popen([sys.executable, str(runner), "--connect",
                                    "127.0.0.1:" + str(listener.getsockname()[1]), str(folder / "worker.py")],
                                   stdout=logs, stderr=logs, start_new_session=True)
        try:
            connection, _ = listener.accept()
            with connection:
                connection.settimeout(30)
                with connection.makefile("r", encoding="utf-8") as reader, \
                        connection.makefile("w", encoding="utf-8") as writer:
                    def exchange(message):
                        writer.write(json.dumps(message, allow_nan=False) + "\n")
                        writer.flush()
                        line = reader.readline()
                        if not line:
                            raise AssertionError("Upstream worker closed without its protocol reply")
                        return json.loads(line)

                    ready = exchange({"type": "init", "options": options})
                    if ready.get("type") != "ready":
                        raise AssertionError("Worker initialization failed: " + str(ready))
                    result = exchange(request)
                    if result.get("error") or not result.get("expression"):
                        raise AssertionError("SDK affine control failed: " + str(result))
                    symbol = sp.Symbol("position")
                    formula = sp.sympify(result["expression"], locals={"position": symbol})
                    predictions = np.asarray(sp.lambdify(symbol, formula, "numpy")(np.array([-3.25, 4.5])))
                    np.testing.assert_allclose(predictions, [-3.5, 12.], rtol=0., atol=1e-8)
                    # A failed problem must be recorded, then the same process
                    # must fit a fresh problem rather than reuse stale output.
                    failed = exchange(dict(request, id=2, x=request["x"][:7], y=request["y"][:7]))
                    if not failed.get("error") or failed.get("expression") is not None:
                        raise AssertionError("The worker concealed an invalid training matrix")
                    replay = exchange(dict(request, id=3, x_val=[[1e100]],
                                           meta={"catalog": "unrelated", "eq_id": "unused"}))
                    if (replay.get("error") or replay["expression"] != result["expression"]
                            or replay.get("candidates") != result.get("candidates")
                            or replay.get("candidate_extras") != result.get("candidate_extras")):
                        raise AssertionError("Holdout inputs/metadata affected training, or recovery failed")
                    candidates = result.get("candidates")
                    originals = result.get("candidate_extras", {}).get("expression_before_judge_spelling")
                    rank = result["extra"]["sdk_selected_rank"]
                    if (not candidates or len(candidates) != result["extra"]["sdk_candidate_count"]
                            or not isinstance(originals, list) or len(originals) != len(candidates)
                            or any(not isinstance(source, str) or not source for source in originals)
                            or candidates[rank - 1] != result["expression"]
                            or result.get("candidate_extras", {}).get("sdk_rank") != list(range(1, len(candidates)+1))
                            or result.get("candidates_dropped") != 0):
                        raise AssertionError("Incomplete or inconsistent final candidate export")
                    if exchange({"type": "close"}).get("type") != "closed":
                        raise AssertionError("Worker did not close cleanly")
            if process.wait(timeout=10) != 0:
                raise AssertionError("Upstream worker runner failed on exit")
        finally:
            if process.poll() is None:
                os.killpg(process.pid, signal.SIGTERM)
                try:
                    process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    os.killpg(process.pid, signal.SIGKILL)
                    process.wait(timeout=5)
    return {"status": "passed", "scope": "upstream wire protocol and real Java SDK; judge not run",
            "upstream_commit": pin["commit"], "runner_sha256": pin["runner_sha256"],
            "worker_info": ready["info"], "expression": result["expression"],
            "external_predictions": predictions.tolist(), "successful_fits": 2,
            "failed_input_control": True, "holdout_metadata_isolation": True,
            "candidate_export": "complete_final_ranking", "exported_candidates": len(candidates),
            "source_expressions_retained": True,
            "selected_rank": rank, "fit_seconds": result["fit_time"]}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--runner", required=True, type=Path)
    args = parser.parse_args()
    print(json.dumps(verify(args.runner), indent=2))
