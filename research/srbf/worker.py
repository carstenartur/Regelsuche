"""srbf worker over the existing Regelsuche Java SDK estimator bridge.

No target expression, validation target or problem identifier enters the solver.
The optional EquationFitCli export exposes every model in its final ranking,
with the original selected equation and rank preserved.
"""

import ast
import hashlib
import keyword
import math
import re
import subprocess
import time
from pathlib import Path

import pandas as pd
import regelsuche_srbench_regressor as bridge


def _judge_expression(expression):
    """Spell sign with the standard judge's operators, preserving signed zero.

    ceil(min(max(t, -0.0), 1.0)) is 1 for t > 0 and a signed zero otherwise;
    floor(max(min(t, 0.0), -1.0)) is -1 for t < 0 and a signed zero otherwise.
    Their sum equals Math.signum(t), including +/-0, infinities and NaN.
    Only sign calls are replaced; the other source bytes and constants stay put.
    """
    if not re.search(r"\bsign\s*\(", expression):
        return expression

    def calls(node):
        if isinstance(node, ast.Call) and isinstance(node.func, ast.Name) and node.func.id == "sign":
            yield node
        else:
            for child in ast.iter_child_nodes(node):
                yield from calls(child)

    original = expression.encode("utf-8")
    lines = original.splitlines(keepends=True)
    offsets = [sum(map(len, lines[:i])) for i in range(len(lines))]
    changes = []
    for node in calls(ast.parse(expression, mode="eval")):
        if len(node.args) != 1 or node.keywords:
            raise ValueError("sign requires exactly one argument")
        argument = _judge_expression(ast.get_source_segment(expression, node.args[0]))
        replacement = (f"(ceil(min(max(({argument}),(-0.0)),1.0))"
                       f"+floor(max(min(({argument}),0.0),(-1.0))))")
        changes.append((offsets[node.lineno - 1] + node.col_offset,
                        offsets[node.end_lineno - 1] + node.end_col_offset,
                        replacement.encode("utf-8")))
    for start, end, replacement in sorted(changes, reverse=True):
        original = original[:start] + replacement + original[end:]
    return original.decode("utf-8")


def _configuration(options):
    unknown = set(options) - {"profile", "selection", "max_time", "provider", "provider_config", "search_time"}
    if unknown:
        raise ValueError("Unknown worker options: " + ", ".join(sorted(unknown)))
    config = {"profile": options.get("profile", "joint"),
              "selection": options.get("selection", "parsimonious"),
              "max_time": options.get("max_time", 45), "provider": options.get("provider", "none"),
              "provider_config": options.get("provider_config")}
    if config["profile"] not in bridge.PROFILES:
        raise ValueError("Unknown Regelsuche profile")
    if config["selection"] not in bridge.SELECTIONS:
        raise ValueError("Unknown Regelsuche selection")
    bridge._provider_request(config["provider"], config["provider_config"])
    limit = config["max_time"]
    if isinstance(limit, bool) or not isinstance(limit, (int, float)) or not math.isfinite(limit) or limit <= 0:
        raise ValueError("max_time must be a positive finite number of seconds")
    if "search_time" in options:
        search = options["search_time"]
        if (isinstance(search, bool) or not isinstance(search, (int, float)) or not math.isfinite(search)
                or not 0 <= search <= 3600 or search >= limit):
            raise ValueError("search_time must be finite, 0 to 3600 seconds, and less than max_time")
        config["search_time"] = search
    return config


def load(options):
    """Check data-independent runtime requirements once per worker process."""
    config = _configuration(options)
    run = subprocess.run(["java", "-version"], capture_output=True, text=True,
                         timeout=10, check=True)
    version = (run.stderr + run.stdout).strip()
    major = re.search(r'version\s+"(\d+)', version)
    if major is None or int(major.group(1)) < 25:
        raise RuntimeError("Regelsuche requires Java 25 or newer on PATH")
    return {"configuration": config, "java_version": version.splitlines()[0]}


def info(state):
    """The upstream runner records the worker hash and Python package versions."""
    return {"method": "Regelsuche", "configuration": dict(state["configuration"]),
            "java_version": state["java_version"],
            "estimator_sha256": hashlib.sha256(Path(bridge.__file__).read_bytes()).hexdigest(),
            "candidate_export": _export_kind(state["configuration"]),
            "judge_spelling": "sign_ieee_clip_round_v1",
            "solver": "de.regelsuche.sdk.discovery.cli.EquationFitCli"}


def _export_kind(config):
    return "complete_final_pool" if config["selection"] in bridge.CV_SELECTIONS else "complete_final_ranking"


def fit(x, y, *, x_val, variables, meta, options, state):
    """Fit support data only; the upstream judge evaluates the returned equation."""
    started = time.monotonic()
    config = _configuration(options)
    if state is None or config != state["configuration"]:
        raise ValueError("Worker configuration differs from its initialized state")
    # Catalog variable names are plain identifiers. Reject ambiguous constants,
    # functions and duplicate names instead of constructing Symbol(...) text,
    # which is not part of the upstream judge's expression vocabulary.
    reserved = {"E", "I", "pi", "e", "sin", "cos", "tan", "log", "exp", "sqrt",
                "tanh", "sinh", "cosh", "asinh", "acosh", "atan", "Abs", "abs", "sign", "cot",
                "ceil", "floor", "min", "max"}
    if (not variables or len(set(variables)) != len(variables)
            or any(not isinstance(name, str) or not name.isidentifier()
                   or keyword.iskeyword(name) or name in reserved for name in variables)):
        raise ValueError("Expected distinct, unambiguous variable identifiers")
    data = pd.DataFrame(x, columns=variables, dtype=float)
    remaining = config["max_time"] - (time.monotonic() - started)
    if remaining <= 0:
        raise TimeoutError("Regelsuche exhausted its fit budget before fitting")
    fitting = dict(config, max_time=remaining)
    if "search_time" in fitting:
        fitting["search_time"] = max(0, fitting["search_time"] - (config["max_time"] - remaining))
    estimator = bridge.RegelsucheRegressor(**fitting, export_candidates=True).fit(data, y)
    expression = _judge_expression(bridge.model(estimator, data))
    originals = bridge.candidates(estimator, data)
    candidates = [_judge_expression(candidate) for candidate in originals]
    elapsed = time.monotonic() - started
    if elapsed > config["max_time"]:
        raise TimeoutError("Regelsuche exceeded its complete worker fit budget")
    # x_val and meta deliberately remain unused: no held-out input influences
    # fitting, and known catalog identities cannot choose solver settings.
    return {"expression": expression, "candidates": candidates,
            "candidate_extras": {"sdk_rank": list(estimator.candidate_symbolic_ranks_),
                                 "pool_index": list(range(1, len(candidates) + 1)),
                                 "source": list(estimator.candidate_sources_),
                                 "expression_before_judge_spelling": originals}, "fit_time": elapsed,
            "extra": {"profile": config["profile"], "selection": config["selection"],
                      "provider": config["provider"], "provider_config": config["provider_config"],
                      "provider_configuration": getattr(estimator, "provider_configuration_", None),
                      "provider_evidence": getattr(estimator, "provider_evidence_", {}),
                      "search_millis": getattr(estimator, "search_millis_", None),
                      "search_termination": getattr(estimator, "search_termination_", None),
                      "sdk_candidate_count": estimator.candidate_count_,
                      "sdk_selected_rank": estimator.rank_, "sdk_family": estimator.family_,
                      "pool_candidate_count": estimator.pool_count_,
                      "selected_pool_index": estimator.selected_pool_index_,
                      "candidate_export": _export_kind(config)}}
