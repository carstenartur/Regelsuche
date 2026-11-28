"""Reconstruct the policy from paid historical trials and replay its observable decisions."""
import argparse
from collections import Counter, defaultdict, deque
import json
from pathlib import Path
import runpy


RESEARCH = Path(__file__).resolve().parents[1]
HISTORICAL = RESEARCH / "prospective-local-tactics"
PRIOR = runpy.run_path(str(RESEARCH / "prospective-tactic-transfer/verify.py"))
read, require, tree = (PRIOR[key] for key in ("read", "require", "tree"))


def verify_ordering(receipt):
    published = json.loads(read(HISTORICAL / "development" / "ordering", "training.json"))
    lessons = receipt["lessons"]
    require(len(lessons) == len(published["training"]) == 26, "changed primitive-order cohort")
    recipe = json.loads(read(RESEARCH / "prospective-tactic-transfer" / "training", "training.json"))["training"]
    caps = [s["task"]["cap"] for s in recipe] + [8192] * 6
    for lesson, expected, cap in zip(lessons, published["training"], caps, strict=True):
        require(lesson["cap"] == cap and all(lesson[k] == v for k, v in expected.items()),
                "primitive-order training source, cap or witness differs")
    inventory = receipt["inventory"]
    require(inventory == published["inventory"] and len(set(inventory)) == len(inventory), "changed primitive order inventory")
    counts = defaultdict(Counter)
    for lesson in lessons:
        previous = -1
        for rule in lesson["rules"]:
            successor = inventory.index(rule)
            counts[previous][successor] += 1
            counts[-2][successor] += 1
            previous = successor
    orders = {str(key): sorted(range(len(inventory)), key=lambda i: -hist[i]) for key, hist in counts.items()}
    require(orders == receipt["orders"] == published["orders"], "order model is not learned from recorded primitive steps")
    require(receipt["sourceRead"] == published["readWork"]
            and receipt["acquisition"] == sum(lesson["work"] for lesson in lessons)
            and receipt["formation"] == published["setup"]["preparation"]
            and receipt["load"] == published["setup"]["load"], "wrong order-model setup")
    return sum(receipt[key] for key in ("sourceRead", "acquisition", "formation", "load"))


def calibration_set(receipt, pairs_per_stream):
    expected = []
    prefix = {}
    for panel in "ABCD":
        older = "prospective-tactic-transfer" if panel in "AB" else "prospective-retained-tactics"
        first = 3 if panel in "AB" else 0
        lines = read(RESEARCH / older / "results" / panel, "BASE.jsonl").splitlines(keepends=True)[:first + pairs_per_stream]
        require(len(lines) == first + pairs_per_stream, "historical calibration panel unavailable")
        prefix[panel] = sum(map(len, lines))
        for i, raw in enumerate(lines[first:], first):
            row = json.loads(raw)
            require(row["index"] == i, "historical calibration index mismatch")
            expected.append(dict(panel=panel, index=i, source=row["source"], target=row["target"], cap=row["cap"]))
    require(prefix == receipt["prefixRead"], "omitted or changed calibration source-read charge")
    sources = receipt["sources"]
    for known, observed in zip(expected, sources, strict=True):
        require(all(observed[k] == known[k] for k in ("panel", "index", "target", "cap"))
                and tree(observed["source"]) == tree(known["source"]), "changed calibration cohort")
    return sources, sum(prefix.values())


SYMBOL = dict(V=1, N=2, ADD=4, SUB=5, MUL=6, DIV=7, POW=8)
PRICE = dict(BUDGET=1, ROOT=1, LEFT=2, RIGHT=2)
FIELD = dict(BUDGET="budgetExponent", ROOT="root", LEFT="left", RIGHT="right")


def features(source, cap):
    expr = tree(source)
    return dict(root=SYMBOL[expr[0]], left=SYMBOL[expr[1][0]] if len(expr) == 3 else 0,
                right=SYMBOL[expr[2][0]] if len(expr) == 3 else 0, budgetExponent=cap.bit_length()-1)


def decision_leaf(method):
    return dict(method=method, feature=None, value=0, yes=None, no=None)


def evaluate_leaf(rows):
    first, other = ([r[side] for r in rows] for side in ("shared", "ordered"))
    successes = [sum(a["solved"] for a in cohort) for cohort in (first, other)]
    spent = [sum(a["work"] for a in cohort) for cohort in (first, other)]
    lost = any(s["solved"] and not o["solved"] for s, o in zip(first, other, strict=True))
    use_order = not lost and successes[1] >= 2 and (successes[1] > successes[0] or spent[1] < spent[0])
    return ("ORDERED" if use_order else "SHARED", successes[use_order], spent[use_order])


def matches(kind, left, value):
    return left <= value if kind == "BUDGET" else left == value


def fit_tree(rows, fields, depth=2):
    """Reproduce the bounded greedy fit, including failed-search costs and stable split ties."""
    method, successes, price = evaluate_leaf(rows)
    best = (successes, -price)
    split = None
    count = len(rows)
    work = 3*count + 1  # initial leaf assessment and final choice
    if depth and count >= 3:
        for kind in fields:
            values = [r["features"][FIELD[kind]] for r in rows]
            work += 1 + count
            for value in sorted(set(values)):
                groups = [[], []]
                for arg, r in zip(values, rows, strict=True):
                    groups[not matches(kind, arg, value)].append(r)
                work += 1 + 2*count
                if not all(groups):
                    continue
                choices = [evaluate_leaf(side) for side in groups]
                score = (sum(c[1] for c in choices), -sum(c[2] for c in choices)-count*PRICE[kind])
                work += 3*count + 3
                if score > best:
                    best = score
                    split = kind, value, groups
    if split is None:
        return decision_leaf(method), work
    kind, value, groups = split
    (yes, yes_work), (no, no_work) = [fit_tree(side, fields, depth-1) for side in groups]
    return dict(method=None, feature=kind, value=value, yes=yes, no=no), work + yes_work + no_work


def node_count(model):
    return 1 if model["method"] else 1+node_count(model["yes"])+node_count(model["no"])


def decide(model, args):
    charge = 1
    while model["method"] is None:
        kind = model["feature"]
        charge += PRICE[kind]
        model = model["yes" if matches(kind, args[FIELD[kind]], model["value"]) else "no"]
    return model["method"], charge


def verify_trial(obs, reserve, source):
    for key in ("work", "searchWork", "replayWork", "score"):
        require(type(obs[key]) is int and obs[key] >= 0, "invalid observed probe price/score")
    require(obs["work"] == obs["searchWork"] + obs["replayWork"], "missing or duplicated search/replay cost")
    require(type(obs["solved"]) is bool and obs["solved"] == (obs["outcome"] == "QUALITY_REACHED"
            and obs["score"] <= source["target"] and obs["work"] + reserve <= source["cap"]),
            "invalid funded or unsuccessful training outcome")


def budget_challenges(trials, reserve, limit=8):
    """Stratify eligible actual cost gaps by cheaper lane and by the proposed tighter cap."""
    by_winner = [{}, {}]
    work = 2 + 4*len(trials)
    for i, trial in enumerate(trials):
        first, other = trial["shared"], trial["ordered"]
        cap = min(first["work"], other["work"]) + reserve
        if not (first["solved"] and other["solved"]) or first["work"] == other["work"] or cap >= trial["cap"]:
            continue
        bucket = by_winner[first["work"] > other["work"]].setdefault(cap.bit_length()-1, deque())
        bucket.append((i, cap))
        work += 3
    queue = [deque(buckets.values()) for buckets in by_winner]
    work += 3 + sum(map(len, queue))
    cases = []
    while len(cases) < limit and any(queue):
        for groups in queue:
            work += 1
            if not groups or len(cases) == limit:
                continue
            group = groups.popleft()
            cases.append(group.popleft())
            if group:
                groups.append(group)
            work += 5
    return cases, work


def check_fit(arm, form, sources, ordering, calibration_read, fields):
    budget_only = len(fields) == 1
    reserve = 3 if budget_only else 5
    trials = form["trials"]
    challenge_work = 0
    provenance = [-1]*len(sources)
    if arm == "CHALLENGED":
        original = trials[:len(sources)]
        extra, challenge_work = budget_challenges(original, reserve)
        provenance += [i for i, _ in extra]
        sources = sources + [dict(sources[i], cap=cap) for i, cap in extra]
    total_observation = 0
    for i, (trial, source, origin) in enumerate(zip(trials, sources, provenance, strict=True)):
        require(trial.get("sourceTrial", -1) == origin, "incorrect original source of calibration probe")
        wanted = features(source["source"], source["cap"])
        if budget_only:
            wanted.update(root=0, left=0, right=0)
        require((trial["index"], trial["cap"], trial["routingReserve"], trial["features"])
                == (i, source["cap"], reserve, wanted), "calibration did not use its recorded source and cap")
        for lane in ("shared", "ordered"):
            verify_trial(trial[lane], reserve, source)
            total_observation += trial[lane]["work"]
    fitted = [t for t in trials if t["shared"]["solved"] and t["ordered"]["solved"]] if arm == "NO_FAILURES" else trials
    model, fit_work = fit_tree(fitted, fields)
    if arm == "NO_FAILURES":
        fit_work += 1 + len(trials) + len(fitted)
    require(model == form["decision"], "recorded policy differs from independently fitted decision tree: " + arm)
    probing_load = ordering["load"]
    fit_work += challenge_work + probing_load + 1 + len(trials) * (7 if not budget_only else 2) + len(trials) * 5 + total_observation
    require(fit_work == form["fitWork"], "inconsistent fit including calibration, all trials and split costs")
    load = probing_load + 2 + 3*node_count(model)
    require(form["loadWork"] == load, "incorrect load/validation of fitted tree")
    setup = dict(acquisition=ordering["sourceRead"] + ordering["acquisition"], calibration=calibration_read + fit_work,
                 preparation=ordering["formation"], load=load)
    require(form["setup"] == setup, "wrong cold bill for " + arm)
    return model


def audit_policy_effect(model, trials, fields, all_vectors):
    both = [t for t in trials if t["shared"]["solved"] and t["ordered"]["solved"]]
    alternative = fit_tree(both, fields)[0]
    changed = [i for i, vector in enumerate(all_vectors) if decide(model, vector)[0] != decide(alternative, vector)[0]]
    influential = []
    for i in range(len(trials)):
        other = fit_tree(trials[:i] + trials[i+1:], fields)[0]
        if any(decide(model, vector)[0] != decide(other, vector)[0] for vector in all_vectors):
            influential.append(i)
    return dict(jointSuccess=len(both), sharedOnly=sum(t["shared"]["solved"] and not t["ordered"]["solved"] for t in trials),
                orderedOnly=sum(t["ordered"]["solved"] and not t["shared"]["solved"] for t in trials),
                bothFailed=sum(not t["shared"]["solved"] and not t["ordered"]["solved"] for t in trials),
                successOnlyTree=alternative, choicesChangedAfterKeepingJointSuccess=len(changed),
                influentialLeaveOneOutTrialIndices=influential)


MODEL_KEYS = dict(ROUTED="routed", BUDGET_ONLY="budgetOnly", NO_FAILURES="successfulOnly")
FORCED = dict(FORCE_NATIVE="SHARED", FORCE_ORDERED="ORDERED")


def variants(selected):
    if selected == "SUPPORT":
        return {"SUPPORT": "supported"}, dict(SUPPORT_NATIVE="SHARED", SUPPORT_ORDERED="ORDERED")
    if selected == "CHALLENGED":
        return {"CHALLENGED": "challenged"}, dict(CHALLENGE_NATIVE="SHARED", CHALLENGE_ORDERED="ORDERED")
    return MODEL_KEYS, FORCED


def check_panel(first, second, decisions, receipts, panel, selected, choose=decide):
    same = PRIOR["same_bytes"]
    first, second = first / panel, second / panel
    choices = json.loads(same(first, second, "choices.json"))
    models, fixed = variants(selected)
    arms = set(models) | set(fixed)
    require(set(choices) == arms, "missing routed method choices")
    summary = json.loads(same(first, second, "summary.json"))["arms"]
    rows = {}
    reference = [json.loads(line) for line in same(first, second, selected+".jsonl").splitlines()]
    ordering = receipts["ordering"]
    order_setup = dict(acquisition=ordering["sourceRead"] + ordering["acquisition"], calibration=0,
                       preparation=ordering["formation"], load=ordering["load"])
    if selected == "ROUTED":
        require(summary["ORDERED"]["setup"] == order_setup, "incorrect fixed order start")
        for arm in ("SHARED", "NATIVE", "GREEDY"):
            require(summary[arm]["setup"] == dict.fromkeys(order_setup, 0), "untrained baseline paid for a model")
    vectors = [features(row["source"], row["cap"]) for row in reference]
    lane_counts, selection_costs = {}, {}
    for arm in sorted(arms):
        fit = arm if arm in models else selected
        model = decisions[fit]
        require(summary[arm]["setup"] == receipts[models[fit]]["setup"], arm + " changed cold bill")
        records = rows[arm] = [json.loads(line) for line in same(first, second, arm+".jsonl").splitlines()]
        for i, (row, observed, vector, base) in enumerate(zip(records, choices[arm], vectors, reference, strict=True)):
            method, charge = choose(model, vector)
            require((i, row["source"], row["cap"]) == (row["index"], base["source"], base["cap"]),
                    "different case in " + arm)
            require((observed, row["selection"]) == (fixed.get(arm, method), charge),
                    "wrong lane or unpaid feature traversal in " + arm)
        lane_counts[arm] = dict(Counter(choices[arm]))
        selection_costs[arm] = sum(row["selection"] for row in records)

    forced_arms = {v: k for k, v in fixed.items()}
    for i, (policy, direction) in enumerate(zip(rows[selected], choices[selected], strict=True)):
        treatment = rows[forced_arms[direction]][i]
        require(all(treatment[k] == v for k, v in policy.items() if k != "completedAt"),
                "forced arm differs from the same selected lane at the same budget")
    return dict(choices=lane_counts, paidDecisionWork=selection_costs), vectors


def verify_training(first, second, panels, pairs_per_stream=8, challenged=False):
    require(pairs_per_stream in (2, 8), "expected two supplementary pairs or eight primary pairs per stream")
    require(first.resolve() != second.resolve(), "separate JVM outputs required")
    receipt = json.loads(PRIOR["same_bytes"](first, second, "training.json"))
    ordering = receipt["ordering"]
    order_setup = verify_ordering(ordering)
    calibration, read_work = calibration_set(receipt["calibration"], pairs_per_stream)
    models, setup = {}, {}
    schema = {"CHALLENGED": "challenged"} if challenged else MODEL_KEYS
    require(set(receipt) == {"ordering", "calibration", *schema.values()}, "unexpected study variant or missing model")
    for arm, key in schema.items():
        form = receipt[key]
        fields = ["BUDGET"] if arm == "BUDGET_ONLY" else list(PRICE)
        models[arm] = check_fit(arm, form, calibration, ordering, read_work, fields)
        setup[arm] = dict(form["setup"])
    require(challenged or receipt["routed"]["trials"] == receipt["successfulOnly"]["trials"],
            "success-only ablation changed the paired observations")
    panel_stats, vectors = {}, []
    for panel in panels:
        panel_stats[panel], observed = check_panel(first, second, models, receipt, panel,
                                                  "CHALLENGED" if challenged else "ROUTED")
        vectors.extend(observed)
    def distinct(vectors):
        return [dict(k) for k in sorted({tuple(sorted(row.items())) for row in vectors})]

    unique = distinct(vectors)
    arm = "CHALLENGED" if challenged else "ROUTED"
    trials = receipt[schema[arm]]["trials"]
    failures = audit_policy_effect(models[arm], trials, list(PRICE), unique)
    training_vectors = distinct(t["features"] for t in trials)
    training_failures = audit_policy_effect(models[arm], trials, list(PRICE), training_vectors)
    challenges = [dict(index=r["index"], sourceTrial=r["sourceTrial"], cap=r["cap"],
                       shared=r["shared"], ordered=r["ordered"]) for r in trials if r.get("sourceTrial", -1) != -1]
    return dict(calibrationCases=len(calibration), addedBudgetChallenges=challenges, calibrationPrefixRead=read_work, orderingSetup=order_setup,
                setup=setup, decisions=models, panels=panel_stats, distinctEvaluationFeatureVectors=len(unique),
                effectOnDistinctEvaluationFeatureVectors=failures, distinctTrainingFeatureVectors=len(training_vectors),
                effectOnDistinctTrainingFeatureVectors=training_failures)


def verify_support(first, second, panels):
    """Rebuild distinct proof support and verify the forcing controls without reading paired calibration."""
    require(first.resolve() != second.resolve(), "separate support outputs required")
    receipt = json.loads(PRIOR["same_bytes"](first, second, "training.json"))
    require(set(receipt) == {"ordering", "supported"}, "unexpected support inputs")
    ordering, form = receipt["ordering"], receipt["supported"]
    order_cost = verify_ordering(ordering)
    lessons = ordering["lessons"]
    observations = form["lessons"]
    groups = defaultdict(list)
    asts, labels = [], []
    exact_counts, bounded = {}, {}
    charges = 4 + 4*len(lessons)
    inspected = set()
    for i, (lesson, row) in enumerate(zip(lessons, observations, strict=True)):
        ast = tree(lesson["source"])
        root = {"V": "VARIABLE", "N": "NUMBER"}.get(ast[0], ast[0])
        proved = lesson["solved"] and bool(lesson["rules"])
        label = "successful" if proved else "failed" if not lesson["solved"] else None
        asts.append(ast)
        labels.append(label)
        require((row["index"], row["root"], row["solved"], row["primitiveProof"]) ==
                (i, root, lesson["solved"], proved), "support has incorrect source classification")
        charges += 6
        if label:
            groups[root].append(i)
            charges += 3

    def inspect(index, seen):
        ast = asts[index]
        shape = (ast[0], ast[1][0], ast[2][0]) if len(ast) == 3 else (ast[0],)
        cohort = seen.setdefault(shape, {})
        representative = cohort.get(ast, index)
        comparisons = len(cohort) if ast not in cohort else list(cohort).index(ast) + 1
        min_work = len(shape) + 2 + 2*comparisons + 2*int(index == representative)
        row = observations[index]
        require(row["inspected"] is True and row["representative"] == representative, "incorrect support representative")
        require(type(row["identityWork"]) is int and (row["identityWork"] >= min_work if comparisons else
                row["identityWork"] == min_work), "incorrect structural identity charge")
        inspected.add(index)
        cohort.setdefault(ast, index)
        return index == representative

    for root, indices in groups.items():
        true = {label: len({asts[i] for i in indices if labels[i] == label}) for label in ("successful", "failed")}
        exact_counts[root] = true
        successes = 0
        raw_failures = sum(labels[i] == "failed" for i in indices)
        seen = {}
        for i in indices:
            charges += 1
            if labels[i] == "successful":
                successes += inspect(i, seen)
            if successes >= 2 and successes > raw_failures:
                break
        exact = successes < 2 or successes <= raw_failures
        failures = raw_failures
        if exact:
            charges += len(indices)
            seen = {}
            failures = sum(inspect(i, seen) for i in indices if labels[i] == "failed")
        charges += len(root) + (8 if exact else 7)
        bounded[root] = dict(provenSuccessful=successes, maximumFailed=failures, exact=exact)
        require((successes == true["successful"] and failures == true["failed"]) if exact else
                (successes <= true["successful"] and failures >= true["failed"]), "invalid support bounds")
        require((successes >= 2 and successes > failures) == (true["successful"] >= 2 and true["successful"] > true["failed"]),
                "bounded decision differs from an independent exhaustive count")
    for i, row in enumerate(observations):
        if i not in inspected:
            require(row["inspected"] is False and row["representative"] == -1 and row["identityWork"] == 0,
                    "dependency on an uninspected source")
    charges += sum(r["identityWork"] for r in observations)
    require(form["support"] == bounded and form["formationWork"] == charges, "wrong support bounds/formation charge")
    eligible = {root for root, row in exact_counts.items() if row["successful"] >= 2 and row["successful"] > row["failed"]}
    load = ordering["load"] + 2 + sum(6 + len(k) for k in bounded) + len(eligible)
    setup = dict(acquisition=ordering["sourceRead"]+ordering["acquisition"], preparation=ordering["formation"]+charges,
                 calibration=0, load=load)
    require(form["loadWork"] == load and form["setup"] == setup, "incorrect paid support preparation or load")

    def select(model, vector):
        # All studied source nodes are arithmetic operators, numbers or variables.
        return ("ORDERED" if vector["root"] in model else "SHARED"), 3

    methods = {"SUPPORT": {SYMBOL[k] for k in eligible}}
    panel_stats = {panel: check_panel(first, second, methods, receipt, panel, "SUPPORT", select)[0] for panel in panels}
    return dict(orderingSetup=order_cost, setup=setup, fullSupport=exact_counts, recordedBounds=bounded, inspectedLessons=sorted(inspected), eligible=sorted(eligible), panels=panel_stats,
                sourceIdentityWork=sum(r["identityWork"] for r in form["lessons"]))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("first", type=Path)
    parser.add_argument("second", type=Path)
    parser.add_argument("panels", nargs="+", choices=("MIXED", "E", "F"))
    parser.add_argument("--pairs-per-stream", type=int, choices=(2, 8), default=8)
    parser.add_argument("--challenges", action="store_true", help="verify the supplementary replayed cost challenges")
    parser.add_argument("--support", action="store_true", help="verify the distinct-training-proof support policy")
    opts = parser.parse_args()
    if opts.support:
        require(not opts.challenges and opts.pairs_per_stream == 8, "support mode has no paired calibration")
        result = verify_support(opts.first, opts.second, opts.panels)
    else:
        result = verify_training(opts.first, opts.second, opts.panels, opts.pairs_per_stream, opts.challenges)
    print(json.dumps(result, indent=2))
