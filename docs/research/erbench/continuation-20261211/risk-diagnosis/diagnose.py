"""Post-hoc diagnosis of saved ERBench native outputs; no fitting or official scoring.

Input bytes are checked against the recovered archive member inventory and phase
manifests. The restricted AST interpreter only diagnoses arithmetic on saved
coordinates. It never evaluates Python source, uses SymPy, changes a candidate,
or accesses the running isolated audit. An invalid suboperation is a numerical
witness, not a finding about why model selection admitted the expression.
"""
import argparse
import ast
from collections import Counter
import csv
import hashlib
import io
import json
import math
from pathlib import Path
import struct
import sys

import numpy as np


ARMS = ("submitted-joint", "translated")
FUNCTIONS = {k: getattr(np, k) for k in (
    "sin", "cos", "tan", "log", "exp", "sqrt", "tanh", "sinh", "cosh",
    "abs", "sign", "log1p", "expm1")}
FUNCTIONS.update(Abs=np.abs, asinh=np.arcsinh, acosh=np.arccosh,
                 atan=np.arctan, cot=lambda x: 1 / np.tan(x))


def sha(data):
    return hashlib.sha256(data).hexdigest()


def plain(value):
    if isinstance(value, dict):
        return {str(k): plain(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [plain(v) for v in value]
    if isinstance(value, np.ndarray):
        return plain(value.tolist())
    if isinstance(value, np.generic):
        return plain(value.item())
    if isinstance(value, float) and not math.isfinite(value):
        return str(value)
    return value


class Evidence:
    def __init__(self, root):
        self.root = root.resolve()
        raw = (self.root / "MEMBERS.tsv").read_bytes()
        self.members = {r["path"]: r for r in csv.DictReader(
            io.StringIO(raw.decode()), delimiter="\t")}
        self.used = {"MEMBERS.tsv": {"sha256": sha(raw), "bytes": len(raw)}}

    def read(self, rel, expected=None):
        data = (self.root / rel).read_bytes()
        digest = sha(data)
        member = self.members[rel]
        if digest != member["sha256"] or len(data) != int(member["bytes"]):
            raise ValueError("Archive member mismatch: " + rel)
        if expected is not None and digest != expected:
            raise ValueError("Frozen phase binding mismatch: " + rel)
        self.used[rel] = {"sha256": digest, "bytes": len(data)}
        return data

    def json(self, rel, expected=None):
        return json.loads(self.read(rel, expected))

    def table(self, rel, expected=None):
        return list(csv.DictReader(io.StringIO(self.read(rel, expected).decode()), delimiter="\t"))

    def matrix(self, rel, expected):
        data = self.read(rel, expected)
        n, d = struct.unpack(">ii", data[:8])
        if n <= 0 or d <= 0 or len(data) != 8 + 8*n*(d+1):
            raise ValueError("Invalid matrix")
        a = np.frombuffer(data[8:], dtype=">f8").astype(float).reshape(n, d+1)
        if not np.isfinite(a).all():
            raise ValueError("Nonfinite saved observations")
        return a[:, :-1], a[:, -1]

    def vector(self, rel, n, expected=None):
        data = self.read(rel, expected)
        if len(data) != 4 + 8*n or struct.unpack(">i", data[:4])[0] != n:
            raise ValueError("Invalid native/export vector")
        return np.frombuffer(data[4:], dtype=">f8").astype(float)


class Arithmetic:
    """Allow-listed elementwise AST interpreter with first-invalid-operation witnesses."""
    def __init__(self, text, x):
        self.text = text.strip().replace("^", "**")
        self.x = x
        self.tree = ast.parse(self.text, mode="eval").body
        self.events = []
        self.values = {}

    def array(self, value):
        return np.broadcast_to(np.asarray(value, dtype=float), (len(self.x),))

    def source(self, node):
        return ast.get_source_segment(self.text, node)

    def event(self, kind, node, inputs, mask):
        mask = self.array(mask).astype(bool)
        if np.any(mask):
            self.events.append(dict(kind=kind, expression=self.source(node),
                                    inputs=inputs, mask=mask))

    def read(self, node):
        if isinstance(node, ast.Constant) and type(node.value) in (float, int):
            value = np.float64(self.source(node))
        elif isinstance(node, ast.Name):
            if node.id == "pi":
                value = np.pi
            elif node.id == "E":
                value = np.e
            elif node.id.startswith("x_") and node.id[2:].isdigit():
                value = self.x[:, int(node.id[2:])]
            else:
                raise ValueError("Unsupported name " + node.id)
        elif isinstance(node, ast.UnaryOp) and isinstance(node.op, (ast.UAdd, ast.USub)):
            value = self.read(node.operand)
            value = -value if isinstance(node.op, ast.USub) else value
        elif isinstance(node, ast.BinOp):
            a, b = self.array(self.read(node.left)), self.array(self.read(node.right))
            both = np.isfinite(a) & np.isfinite(b)
            inputs = [(self.source(node.left), a), (self.source(node.right), b)]
            op = type(node.op)
            if op is ast.Add:
                value, label = a+b, "addition_overflow"
            elif op is ast.Sub:
                value, label = a-b, "subtraction_overflow"
            elif op is ast.Mult:
                value, label = a*b, "multiplication_overflow"
            elif op is ast.Div:
                value, label = a/b, "division_overflow"
                self.event("division_zero_denominator", node, inputs, both & (b == 0))
                both = both & (b != 0)
            elif op is ast.Pow:
                value, label = a**b, "power_overflow"
                negative = both & (a < 0) & (b != np.trunc(b))
                zero = both & (a == 0) & (b < 0)
                self.event("power_negative_base_noninteger_exponent", node, inputs, negative)
                self.event("power_zero_base_negative_exponent", node, inputs, zero)
                both = both & ~negative & ~zero
            else:
                raise ValueError("Unsupported binary operation")
            self.event(label, node, inputs, both & ~np.isfinite(value))
        elif isinstance(node, ast.Call) and isinstance(node.func, ast.Name) and not node.keywords:
            name = node.func.id
            if name not in FUNCTIONS or not 1 <= len(node.args) <= 2:
                raise ValueError("Unsupported function")
            args = [self.array(self.read(a)) for a in node.args]
            a = args[0]
            inputs = [(self.source(n), v) for n, v in zip(node.args, args)]
            if name == "log" and len(args) == 2:
                value = np.log(args[0]) / np.log(args[1])
            else:
                value = FUNCTIONS[name](*args)
            good = np.logical_and.reduce([np.isfinite(v) for v in args])
            if name in ("log", "log1p"):
                bound = -1 if name == "log1p" else 0
                self.event("log_negative_argument", node, inputs, good & (a < bound))
                self.event("log_zero_argument", node, inputs, good & (a == bound))
                good = good & (a > bound)
            if name == "sqrt":
                self.event("sqrt_negative_argument", node, inputs, good & (a < 0))
                good = good & (a >= 0)
            if name == "acosh":
                self.event("acosh_argument_below_one", node, inputs, good & (a < 1))
                good = good & (a >= 1)
            self.event(name + "_overflow_or_nonfinite", node, inputs, good & ~np.isfinite(value))
        else:
            raise ValueError("Unsupported AST node")
        self.values[id(node)] = self.array(value)
        return value

    def evaluate(self):
        with np.errstate(all="ignore"):
            return self.array(self.read(self.tree))

    def additive_terms(self):
        def walk(node, sign=1):
            if isinstance(node, ast.BinOp) and isinstance(node.op, (ast.Add, ast.Sub)):
                yield from walk(node.left, sign)
                yield from walk(node.right, -sign if isinstance(node.op, ast.Sub) else sign)
            else:
                yield dict(expression=self.source(node), sign=sign,
                           values=sign*self.values[id(node)])
        return list(walk(self.tree))


def self_check():
    x = np.array([[-1.], [0.], [1.], [710.]])
    controls = {"log(x_0)": {"log_negative_argument": 1, "log_zero_argument": 1},
                "sqrt(x_0)": {"sqrt_negative_argument": 1},
                "x_0**0.5": {"power_negative_base_noninteger_exponent": 1},
                "1/x_0": {"division_zero_denominator": 1},
                "exp(x_0)": {"exp_overflow_or_nonfinite": 1}}
    for expr, want in controls.items():
        a = Arithmetic(expr, x)
        a.evaluate()
        actual = {e["kind"]: int(np.sum(e["mask"])) for e in a.events}
        if actual != want:
            raise ValueError((expr, actual, want))


def category(row):
    if int(row["missing_prediction"]):
        return "MISSING_NATIVE"
    if int(row["observed_nonfinite_points"]):
        return "OBSERVED_NONFINITE"
    if not math.isfinite(float(row["scaled_rmse"])):
        return "FINITE_VECTOR_NONFINITE_RMSE"
    return "FINITE_EXTREME" if int(row["extreme"]) else "FINITE_NONEXTREME"


def bounds(x):
    return [{"min": float(np.min(x[:, i])), "max": float(np.max(x[:, i]))}
            for i in range(x.shape[1])]


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--source", type=Path, required=True)
    p.add_argument("--output", type=Path, required=True)
    args = p.parse_args()
    if args.output.exists():
        p.error("Output must be fresh")
    self_check()
    evidence = Evidence(args.source)
    frozen = evidence.json("results/analysis-frozen.json")
    rows = evidence.table("results/numerical-scores.tsv", frozen["outputs"]["numerical-scores.tsv"])
    source_summary = evidence.json("results/numerical-summary.json", frozen["outputs"]["numerical-summary.json"])
    manifest = evidence.json("study/panel/scoring/manifest.json")
    native_frozen = evidence.json("study/native-frozen.json")
    native_status = evidence.json("study/native-status.json", native_frozen["native-status.json"])
    study_frozen = evidence.json("study/frozen.json")
    fits = {arm: {r["id"]: r for r in evidence.table("study/"+arm+".tsv", study_frozen["evidence"][arm+".tsv"])} for arm in ARMS}
    indexed = {arm: {r["id"]: r for r in rows if r["solver"] == arm} for arm in ARMS}
    if any(set(indexed[arm]) != set(manifest) or set(fits[arm]) != set(manifest) for arm in ARMS):
        raise ValueError("Case set mismatch")
    details, counts, cause_counts, transitions = [], {}, {}, Counter()
    for arm in ARMS:
        counts[arm] = Counter()
        cause_counts[arm] = Counter()
    for key, entry in sorted(manifest.items()):
        train_x, train_y = evidence.matrix("study/panel/train/"+key+".bin", entry["train_sha256"])
        x, y = evidence.matrix("study/panel/scoring/"+key+".bin", entry["external_sha256"])
        wide_train = train_y.astype(np.longdouble)
        scale = max(np.longdouble("1e-12"), np.max(np.abs(wide_train-np.median(wide_train))))
        transitions[(category(indexed[ARMS[0]][key]), category(indexed[ARMS[1]][key]))] += 1
        for arm in ARMS:
            row, fit = indexed[arm][key], fits[arm][key]
            if fit["train_sha256"] != entry["train_sha256"] or fit["expression"] != row["expression"]:
                raise ValueError("Model/input binding mismatch")
            if (row["task"], int(row["seed"]), row["family"]) != (entry["task"], entry["seed"], entry["family"]):
                raise ValueError("Scoring metadata mismatch")
            group = category(row)
            counts[arm][group] += 1
            counts[arm]["numerical_pass"] += int(row["numerical"])
            counts[arm]["observed_nonfinite_points"] += int(row["observed_nonfinite_points"])
            counts[arm]["external_points"] += len(y)
            record = {k: row[k] for k in ("id", "solver", "task", "family", "seed", "fit_status", "native_process_status",
                      "native_status", "native_diagnostic", "numerical", "scaled_rmse", "missing_prediction",
                      "observed_nonfinite_points", "external_rows", "expression")}
            record.update(category=group, training_scale=float(scale), train_input_bounds=bounds(train_x),
                          external_input_bounds=bounds(x), train_target_min=float(np.min(train_y)),
                          train_target_max=float(np.max(train_y)), external_target_min=float(np.min(y)),
                          external_target_max=float(np.max(y)))
            rel = "native/"+arm+"/"+key+".selected.bin"
            if group == "MISSING_NATIVE":
                record["vector_file_present"] = (evidence.root/"study"/rel).is_file()
                record["diagnosis"] = "No native vector: mathematical cause and process exit cause unknown."
                record["native_status_receipt"] = native_status[key]
                details.append(record)
                continue
            native = evidence.vector("study/"+rel, len(y), native_frozen[rel])
            bad = ~np.isfinite(native)
            if int(np.sum(bad)) != int(row["observed_nonfinite_points"]):
                raise ValueError("Native nonfinite count mismatch")
            if not np.any(bad):
                residual = (native.astype(np.longdouble)-y.astype(np.longdouble))/scale
                rmse = float(np.sqrt(np.mean(np.square(residual))))
                if rmse != float(row["scaled_rmse"]):
                    raise ValueError("Native scaled RMSE mismatch")
                counts[arm]["finite_rmse_exactly_reproduced"] += 1
                if group == "FINITE_NONEXTREME":
                    continue
                worst = int(np.argmax(np.abs(residual)))
                record.update(worst_row_zero_based=worst, worst_x=x[worst],
                              worst_native_prediction=float(native[worst]), worst_target=float(y[worst]),
                              worst_scaled_residual=float(residual[worst]), max_abs_native=float(np.max(np.abs(native))),
                              raw_rmse=float(np.sqrt(np.mean(np.square(native.astype(np.longdouble)-y.astype(np.longdouble))))))
            diagnostic = Arithmetic(row["expression"], x)
            predicted = diagnostic.evaluate()
            predicted_bad = ~np.isfinite(predicted)
            agrees = np.array_equal(bad, predicted_bad)
            record.update(native_nan_points=int(np.sum(np.isnan(native))), native_positive_inf_points=int(np.sum(np.isposinf(native))),
                          native_negative_inf_points=int(np.sum(np.isneginf(native))),
                          diagnostic_nonfinite_mask_matches_native=agrees,
                          diagnostic_mask_disagreement_points=int(np.sum(predicted_bad != bad)))
            archived = "study/export-vectors/"+arm+"/"+key+".bin"
            record["archived_export_present"] = (evidence.root/archived).is_file()
            if record["archived_export_present"]:
                exported = evidence.vector(archived, len(y))
                record["diagnostic_nonfinite_mask_matches_archived_export"] = bool(np.array_equal(~np.isfinite(exported), predicted_bad))
            operation_events, covered, witnessed_kinds = [], np.zeros(len(y), dtype=bool), set()
            for event in diagnostic.events:
                overlap = event["mask"] & bad & predicted_bad
                covered |= overlap
                indices = np.flatnonzero(event["mask"])
                failed_indices = np.flatnonzero(overlap)
                witness = int(failed_indices[0] if len(failed_indices) else indices[0])
                operation_events.append(dict(kind=event["kind"], expression=event["expression"],
                    points=int(len(indices)), native_failed_points=int(len(failed_indices)),
                    indices_zero_based=indices.tolist(), first_witness_row_zero_based=witness,
                    first_witness_x=x[witness], native_prediction_at_witness=float(native[witness]),
                    inputs_at_witness=[{"expression": text, "value": float(a[witness])} for text, a in event["inputs"]]))
                if np.any(overlap):
                    witnessed_kinds.add(event["kind"])
            record["operation_events"] = operation_events
            record["unexplained_native_nonfinite_points"] = int(np.sum(bad & ~covered))
            record["witnessed_failure_operation_kinds"] = sorted(witnessed_kinds)
            if np.any(bad):
                counts[arm]["diagnosed_nonfinite_cases_matching_native_mask"] += int(agrees)
                counts[arm]["unexplained_native_nonfinite_points"] += int(np.sum(bad & ~covered))
                for kind in witnessed_kinds:
                    cause_counts[arm][kind] += 1
            else:
                training_diagnostic = Arithmetic(row["expression"], train_x)
                training_diagnostic.evaluate()
                train_terms = training_diagnostic.additive_terms()
                terms = diagnostic.additive_terms()
                if len(train_terms) != len(terms):
                    raise ValueError("Additive term shape mismatch")
                record["largest_additive_terms_at_worst_row"] = sorted([
                    dict(expression=t["expression"], sign=t["sign"], value_at_worst=float(t["values"][worst]),
                         max_abs_train=float(np.max(np.abs(tt["values"]))),
                         max_abs_external=float(np.max(np.abs(t["values"]))))
                    for t, tt in zip(terms, train_terms)], key=lambda t: abs(t["value_at_worst"]), reverse=True)[:3]
            details.append(record)
    paired = {}
    for metric in ("numerical", "extreme"):
        pair_counts = Counter((int(indexed[ARMS[0]][k][metric]), int(indexed[ARMS[1]][k][metric])) for k in manifest)
        paired[metric] = {str(a)+"->"+str(b): n for (a, b), n in sorted(pair_counts.items())}
    summary = dict(schema="saved-native-risk-diagnosis/v1", draws=len(manifest),
                   families=len({e["family"] for e in manifest.values()}), counts=counts,
                   transitions={a+"->"+b: n for (a, b), n in sorted(transitions.items())},
                   paired=paired, witnessed_operation_case_counts_nonexclusive=cause_counts,
                   source_summary_counts={a: {k: source_summary["arms"][a][k] for k in
                       ("nonfinite", "extreme", "missing_predictions", "numerical")} for a in ARMS},
                   limits=["Post-hoc diagnostic on public historical panel, not confirmatory evidence.",
                           "No new fits, no model changes, no official symbolic scoring, no new export pass/fail decisions.",
                           "Operation witnesses are nonexclusive and do not establish the model-selection cause.",
                           "Missing vectors remain unknown; process exit code None does not establish OOM or timeout.",
                           "No sampled zero denominator is not proof of pole-free behavior between sampled coordinates."])
    args.output.mkdir(parents=True, exist_ok=False)
    for name, value in (("summary.json", summary), ("risk_cases.json", details), ("source_files.json", evidence.used)):
        (args.output/name).write_text(json.dumps(plain(value), indent=2, allow_nan=False)+"\n")
    receipt = {"script_sha256": sha(Path(__file__).read_bytes()), "numpy": np.__version__, "python": sys.version,
               "source_root": str(evidence.root), "files_read_and_bound": len(evidence.used),
               "no_fits": True, "no_official_metric": True, "runtime_audit_touched": False,
               "outputs": {p.name: sha(p.read_bytes()) for p in sorted(args.output.iterdir())}}
    (args.output/"receipt.json").write_text(json.dumps(receipt, indent=2)+"\n")
    print(json.dumps(plain(summary), indent=2))


if __name__ == "__main__":
    main()
