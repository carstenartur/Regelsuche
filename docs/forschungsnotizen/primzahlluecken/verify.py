#!/usr/bin/env python3
"""Certify the finite computations in The least recurring prime gap, using integers only."""

from decimal import Decimal, localcontext
from fractions import Fraction
from math import gcd, isqrt


def require(truth, message):
    if not truth:
        raise ValueError(message)


def small_primes(upper):
    return [p for p in range(2, upper + 1)
            if all(p % k != 0 for k in range(2, isqrt(p) + 1))]


def greedy_spaced(limit):
    """Use finite admissibility: only prime moduli ≤ the trial size can obstruct."""
    accepted = [0]
    primes = small_primes(limit // 4 + 1)
    for h in range(4, limit + 1, 2):
        if h - accepted[-1] < 4:
            continue
        trial = accepted + [h]
        if all(len({x % p for x in trial}) < p for p in primes if p <= len(trial)):
            accepted.append(h)
    return accepted


def negative_log_bounds(x, terms=25):
    """For 0<x<1, use twice the positive atanh series and a geometric tail."""
    t = (1 - x) / (1 + x)
    lo = 2 * sum(t**(2*k + 1) / (2*k + 1) for k in range(terms))
    return lo, lo + 2 * t**(2*terms + 1) / ((2*terms + 1) * (1 - t*t))


def check_ceiling_example():
    # n=2 means that the coprime terms start at q=5 and omit multiples of 2 and 3.
    cutoff = 64
    for exponent, ceiling in ((2, 4), (3, 5)):
        partial = sum(Fraction(1, m**exponent) for m in range(5, cutoff + 1)
                      if gcd(m, 6) == 1)
        # Enlarge the omitted tail to every integer > cutoff and integrate t^(-s).
        upper = partial + Fraction(1, (exponent - 1) * cutoff**(exponent - 1))
        require(Fraction(1, ceiling**exponent) < partial, 'lower coprime sum')
        require(upper < Fraction(1, (ceiling - 1)**exponent), 'upper coprime sum')
    print('n=2, q=5: ceiling 4 at s=2; ceiling 5 at s=3')


def check_greedy():
    terms = greedy_spaced(256)
    require(terms[:11] == [0, 4, 10, 16, 22, 30, 34, 42, 46, 52, 60], 'initial offsets')
    require(len(terms) == 39 and terms[-1] == 252, 'prefix through 256')
    x = Fraction(3, 4)
    require(sum(x**(h+1) for h in terms[:4]) == Fraction(17816499651, 17179869184), 'four terms')
    require(x*x/(1-x**4) == Fraction(144, 175), 'dominance factor')
    lo, hi = map(Fraction, ['0.7383043748618355', '0.7383043748618356'])
    tail = lo**259 / (1-lo*lo)  # all even offsets h ≥ 258, each contributes x^(h+1)
    require(sum(lo**(h+1) for h in terms) + tail < 1, 'lower argument')
    require(sum(hi**(h+1) for h in terms) > 1, 'upper argument')
    left, right = '0.30339910734628192908', '0.30339910734628206453'
    require(Fraction(left) < negative_log_bounds(hi)[0], 'lower greedy exponent')
    require(negative_log_bounds(lo)[1] < Fraction(right), 'upper greedy exponent')
    print(f'G4: {len(terms)} offsets through 256; {left} < b < {right}')


def exp_polynomial(y, degree):
    """Taylor's theorem bounds exp(-y) from below at odd and above at even degree."""
    term = total = Fraction(1)
    for k in range(1, degree+1):
        term *= -y / k
        total += term
    return total


def check_bracket(j, lo, hi):
    require(exp_polynomial(lo, 39) + exp_polynomial(j*lo, 39) > 1, f'a({j}) below enclosure')
    require(exp_polynomial(hi, 40) + exp_polynomial(j*hi, 40) < 1, f'a({j}) above enclosure')


def a_interval(j, digits):
    # Decimal bisection proposes endpoints only. The rational checks certify both signs.
    with localcontext() as ctx:
        ctx.prec = digits + 15
        a, b = Decimal(0), Decimal(1)
        for _ in range(4*(digits+3)):
            t = (a+b)/2
            if (-t).exp() + (-j*t).exp() > 1:
                a = t
            else:
                b = t
        unit = 10**digits
        k = int(a*unit)
    lo, hi = Fraction(k, unit), Fraction(k+1, unit)
    check_bracket(j, lo, hi)
    return lo, hi


def main():
    check_ceiling_example()
    check_greedy()
    intervals = {j: a_interval(j, 8) for j in range(2, 248)}
    lower_gap = min(intervals[d+1][0] - intervals[d+2][1] for d in range(2, 246, 2))
    require(lower_gap == Fraction(5478, 10**8), 'separation over the 123 bands')
    require(lower_gap > Fraction(1, 20000), 'requested tolerance')
    for d, lower, upper in [(2, '0.382245', '0.481212'), (4, '0.281199', '0.322285'),
                            (6, '0.227472', '0.250914')]:
        require(Fraction(lower) < intervals[d+1][0] and intervals[d][1] < Fraction(upper), 'band table')
    for j,left,right in [(177, '0.02170167756807772614', '0.02170167756807772615'),
                         (247, '0.01662100101799476452', '0.01662100101799476453')]:
        check_bracket(j, Fraction(left), Fraction(right))
        print(f'{left} < a({j}) < {right}')
    print('123 bands; adjacent distance > 0.00005478 > 1/20000')


if __name__ == '__main__':
    main()
