#!/usr/bin/env python3
"""Small, offline, standard-library reproducer for lattice and log robustness.

Run ``python3 reproduce.py``; see README.md for sources and interpretation.
Integer/rational checks certify algebra and the finite Riemann-gas record.
Angles and execution times are numerical diagnostics, not interval certificates.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import platform
import statistics
import sys
import time
from dataclasses import asdict, dataclass
from decimal import Decimal, ROUND_CEILING, ROUND_FLOOR, localcontext
from fractions import Fraction as F
from math import atan2, degrees, gcd, isqrt, sqrt
from pathlib import Path


# Fixed before enumeration; the grid is a deterministic test, not experimental data.
BUDGETS = (61, 485, 1000, 2001)
TARGETS = (("published_optical", 5.21), ("published_sto", 10.4)) + tuple(
    (f"uniform_{a:02d}", float(a)) for a in range(1, 45)
)
LOG_TERMS = 80
LOG_SCALE_DIGITS = 60
LOG_SCALE = 10**LOG_SCALE_DIGITS
RIEMANN_PRIMES = (2, 127, 191)
RIEMANN_CUTOFF = 191**7


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def prime_list(n):
    sieve = bytearray(b"\1") * (n + 1)
    sieve[:2] = b"\0\0"
    for p in range(2, isqrt(n) + 1):
        if sieve[p]:
            sieve[p * p:n + 1:p] = b"\0" * ((n - p * p) // p + 1)
    return [p for p in range(2, n + 1) if sieve[p]]


def greedy_offsets(limit):
    """Literal admissibility test, independent of any conjectural factor rule."""
    primes = prime_list(limit + 2)
    accepted = []
    checks = evaluations = 0
    for g in range(limit + 1):
        prefix = accepted + [g]
        valid = True
        for p in primes:
            if p > len(prefix):
                break  # Fewer than p offsets cannot occupy all p residue classes.
            checks += 1
            evaluations += len(prefix)
            if len({h % p for h in prefix}) == p:
                valid = False
                break
        if valid:
            accepted.append(g)
    return accepted, {"offsets_tested": limit + 1,
                      "prime_residue_set_tests": checks,
                      "residue_evaluations": evaluations}


def split_prime_support(n):
    """Trial-division oracle: every prime divisor is 1 modulo 4 (n=1 allowed)."""
    if n < 1:
        return False
    p = 2
    while p * p <= n:
        if n % p == 0:
            if p % 4 != 1:
                return False
            while n % p == 0:
                n //= p
        p += 1
    return n == 1 or n % 4 == 1


@dataclass(frozen=True)
class Candidate:
    sigma: int
    cos_numerator: int
    sin_numerator: int
    a: int
    b: int

    @property
    def angle_deg(self):
        return degrees(atan2(self.sin_numerator, self.cos_numerator))


def classical_candidates(budget):
    """All square-CSL rotations modulo D4, excluding the identity index 1."""
    candidates = {}
    pair_tests = within_budget = gcd_tests = 0
    for a in range(2, isqrt(budget) + 1):
        for b in range(1, a):
            pair_tests += 1
            sigma = a*a + b*b
            if sigma > budget:
                continue
            within_budget += 1
            if (a + b) % 2 == 0:
                continue
            gcd_tests += 1
            if gcd(a, b) != 1:
                continue
            c, s = sorted((a*a - b*b, 2*a*b), reverse=True)
            key = (sigma, c, s)
            candidates[key] = Candidate(sigma, c, s, a, b)
    ordered = [candidates[k] for k in sorted(candidates)]
    return ordered, {"parameter_pairs_tested": pair_tests,
                     "parameter_pairs_within_budget": within_budget,
                     "gcd_tests": gcd_tests}


def candidate_sets(budget):
    classical, counts = classical_candidates(budget)
    offsets, greedy_counts = greedy_offsets((budget - 1) // 2)
    indices = {2*g + 1 for g in offsets if g > 0}
    require(all(split_prime_support(n) for n in indices),
            "The finite Greedy factor observation failed.")
    require(indices <= {c.sigma for c in classical}, "Missing CSL index")
    greedy = [c for c in classical if c.sigma in indices]
    # A predetermined comparison at equal scoring count, not equal total work.
    prefix = classical[:len(greedy)]
    return {"classical_all": classical, "greedy_subset": greedy,
            "classical_index_prefix": prefix}, counts, greedy_counts


def best_candidate(candidates, target):
    return min(candidates, key=lambda c: (
        abs(c.angle_deg - target), c.sigma, c.cos_numerator, c.sin_numerator))


def csl_experiment():
    rows, summary, operation_counts = [], [], []
    largest_candidates = []
    for budget in BUDGETS:
        sets, classic_counts, greedy_counts = candidate_sets(budget)
        if budget == BUDGETS[-1]:
            largest_candidates = [dict(asdict(c), angle_deg=c.angle_deg,
                                       greedy=c in sets["greedy_subset"])
                                  for c in sets["classical_all"]]
        operation_counts.append(dict(budget=budget, classical=classic_counts,
                                     greedy_extra=greedy_counts))
        for name, candidates in sets.items():
            errors = []
            for target_name, target in TARGETS:
                best = best_candidate(candidates, target)
                error = abs(best.angle_deg - target)
                if target_name.startswith("uniform"):
                    errors.append(error)
                rows.append(dict(budget=budget, strategy=name, target=target_name,
                                 target_deg=target, best_sigma=best.sigma,
                                 best_cos_numerator=best.cos_numerator,
                                 best_sin_numerator=best.sin_numerator,
                                 best_angle_deg=best.angle_deg,
                                 absolute_error_deg=error,
                                 candidate_evaluations=len(candidates)))
            summary.append(dict(
                budget=budget, strategy=name,
                index_count=len({c.sigma for c in candidates}),
                angle_count=len(candidates), grid_target_count=44,
                grid_mean_absolute_error_deg=statistics.mean(errors),
                grid_worst_absolute_error_deg=max(errors),
                grid_within_0_1_deg=sum(e <= 0.1 for e in errors),
                grid_within_0_5_deg=sum(e <= 0.5 for e in errors),
                grid_within_1_deg=sum(e <= 1 for e in errors)))
        for name, target in TARGETS:
            full_error = abs(best_candidate(sets["classical_all"], target).angle_deg-target)
            greedy_error = abs(best_candidate(sets["greedy_subset"], target).angle_deg-target)
            require(full_error <= greedy_error, "A subset cannot improve a full minimum")
    return {"budgets": list(BUDGETS), "target_count": len(TARGETS),
            "grid": "integer degrees 1 through 44, fixed before enumeration",
            "excluded_index": 1, "summary": summary,
            "operation_counts": operation_counts}, rows, largest_candidates


def matrix_vector(matrix, vector):
    return tuple(sum(a*b for a, b in zip(row, vector)) for row in matrix)


def rotation_case(a, b):
    require(a > b > 0 and gcd(a, b) == 1, "Primitive positive parameters required")
    raw_n, raw_c, raw_s = a*a+b*b, a*a-b*b, 2*a*b
    divisor = gcd(gcd(raw_n, raw_c), raw_s)
    n, c, s = raw_n//divisor, raw_c//divisor, raw_s//divisor
    r = ((F(c, n), F(-s, n)), (F(s, n), F(c, n)))
    rt = ((r[0][0], r[1][0]), (r[0][1], r[1][1]))
    v = (a, b) if divisor == 1 else ((a+b)//2, (b-a)//2)
    w = (-v[1], v[0])
    require(v[0]*w[1]-w[0]*v[1] == n, "Wrong oriented cell determinant")
    preimages = [matrix_vector(rt, vector) for vector in (v, w)]
    require(all(x.denominator == 1 for p in preimages for x in p),
            "Chosen vectors do not lie in both lattices")
    inverse = pow(c, -1, n)
    residue_count = sum((s*((inverse*s*y) % n)+c*y) % n == 0 for y in range(n))
    require(n*n // residue_count == n, "Residue count does not certify the index")
    return dict(a=a, b=b, unreduced_norm=raw_n, reduction_divisor=divisor,
                sigma=n, cos_numerator=c, sin_numerator=s,
                rotation_matrix=[[str(x) for x in row] for row in r],
                positive_angle_deg=degrees(atan2(s, c)),
                primitive_basis=[list(v), list(w)],
                integer_preimages=[[int(x) for x in p] for p in preimages],
                residue_count_mod_sigma=residue_count,
                cell_area_in_a_squared=n, cell_side_in_a=sqrt(n)), r, (v, w)


PROJECTED_BASIS = {
    "Sr": ((F(0), F(0)),),
    "Ti": ((F(1, 2), F(1, 2)),),
    "O_planar": ((F(1, 2), F(0)), (F(0), F(1, 2))),
    "O_apical": ((F(1, 2), F(1, 2)),),
}


def fractional_part(x):
    return x - x.numerator // x.denominator


def projected_labels(point):
    reduced = tuple(fractional_part(x) for x in point)
    return [name for name, sites in PROJECTED_BASIS.items() if reduced in sites]


def registry_experiment(rotation, basis):
    v, w = basis
    rt = ((rotation[0][0], rotation[1][0]), (rotation[0][1], rotation[1][1]))
    sigma = v[0]*w[1]-v[1]*w[0]
    centers = {"Sr_CSL": (F(0), F(0))}
    centers["Ti_CSL"] = tuple(F(v[i]+w[i], 2) for i in range(2))
    centers["O_CSL"] = tuple(F(v[i], 2) for i in range(2))
    # An explicit lower-layer Ti site without a vertically aligned upper ion.
    # The paper defines non-CSL regions, but does not publish this coordinate.
    centers["non_CSL_illustration"] = (F(5, 2), F(1, 2))
    rows = []
    for name, point in centers.items():
        preimage = matrix_vector(rt, point)
        same = sorted(set(projected_labels(point)) & set(projected_labels(preimage)))
        rows.append(dict(registry=name, x=str(point[0]), y=str(point[1]),
                         top_preimage_x=str(preimage[0]), top_preimage_y=str(preimage[1]),
                         lower_projected_species=",".join(projected_labels(point)) or "none",
                         upper_projected_species=",".join(projected_labels(preimage)) or "none",
                         same_projected_species=",".join(same) or "none",
                         status="derived representative in one rigid ideal cell"))
    coincidences, site_counts = {}, {}
    radius = sum(abs(x) for point in basis for x in point) + 2
    for species, sites in PROJECTED_BASIS.items():
        points, total = [], 0
        for i in range(-radius, radius + 1):
            for j in range(-radius, radius + 1):
                for bx, by in sites:
                    point = (F(i)+bx, F(j)+by)
                    u = F(w[1]*point[0]-w[0]*point[1], sigma)
                    z = F(-v[1]*point[0]+v[0]*point[1], sigma)
                    if not (0 <= u < 1 and 0 <= z < 1):
                        continue
                    total += 1
                    if species in projected_labels(matrix_vector(rt, point)):
                        points.append([str(x) for x in point])
        coincidences[species] = points
        site_counts[species] = total
    require(site_counts == {"Sr": 61, "Ti": 61, "O_planar": 122, "O_apical": 61},
            "Incorrect number of ideal projected sites in the primitive cell")
    require({k: len(v) for k, v in coincidences.items()} ==
            {"Sr": 1, "Ti": 1, "O_planar": 2, "O_apical": 1},
            "Unexpected exact registry counts")
    return {"site_counts": site_counts, "same_species_coincidences": coincidences,
            "representatives": rows,
            "meaning": "2D rigid projection; O_apical has a different z from Ti; no 3D bonding calculation"}


def geometry_experiment():
    optical, _, _ = rotation_case(22, 1)
    sto, r, basis = rotation_case(11, 1)
    optical["source_target_deg"] = 5.21
    optical["beat_length_in_a"] = sqrt(485)/2
    optical["source"] = "Meng et al., Nature 615 (2023), Methods; DOI 10.1038/s41586-023-05695-4"
    sto["source_target_deg"] = 10.4
    sto["source"] = "Kim et al., ACS Nano 19 (2025); arXiv:2502.20738 Fig. 1; DOI 10.1021/acsnano.5c11685"
    return {"optical": optical, "sto": sto,
            "registry": registry_experiment(r, basis)}


def atanh_log_bounds(z, terms=LOG_TERMS):
    """Exact bounds for ln((1+z)/(1-z)), 0 <= z < 1.

    This is the positive series and geometric tail bound also used by the
    project's primachsenrekord/fixed_basis_grid.py (copied, not imported).
    """
    require(0 <= z < 1 and terms > 0, "Invalid logarithm-series arguments")
    term, total = z, F(0)
    for k in range(terms):
        total += 2*term/(2*k+1)
        term *= z*z
    remainder = 2*term/((2*terms+1)*(1-z*z))
    return total, total+remainder


def log_fraction_bounds(value, terms=LOG_TERMS):
    value = F(value)
    require(value > 0, "Logarithms require positive dimensionless values")
    if value < 1:
        lo, hi = log_fraction_bounds(1/value, terms)
        return -hi, -lo
    k = max(0, value.numerator.bit_length()-value.denominator.bit_length())
    while F(2**k) > value:
        k -= 1
    normalized = value/(2**k)
    require(1 <= normalized < 2, "Range reduction failed")
    lo2, hi2 = atanh_log_bounds(F(1, 3), terms)
    lo, hi = atanh_log_bounds((normalized-1)/(normalized+1), terms)
    return k*lo2+lo, k*hi2+hi


def floor_fraction(value):
    return value.numerator // value.denominator


def ceil_fraction(value):
    return -((-value.numerator) // value.denominator)


def scaled_log_bounds(value):
    lo, hi = log_fraction_bounds(value)
    return floor_fraction(lo*LOG_SCALE), ceil_fraction(hi*LOG_SCALE)


def decimal_bound(value, rounding=ROUND_FLOOR, digits=40):
    with localcontext() as context:
        context.prec, context.rounding = digits, rounding
        return str(Decimal(value.numerator)/Decimal(value.denominator))


def sqrt_fraction_bounds(value, digits=40):
    value = F(value)
    require(value >= 0, "Negative square root")
    scale = 10**digits
    base = isqrt((value.numerator*scale*scale)//value.denominator)
    return F(base, scale), F(base+1, scale)


def smooth_states(primes, cutoff):
    states = []

    def visit(axis, n, exponents):
        if axis == len(primes):
            states.append((n, tuple(exponents)))
            return
        p, exponent = primes[axis], 0
        while n <= cutoff:
            visit(axis+1, n, exponents+[exponent])
            n *= p
            exponent += 1

    visit(0, 1, [])
    return sorted(states)


def signed_gap_bounds(difference, logs):
    lo = hi = 0
    for d, (lower, upper) in zip(difference, logs):
        lo += d*(lower if d >= 0 else upper)
        hi += d*(upper if d >= 0 else lower)
    return lo, hi


def riemann_experiment():
    states = smooth_states(RIEMANN_PRIMES, RIEMANN_CUTOFF)
    logs = [scaled_log_bounds(p) for p in RIEMANN_PRIMES]
    winner = None
    pair_count = 0
    # Selection uses only integer comparisons of rational lower endpoints.
    for i, (lower_n, lower_a) in enumerate(states):
        for upper_n, upper_a in states[i+1:]:
            d = tuple(b-a for a, b in zip(lower_a, upper_a))
            lo, hi = signed_gap_bounds(d, logs)
            norm_squared = sum(x*x for x in d)
            require(0 < lo <= hi, "Log intervals fail to separate integer levels")
            candidate = (lo, hi, norm_squared, lower_n, upper_n, d)
            if winner is None or lo*lo*winner[2] < winner[0]*winner[0]*norm_squared:
                winner = candidate
            pair_count += 1
    lo, hi, norm_squared, lower_n, upper_n, d = winner
    strict_comparisons = 0
    runner_lower = None
    for i, (n1, a1) in enumerate(states):
        for n2, a2 in states[i+1:]:
            if (n1, n2) == (lower_n, upper_n):
                continue
            diff = tuple(b-a for a, b in zip(a1, a2))
            competitor_lo, competitor_hi = signed_gap_bounds(diff, logs)
            competitor_norm = sum(x*x for x in diff)
            require(hi*hi*competitor_norm < competitor_lo*competitor_lo*norm_squared,
                    "Winner is not strictly interval-separated from every other pair")
            score = F(competitor_lo*competitor_lo, competitor_norm*LOG_SCALE*LOG_SCALE)
            if runner_lower is None or score < runner_lower:
                runner_lower = score
            strict_comparisons += 1
    tau_lo, _ = sqrt_fraction_bounds(F(lo*lo, norm_squared*LOG_SCALE*LOG_SCALE), 35)
    _, tau_hi = sqrt_fraction_bounds(F(hi*hi, norm_squared*LOG_SCALE*LOG_SCALE), 35)
    gap = (F(lo, LOG_SCALE), F(hi, LOG_SCALE))
    perturbation = []
    for component in d:
        values = sorted(-g*component/norm_squared for g in gap)
        perturbation.append({"lower": decimal_bound(values[0]),
                             "upper": decimal_bound(values[1], ROUND_CEILING)})
    crossings = []
    for multiplier in (F(99, 100), F(1), F(101, 100)):
        interval = sorted((1-multiplier)*g for g in gap)
        crossings.append({"multiple_of_exact_delta_star": str(multiplier),
                          "winning_gap_lower": decimal_bound(interval[0]),
                          "winning_gap_upper": decimal_bound(interval[1], ROUND_CEILING),
                          "ordering": "positive" if multiplier < 1 else
                                      "tie" if multiplier == 1 else "reversed"})
    serialized = "\n".join(f"{n}\t"+"\t".join(map(str, a)) for n, a in states)+"\n"
    certificate = {
        "primes": list(RIEMANN_PRIMES), "fixed_state_cutoff": RIEMANN_CUTOFF,
        "state_count": len(states), "pair_count": pair_count,
        "all_pairs_have_certified_positive_unperturbed_gap": True,
        "strict_winner_comparisons": strict_comparisons,
        "states_sha256_canonical_tsv_without_header": hashlib.sha256(serialized.encode()).hexdigest(),
        "lower_integer": lower_n, "upper_integer": upper_n,
        "lower_exponents": list(next(a for n, a in states if n == lower_n)),
        "upper_exponents": list(next(a for n, a in states if n == upper_n)),
        "difference_upper_minus_lower": list(d), "norm_squared": norm_squared,
        "gap_lower": decimal_bound(gap[0]), "gap_upper": decimal_bound(gap[1], ROUND_CEILING),
        "radius_lower": decimal_bound(tau_lo), "radius_upper": decimal_bound(tau_hi, ROUND_CEILING),
        "kappa_lower": decimal_bound(1/tau_hi), "kappa_upper": decimal_bound(1/tau_lo, ROUND_CEILING),
        "runner_up_radius_lower": decimal_bound(sqrt_fraction_bounds(runner_lower, 35)[0]),
        "delta_star_components": perturbation, "crossing_checks": crossings,
        "log_certificate": {"series_terms": LOG_TERMS, "integer_scale_digits": LOG_SCALE_DIGITS,
                            "prime_bounds": [{"prime": p, "lower_integer": l, "upper_integer": u}
                                             for p, (l, u) in zip(RIEMANN_PRIMES, logs)]},
        "scope": "fixed set n<=X; unrestricted bosonic occupation numbers; independent mode perturbations with Euclidean norm",
    }
    require((len(states), pair_count, lower_n, upper_n) ==
            (706, 248865, 2**53, 191**7), "Unexpected finite Riemann-gas record")
    return certificate, [dict(n=n, a_2=a[0], a_127=a[1], a_191=a[2]) for n, a in states]


def chemical_case(name, k, half_width, q, radius):
    k, half_width, q, radius = map(F, (k, half_width, q, radius))
    kmin, kmax = k-half_width, k+half_width
    require(kmin > 0 and radius >= 0, "Invalid uncertainty set")
    dmin = log_fraction_bounds(q/kmax)[0]
    dmax = log_fraction_bounds(q/kmin)[1]
    nominal = log_fraction_bounds(q/k)
    root_lo, root_hi = sqrt_fraction_bounds(F(2), 45)
    lower, upper = dmin-root_hi*radius, dmax+root_hi*radius
    status = "reverse_favored" if lower > 0 else "forward_favored" if upper < 0 else "uncertain"
    if nominal[0] > 0:
        nominal_distance = (nominal[0]/root_hi, nominal[1]/root_lo)
    elif nominal[1] < 0:
        nominal_distance = (-nominal[1]/root_hi, -nominal[0]/root_lo)
    else:
        nominal_distance = (F(0), max(abs(x) for x in nominal)/root_lo)
    robust_radius = dmin/root_hi if dmin > 0 else -dmax/root_hi if dmax < 0 else F(0)
    return dict(reaction=name, temperature_K="298.15", Q_illustrative=str(q),
                K_reported=str(k), K_half_width_reported=str(half_width),
                K_scenario_min=str(kmin), K_scenario_max=str(kmax),
                log_activity_radius=str(radius),
                D_lower=decimal_bound(lower), D_upper=decimal_bound(upper, ROUND_CEILING),
                nominal_distance_lower=decimal_bound(nominal_distance[0]),
                nominal_distance_upper=decimal_bound(nominal_distance[1], ROUND_CEILING),
                guaranteed_radius_lower_for_K_scenario=decimal_bound(robust_radius),
                direction=status)


def chemical_experiment():
    return [chemical_case(name, k, width, q, radius)
            for name, k, width, q in (
                ("G6P2-_to_F6P2-", "0.285", "0.004", "0.300"),
                ("M6P2-_to_F6P2-", "0.99", "0.05", "1.000"))
            for radius in ("0", "0.02", "0.03")]


def write_tsv(path, rows):
    with path.open("w", encoding="utf-8", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=list(rows[0]), delimiter="\t", lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)


def timing_diagnostics(repeats=5):
    rows = []
    for budget in BUDGETS:
        generation = {"classical_all": [], "greedy_subset": []}
        scoring = {"classical_all": [], "greedy_subset": []}
        for repeat in range(repeats):
            for name in ("classical_all", "greedy_subset"):
                start = time.perf_counter_ns()
                candidates, _ = classical_candidates(budget)
                if name == "greedy_subset":
                    offsets, _ = greedy_offsets((budget-1)//2)
                    indices = {2*g+1 for g in offsets}
                    candidates = [c for c in candidates if c.sigma in indices]
                generation[name].append(time.perf_counter_ns()-start)
                start = time.perf_counter_ns()
                for _, target in TARGETS:
                    best_candidate(candidates, target)
                scoring[name].append(time.perf_counter_ns()-start)
        for name in generation:
            rows.append(dict(budget=budget, strategy=name,
                             median_generation_ns=statistics.median(generation[name]),
                             median_scoring_46_targets_ns=statistics.median(scoring[name]),
                             generation_samples_ns=generation[name],
                             scoring_samples_ns=scoring[name]))
    return {"diagnostic_only": True, "python": sys.version,
            "platform": platform.platform(), "repeats": repeats, "rows": rows}


def registry_svg(geometry):
    """Exact-coordinate construction, displayed as an unrelaxed 2D schematic."""
    sto = geometry["sto"]
    v, w = sto["primitive_basis"]
    c, s, n = sto["cos_numerator"], sto["sin_numerator"], sto["sigma"]
    corners = [(0, 0), tuple(v), (v[0]+w[0], v[1]+w[1]), tuple(w)]
    scale, x0, y0 = 34, 82, 285

    def xy(point):
        return x0+float(point[0])*scale, y0-float(point[1])*scale

    def circle(point, radius, fill, stroke, opacity=1):
        x, y = xy(point)
        return f'<circle cx="{x:.3f}" cy="{y:.3f}" r="{radius}" fill="{fill}" stroke="{stroke}" opacity="{opacity}"/>'

    points = " ".join(f"{x:.3f},{y:.3f}" for x, y in map(xy, corners))
    parts = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 700 560" role="img" aria-labelledby="title desc">',
             '<title id="title">Ideale Sigma-61-Zelle mit exakten atomaren Projektionen</title>',
             '<desc id="desc">Starre quadratische Gitter bei positiver Drehung 10,3888578 Grad. Die primitive Zelle hat die Basis (6,-5),(5,6). Sr-, Ti- und O-Koinzidenzen werden rational geprüft. Keine Relaxation, Bindungen oder Ladungen.</desc>',
             '<rect width="700" height="560" fill="#fff"/>',
             '<style>text{font-family:system-ui,sans-serif;fill:#152d38}.heading{font-size:20px;font-weight:700}.label{font-size:12px}.small{font-size:12px;fill:#48616b}</style>',
             '<text class="heading" x="32" y="32">SrTiO₃: ideale Projektion, Σ = 61</text>',
             '<text class="small" x="32" y="56">R = [[60,−11],[11,60]] / 61 · θ = 10,3888578°</text>',
             f'<defs><clipPath id="cell"><polygon points="{points}"/></clipPath></defs>',
             f'<polygon points="{points}" fill="#f4f8fa" stroke="#193e50" stroke-width="2"/>',
             '<g clip-path="url(#cell)">']
    colors = {"Sr": "#a15a20", "Ti": "#296aa5", "O_planar": "#b74a57"}
    for i in range(-12, 17):
        for j in range(-12, 17):
            for species, sites in PROJECTED_BASIS.items():
                if species == "O_apical":
                    continue
                radius = 3.1 if species != "O_planar" else 1.9
                for bx, by in sites:
                    point = (F(i)+bx, F(j)+by)
                    parts.append(circle(point, radius, colors[species], "none", .75))
                    rotated = (F(c*point[0]-s*point[1], n), F(s*point[0]+c*point[1], n))
                    parts.append(circle(rotated, radius+0.65, "none", colors[species], .65))
    parts.append('</g>')
    for row in geometry["registry"]["representatives"]:
        point = (F(row["x"]), F(row["y"]))
        x, y = xy(point)
        label = {"Sr_CSL": "Sr-CSL", "Ti_CSL": "Ti-CSL", "O_CSL": "O-CSL",
                 "non_CSL_illustration": "non-CSL*"}[row["registry"]]
        parts.append(circle(point, 9, "none", "#101e26"))
        parts.append(f'<text class="label" x="{x+13:.2f}" y="{y-11:.2f}">{label}</text>')
    for index, (species, color) in enumerate(colors.items()):
        y = 120+32*index
        parts.append(f'<circle cx="530" cy="{y}" r="4" fill="{color}"/><text class="label" x="545" y="{y+4}">{species.replace("_planar", " (planar)")}</text>')
    parts.extend(['<text class="small" x="510" y="245">voll: unteres Gitter</text>',
                  '<text class="small" x="510" y="266">Ring: gedrehtes Gitter</text>',
                  '<text class="small" x="32" y="520">* Selbst gewählter unterer Ti-Platz ohne senkrechte Koinzidenz; keine publizierte Position.</text>',
                  '<text class="small" x="32" y="542">O apikal liegt in einer anderen Höhe; aus der Projektion folgt keine 3D-Koordination.</text>',
                  '</svg>'])
    return "\n".join(parts)+"\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parent)
    parser.add_argument("--skip-timings", action="store_true")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    csl, csl_rows, candidates = csl_experiment()
    geometry = geometry_experiment()
    riemann, states = riemann_experiment()
    chemistry = chemical_experiment()
    results = {"schema_version": 1, "csl": csl, "geometry": geometry,
               "riemann_gas": riemann, "chemistry": chemistry}
    (args.output/"results.json").write_text(json.dumps(results, indent=2, ensure_ascii=False)+"\n", encoding="utf-8")
    write_tsv(args.output/"csl_summary.tsv", csl["summary"])
    write_tsv(args.output/"csl_comparison.tsv", csl_rows)
    write_tsv(args.output/"csl_candidates.tsv", candidates)
    write_tsv(args.output/"riemann_states.tsv", states)
    write_tsv(args.output/"chemical_scenarios.tsv", chemistry)
    write_tsv(args.output/"registry.tsv", geometry["registry"]["representatives"])
    (args.output/"registry.svg").write_text(registry_svg(geometry), encoding="utf-8")
    if not args.skip_timings:
        (args.output/"timings.json").write_text(json.dumps(timing_diagnostics(), indent=2)+"\n", encoding="utf-8")
    counts_485 = {row["strategy"]: row["index_count"]
                  for row in csl["summary"] if row["budget"] == 485}
    print(json.dumps({"classical_indices_485": counts_485["classical_all"],
                      "greedy_indices_485": counts_485["greedy_subset"],
                      "riemann_states": riemann["state_count"],
                      "certified_pairs": riemann["pair_count"],
                      "radius_lower": riemann["radius_lower"],
                      "radius_upper": riemann["radius_upper"],
                      "chemistry_directions": [row["direction"] for row in chemistry]}, indent=2))


if __name__ == "__main__":
    main()
