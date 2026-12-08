"""Independent reduction by oriented half-chambers, with the original x<y power kernels."""

from itertools import product
from functools import cache
from pathlib import Path
from math import factorial, prod, comb
from fractions import Fraction
import argparse
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
from ratpoly import Rat, x

ONE = {(): Rat(1)}


def add(a, p, c):
    v = a.get(p, 0) + c
    if v:
        a[p] = v
    else:
        a.pop(p, None)


def product_vectors(a, b):
    result = {}
    for p, c in a.items():
        for q, d in b.items():
            add(result, tuple(sorted(p + q)), c * d)
    return result


def canonical_component(labels, edges, group, adj):
    starts = [i for i in group if len(adj[i]) < 2] or group
    candidates = []
    loop = len(starts) > 0 and all(len(adj[v]) == 2 for v in group)
    for start in starts:
        for first in adj[start]:
            nodes = []
            arc = []
            current = start
            next_edge = first
            while True:
                nodes.append(labels[current])
                kind, u, v = edges[next_edge]
                arc.append(0 if kind == 0 else (1 if u == current else 2))
                nxt = v if u == current else u
                if loop and nxt == start:
                    break
                options = [eid for eid in adj[nxt] if eid != next_edge]
                if not options:
                    nodes.append(labels[nxt])
                    break
                current = nxt
                next_edge = options[0]
            candidates.append(("".join(nodes), tuple(arc)))
    return min(candidates)


def normalized(labels, edges):
    """Cut the chain at fixed vertices and discard half-chambers of zero volume.

    A W edge joins an x vertex to a y vertex and carries (y-x)^q. A directed
    order edge a -> b restricts z_a < z_b. A W edge with both endpoints
    fixed contributes J_1 = 1, which we retain in the partition label.
    """
    active = []
    used = set()
    units = 0
    labels = labels.copy()
    for kind, u, v in edges:
        l, r = labels[u], labels[v]
        if kind == 1:
            if l == "1" or r == "0":
                return None
            if l == "0" or r == "1":
                continue
        elif l in "01" and r in "01":
            if l == r:
                return None
            units += 1
            continue

        def split(i):
            if labels[i] not in "01":
                return i
            if i not in used:
                used.add(i)
                return i
            labels.append(labels[i])
            return len(labels) - 1

        active.append((kind, split(u), split(v)))
    adj = {}
    for i, (_, a, b) in enumerate(active):
        adj.setdefault(a, []).append(i)
        adj.setdefault(b, []).append(i)
    groups = []
    for a in list(adj):
        if not adj[a]:
            continue
        stack = [a]
        seen = {a}
        while stack:
            i = stack.pop()
            for e in adj[i]:
                _, u, v = active[e]
                j = v if u == i else u
                if j not in seen:
                    seen.add(j)
                    stack.append(j)
        groups.append(canonical_component(labels, active, seen, adj))
        for i in seen:
            adj[i] = []
    return units, tuple(sorted(groups))


@cache
def evaluate_normalized(data):
    if data is None:
        return {}
    units, groups = data
    out = {(1,) * units: Rat(1)}
    for g in groups:
        out = product_vectors(out, evaluate(g))
    return out


@cache
def evaluate(state):
    """Apply the divergence identity on an ordinary oriented chamber.

    The centre is inherited from the pinned endpoint of each component of
    the W-only graph. Components without a pin use zero. A component with
    both distinct anchors is an odd fence and no longer requires reduction.
    """
    kinds, types = state
    nodes = list(kinds)
    n = len(nodes)
    edges = []
    for j, f in enumerate(types):
        k = (j + 1) % n
        edges.append((0, j, k) if f == 0 else (1, j, k) if f == 1 else (1, k, j))
    # Connected by W after dropping all comparison edges.
    group = list(range(n))

    def root(i):
        while i != group[i]:
            i = group[i]
        return i

    for t, i, j in edges:
        if t == 0:
            group[root(i)] = root(j)
    anchors = {}
    for i, s in enumerate(nodes):
        if s in "01":
            anchors.setdefault(root(i), set()).add(int(s))
    if any(len(a) > 1 for a in anchors.values()):
        if any(t for t, _, _ in edges) or len(anchors) != 1 or len(edges) % 2 != 1:
            raise ValueError(f"not an odd terminal path: {state}")
        return {(len(edges),): Rat(1)}
    centres = [next(iter(anchors.get(root(i), {0}))) for i in range(n)]
    d = sum(s not in "01" for s in nodes)
    k = sum(t == 0 for t, _, _ in edges)
    values = {}

    def plus(labels, arcs, sgn):
        for part, c in evaluate_normalized(normalized(labels, arcs)).items():
            add(values, part, sgn * c)

    for i, s in enumerate(nodes):
        if (s == "y" and centres[i] == 0) or (s == "x" and centres[i] == 1):
            labels = nodes.copy()
            labels[i] = "1" if s == "y" else "0"
            plus(labels, edges, 1)
    for i, (typ, a, b) in enumerate(edges):
        if typ == 0 or centres[a] == centres[b]:
            continue
        if nodes[a] != nodes[b] or nodes[a] in "01":
            raise ArithmeticError("unexpected merging facet")
        more = [
            (t, a if u == b else u, a if v == b else v)
            for e, (t, u, v) in enumerate(edges)
            if e != i
        ]
        plus(nodes, more, centres[b] - centres[a])
    return {p: c / Rat([d, k]) for p, c in values.items()}


def matchings(nodes):
    if not nodes:
        yield (), 1
        return
    a = nodes[0]
    for j, b in enumerate(nodes[1:], 1):
        for rest, sign in matchings(nodes[1:j] + nodes[j + 1 :]):
            yield ((a, b),) + rest, sign * (-1) ** (j - 1)


def signed_component(m, first, second):
    """Sum 2^m ordinary chambers after grouping by canonical connected components."""
    nodes = ["x"] * m + ["y"] * m
    weights = [(0, i, i + m) for i in range(m)]
    pairs = list(first) + [(i + m, j + m) for i, j in second]
    profiles = {}
    for orientation in product((False, True), repeat=len(pairs)):
        edges = weights + [
            (1, b, a) if reverse else (1, a, b) for (a, b), reverse in zip(pairs, orientation)
        ]
        profile = normalized(nodes, edges)
        profiles[profile] = profiles.get(profile, 0) + (-1) ** sum(orientation)
    out = {}
    for profile, weight in profiles.items():
        if weight:
            for p, c in evaluate_normalized(profile).items():
                add(out, p, weight * c)
    return out


def cycle_pairs(size):
    return [(i, i + 1) for i in range(0, size, 2)], [
        (i + 1, (i + 2) % size) for i in range(0, size, 2)
    ]


def source(m):
    """Compute the symbolic source row on the independent odd integral basis.

    Pair one matching canonically. Relabel its partner by cycle sizes while
    tracking the sign of any reversed comparison. For odd m the dummy
    deletes two links, leaving one open path of odd size.
    """
    if not isinstance(m, int) or m < 1:
        raise ValueError("height must be a positive integer")
    total = m + m % 2
    pairs = list(matchings(tuple(range(total))))
    first = pairs[0][0]
    by_type = {}
    for second, sgn in pairs:
        partner = {a: b for u, v in second for a, b in ((u, v), (v, u))}
        left = {a: b for u, v in first for a, b in ((u, v), (v, u))}
        remaining = set(range(m))
        cycles = []
        orientation = 1
        if total != m:
            a = left[m]
            k = 1
            remaining.remove(a)
            while partner[a] != m:
                b = partner[a]
                c = left[b]
                orientation *= 1 if a < b else -1
                orientation *= 1 if b < c else -1
                remaining.remove(b)
                remaining.remove(c)
                a = c
                k += 2
            cycles.append(k)
        while remaining:
            a = min(remaining)
            start = a
            k = 0
            while True:
                b = left[a]
                c = partner[b]
                orientation *= 1 if a < b else -1
                orientation *= 1 if b < c else -1
                remaining.remove(a)
                remaining.remove(b)
                k += 2
                a = c
                if a == start:
                    break
            cycles.append(k)
        label = tuple(sorted(cycles))
        by_type[label] = by_type.get(label, 0) + sgn * orientation
    ct = {}
    for size in sorted({k for label in by_type for k in label}):
        if size % 2:
            real_x = [(i, i + 1) for i in range(1, size - 1, 2)]
            real_y = [(i, i + 1) for i in range(0, size - 1, 2)]
            ct[size] = signed_component(size, real_x, real_y)
        else:
            ct[size] = signed_component(size, *cycle_pairs(size))
    row = {}
    for label, coeff in by_type.items():
        acc = ONE
        for size in label:
            acc = product_vectors(acc, ct[size])
        for p, c in acc.items():
            add(row, p, len(pairs) * coeff * c)
    return row


def direct_j(k, q):
    # T(p)(x)=integral_0^x (x-y)^q p(1-y)dy; p(x)=x^q initially.
    p = [0] * q + [1]
    for _ in range(k - 1):
        shifted = [
            (-1) ** j * sum(comb(i, j) * p[i] for i in range(j, len(p))) for j in range(len(p))
        ]
        p = [0] * (q + 1) + [
            Fraction(v) / ((q + 1) * comb(i + q + 1, q + 1)) for i, v in enumerate(shifted)
        ]
    return sum(p)


def check(height):
    from strip_source_projection import project

    row = source(height)
    if row != project(height, Rat(x)):
        raise ArithmeticError("the two symbolic source projections disagree")
    print(f"Height {height}: all {len(row)} chamber coefficients agree over Q(q).")
    for n in range(3, 10):
        q = n - 2
        moments = {k: direct_j(k, q) for k in range(1, height + 1, 2)}
        chamber = sum(
            Fraction(int(c.p(q)), int(c.q(q))) * prod(moments[k] for k in word)
            for word, c in row.items()
        )
        count = chamber * factorial(height * n) / (factorial(height) * factorial(q) ** height)
        if count.denominator != 1:
            raise ArithmeticError(f"nonintegral count at width {n}")
        print(f"n={n}: {count}")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("height", type=int)
    check(cli.parse_args().height)
