"""Project the paired rank-sign integral onto the odd zigzag-path moments."""
from collections import Counter
from functools import cache
from math import factorial
from fractions import Fraction


def even_partitions(total, least=2):
    if not total:
        yield ()
    for part in range(least, total+1, 2):
        for rest in even_partitions(total-part, part):
            yield (part,) + rest


def matching_expansion(height):
    """Signed matching multiplicities, grouped into even cycles and one possible open path."""
    if height < 1:
        raise ValueError("the height must be positive")
    result = {}
    open_lengths = range(1, height+1, 2) if height % 2 else (0,)
    for open_length in open_lengths:
        for cycles in even_partitions(height-open_length):
            symmetry = 1
            for length, count in Counter(cycles).items():
                symmetry *= length**count * factorial(count)
            result[open_length, cycles] = (-1)**len(cycles) * factorial(height) // symmetry
    return result


def plus(result, other, factor):
    for key, value in other.items():
        new = result.get(key, 0) + factor * value
        if new:
            result[key] = new
        elif key in result:
            del result[key]


def multiply(first, second):
    result = {}
    for a, x in first.items():
        for b, y in second.items():
            key = tuple(sorted(a+b))
            result[key] = result.get(key, 0) + x*y
    return {key:value for key,value in result.items() if value}


def project(height, q):
    """Expand the unnormalized integral of the two rank signs, with q=n-2.

    Each string follows a component of the two matchings. W is a positive
    interval factor, directed from bottom to top, whereas S means the sign
    of next minus previous coordinate. A bottom anchor is zero, a top anchor one.
    """
    if isinstance(q, int):
        q = Fraction(q)
    one = q*0+1

    def scaled(terms, coefficient):
        return {key:coefficient*value for key,value in terms.items()}

    @cache
    def resolve(edges, bottom, left, right, closed):
        if not edges:
            return {():one}
        # A sign next to an anchored coordinate has a constant value a.e.
        if left and edges[0] == 'S':
            return scaled(resolve(edges[1:], bottom, False, right, False), 1 if bottom else -1)
        if right and edges[-1] == 'S':
            end_bottom = bottom ^ (edges.count('W') % 2)
            return scaled(resolve(edges[:-1], bottom, left, False, False), -1 if end_bottom else 1)
        # Reversing the traversal changes one sign per S. Reflection z -> 1-z
        # also changes every S, and lets the canonical path start at a bottom.
        if not bottom:
            return scaled(resolve(edges, True, left, right, closed), (-1)**edges.count('S'))
        if not closed:
            rev = edges[::-1]
            end_bottom = bool(bottom ^ (edges.count('W') % 2))
            if (rev, right, left) < (edges, left, right):
                return scaled(resolve(rev, end_bottom, right, left, False), (-1)**edges.count('S'))
        count = edges.count('W')
        if not closed and left and right and 'S' not in edges and count % 2:
            return {(count,):one}

        size = len(edges) if closed else len(edges)+1
        kinds = [bottom]
        for edge in edges[:size-1]:
            kinds.append(kinds[-1] ^ (edge == 'W'))
        fixed = set()
        if left:
            fixed.add(0)
        if right:
            fixed.add(size-1)
        # The W-components carrying an upper anchor are dilated about 1,
        # all others about 0. No proper subchain with two opposed anchors
        # can survive here because all sign edges have free endpoints.
        upper = {i for i in fixed if not kinds[i]}
        change = True
        while change:
            change = False
            for i, edge in enumerate(edges):
                j=(i+1) % size
                if edge == 'W' and (i in upper) != (j in upper):
                    upper.update((i,j))
                    change=True

        result = {}
        for i in range(size):
            # At a bottom the outward flux is c, at a top it is 1-c.
            center = int(i in upper)
            outward_flux = center if kinds[i] else 1-center
            if i in fixed or not outward_flux:
                continue
            if closed:
                seq = edges[i:] + edges[:i]
                piece = resolve(seq, kinds[i], True, True, False)
            elif i == 0:
                piece = resolve(edges, bottom, True, right, False)
            elif i == size-1:
                piece = resolve(edges, bottom, left, True, False)
            else:
                piece = multiply(resolve(edges[:i], bottom, left, True, False),
                                 resolve(edges[i:], kinds[i], True, right, False))
            plus(result, piece, 1)
        for i, edge in enumerate(edges):
            if edge != 'S':
                continue
            j = (i+1) % size
            # Minus the distributional derivative of sign(z_j-z_i).
            coefficient = 2*(int(j in upper)-int(i in upper))
            if coefficient:
                piece = resolve(edges[:i]+edges[i+1:], bottom, left, right, closed)
                plus(result, piece, coefficient)
        diagonal = size-len(fixed)+count*q
        return {key:value/diagonal for key,value in result.items()}

    output = {}
    for (open_length, cycle_sizes), multiplicity in matching_expansion(height).items():
        term = (resolve('WS'*(open_length-1)+'W', True, False, False, False)
                if open_length else {():one})
        for size in cycle_sizes:
            term = multiply(term, resolve('WS'*size, True, False, False, True))
        plus(output, term, multiplicity)
    return output
