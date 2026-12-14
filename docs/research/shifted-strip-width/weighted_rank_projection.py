"""Exact polynomial endpoint weights in the paired rank-sign integral.

This extends the existing proof projector, rather than evaluating sample data.
Coefficients live in the field supplied by q (fractions or rational functions).
The imports are the unchanged source at Regelsuche f7f57246.
"""

from collections import defaultdict
from functools import cache
from fractions import Fraction

from strip_source_projection import matching_expansion, multiply, plus


def project_rank(height, lower_rank, upper_distance, q):
    """Project integral s(x)s(y) prod x^(a-1)(y-x)^q(1-y)^(b-1).

    Here a=lower_rank, b=upper_distance, n=q+a+b. The density normalizer
    [n! / ((a-1)! q! (b-1)!)]**height is not included.
    """
    if any(not isinstance(v, int) or v < 1
           for v in (height, lower_rank, upper_distance)):
        raise ValueError("height and both rank distances must be positive integers")
    if isinstance(q, int):
        q = Fraction(q)
    one = q * 0 + 1
    zero = q * 0

    def scaled(terms, coefficient):
        return {key: coefficient * value for key, value in terms.items()
                if coefficient * value}

    @cache
    def reduce_edges(excess):
        """The proven Stokes reduction with arbitrary nonnegative excesses."""
        length = len(excess)
        if length == 1 or (length % 2 and not any(excess)):
            return {(length,): one}
        result = defaultdict(lambda: zero)
        if length % 2:
            j = next(i for i, exponent in enumerate(excess) if exponent)
            before = list(excess)
            before[j] -= 1
            factor = (-1)**j * (q + excess[j])
            for key, value in reduce_edges(tuple(before)).items():
                result[key] += factor * value
            cuts = [i for i in range(1, length)
                    if (i <= j and i % 2) or (i > j and i % 2 == 0)]
        else:
            cuts = range(1, length, 2)
        for i in cuts:
            for a, va in reduce_edges(excess[:i]).items():
                for b, vb in reduce_edges(excess[i:]).items():
                    result[tuple(sorted(a + b))] += va * vb
        denominator = length * q + sum(excess) + length - 1
        return {key: value / denominator for key, value in result.items() if value}

    @cache
    def anchored_weight(weights):
        length = len(weights) - 1
        terms = {(0,) * length: 1}
        # z_i = g_1-g_2+...+(-1)^(i-1)g_i on a path starting at zero.
        for i, (alpha, beta) in enumerate(weights):
            for indices, exponent in ((range(i), alpha), (range(i,length), beta)):
                for _ in range(exponent):
                    next_terms = defaultdict(int)
                    for excess, coefficient in terms.items():
                        for j in indices:
                            changed = list(excess)
                            changed[j] += 1
                            next_terms[tuple(changed)] += coefficient * (-1)**j
                    terms = {key: value for key, value in next_terms.items() if value}
        result = {}
        for excess, coefficient in terms.items():
            plus(result, reduce_edges(excess), coefficient)
        return result

    @cache
    def resolve(edges, bottom, left, right, closed, weights):
        size = len(edges) if closed else len(edges) + 1
        if len(weights) != size:
            raise ArithmeticError("a vertex weight was lost during projection")
        kinds = [bottom]
        for edge in edges[:size-1]:
            kinds.append(kinds[-1] ^ (edge == "W"))
        fixed = set()
        if left:
            fixed.add(0)
        if right:
            fixed.add(size-1)
        # A Bernstein monomial is z^alpha (1-z)^beta.
        if any(weights[i][0 if kinds[i] else 1] for i in fixed):
            return {}
        if any(weights[i] != (0,0) for i in fixed):
            weights = tuple((0,0) if i in fixed else exponent
                            for i, exponent in enumerate(weights))
            return resolve(edges, bottom, left, right, closed, weights)
        if not edges:
            if fixed:
                return {(): one}
            alpha,beta = weights[0]
            value = one / (alpha+beta+1)
            for j in range(1,alpha+1):
                value *= Fraction(j,beta+j)
            return {(): value}
        if left and edges[0] == "S":
            return scaled(resolve(edges[1:], bottom, False, right, False,
                                  weights[1:]), 1 if bottom else -1)
        if right and edges[-1] == "S":
            return scaled(resolve(edges[:-1], bottom, left, False, False,
                                  weights[:-1]), -1 if kinds[-1] else 1)
        count = edges.count("W")
        if not closed and left and right and "S" not in edges and count % 2:
            return anchored_weight(weights if bottom else weights[::-1])

        upper = {i for i in fixed if not kinds[i]}
        change = True
        while change:
            change = False
            for i, edge in enumerate(edges):
                j = (i+1) % size
                if edge == "W" and (i in upper) != (j in upper):
                    upper.update((i, j))
                    change = True

        result = {}
        for i in range(size):
            center = int(i in upper)
            outward = center if kinds[i] else 1-center
            if i in fixed or not outward:
                continue
            if weights[i][0 if kinds[i] else 1]:
                continue
            boundary_weights = tuple((0,0) if j == i else value
                                     for j, value in enumerate(weights))
            if closed:
                seq = edges[i:] + edges[:i]
                rotated = boundary_weights[i:] + boundary_weights[:i] + ((0,0),)
                piece = resolve(seq, kinds[i], True, True, False, rotated)
            elif i == 0:
                piece = resolve(edges, bottom, True, right, False, boundary_weights)
            elif i == size-1:
                piece = resolve(edges, bottom, left, True, False, boundary_weights)
            else:
                piece = multiply(
                    resolve(edges[:i], bottom, left, True, False, boundary_weights[:i+1]),
                    resolve(edges[i:], kinds[i], True, right, False, boundary_weights[i:]))
            plus(result, piece, 1)
        for i, edge in enumerate(edges):
            if edge != "S":
                continue
            j = (i+1) % size
            coefficient = 2 * (int(j in upper) - int(i in upper))
            if coefficient:
                if closed:
                    raise ArithmeticError("an unanchored cycle has no comparison flux")
                merged_weight = tuple(a+b for a,b in zip(weights[i],weights[j]))
                merged = weights[:i] + (merged_weight,) + weights[j+1:]
                piece = resolve(edges[:i] + edges[i+1:], bottom,
                                left, right, False, merged)
                plus(result, piece, coefficient)
        # V_i=z_i-c_i: after transferring to the right, the derivative
        # contributes alpha*c_i and beta*(1-c_i), both nonnegative.
        for i,(alpha,beta) in enumerate(weights):
            component_index = 0 if i in upper else 1
            coefficient = alpha if i in upper else beta
            if coefficient:
                lower = list(weights)
                changed = list(lower[i])
                changed[component_index] -= 1
                lower[i] = tuple(changed)
                plus(result, resolve(edges, bottom, left, right, closed, tuple(lower)),
                     coefficient)
        diagonal = size-len(fixed) + count*q + sum(sum(pair) for pair in weights)
        return {key: value/diagonal for key, value in result.items() if value}

    @cache
    def component(edges, closed):
        size = len(edges) if closed else len(edges)+1
        kinds = [True]
        for edge in edges[:size-1]:
            kinds.append(kinds[-1] ^ (edge == "W"))
        weights = tuple((lower_rank-1,0) if bottom else (0,upper_distance-1)
                        for bottom in kinds)
        return resolve(edges, True, False, False, closed, weights)

    output = {}
    for (open_length, cycles), multiplicity in matching_expansion(height).items():
        term = (component("WS"*(open_length-1)+"W", False)
                if open_length else {(): one})
        for length in cycles:
            term = multiply(term, component("WS"*length, True))
        plus(output, term, multiplicity)
    return output


def refinement_closure(support):
    """All odd partitions generated by successive three-part refinements."""
    reached = {tuple(sorted(parts)) for parts in support}
    if not reached:
        return frozenset()
    weights = {sum(parts) for parts in reached}
    if len(weights) != 1 or any(part <= 0 or part % 2 == 0
                               for parts in reached for part in parts):
        raise ValueError("support must consist of odd partitions of one weight")
    todo = list(reached)
    while todo:
        parts = todo.pop()
        for i, part in enumerate(parts):
            for a in range(1, part-1, 2):
                for b in range(a, part-a, 2):
                    c = part-a-b
                    if c < b:
                        continue
                    child = tuple(sorted(parts[:i] + parts[i+1:] + (a, b, c)))
                    if child not in reached:
                        reached.add(child)
                        todo.append(child)
    return frozenset(reached)
