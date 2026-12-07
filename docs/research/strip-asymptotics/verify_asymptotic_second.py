"""Verify the second correction symbolically for every fixed height m >= 2."""
import sympy as sp

m, n = sp.symbols("m n", positive=True, integer=True)


def equal(left, right, message):
    if sp.cancel(left - right) != 0:
        raise ArithmeticError(message)


def first_two_in_inverse_n(ratio):
    """Expand a proper rational function with zero constant term at infinity."""
    top, bottom = map(lambda value: sp.Poly(value, n), sp.fraction(sp.cancel(ratio)))
    degree = bottom.degree()
    if top.degree() >= degree:
        raise ArithmeticError("expected vanishing constant at infinity")
    leading = bottom.LC()
    first = top.nth(degree - 1) / leading
    numerator = top.nth(degree - 2) if degree >= 2 else sp.S.Zero
    second = (numerator - first * bottom.nth(degree - 1)) / leading
    return sp.factor(first), sp.factor(second)


def empty_log_coefficient(power):
    i, j, h = sp.symbols("i j h", integer=True)
    singles = sp.summation((i + 1)**power, (i, 0, m - 1))
    binomials = sp.summation(sp.summation(h**power, (h, 2, i + 1)), (i, 0, m - 1))
    pairs = sp.summation(sp.summation(((2 + i + j) / 2)**power, (i, 0, j - 1)), (j, 0, m - 1))
    return sp.factor((-m - binomials + 2 * singles + 2 * pairs) / power)


# These are J_(1), J_(2), J_(1,1) divided by J_empty in the chamber product.
j1 = m * (2*n - m - 1) / (2 * (n - m - 1))
j2 = m*(m+1) * (2*n - m - 1) * (2*n - m - 2) / (4 * (n - m - 2) * (2*n - 2*m - 1))
j11 = m*(m-1) * (2*n - m) * (2*n - m - 1) / (4 * (n - m - 1) * (2*n - 2*m - 1))

# The binomial change of basis and normalization of the three nonconstant terms.
i1 = j1 - m
i2 = j2 - (m + 1)*j1 + m*(m + 1)/2
i11 = j11 - (m - 1)*j1 + m*(m - 1)/2
q1 = (n - m - 1)/m
q2 = (n - m - 1)*(n - m - 2)/(m*(m + 1))
q11 = (n - m)*(n - m - 1)/(m*(m - 1))
corrections = [first_two_in_inverse_n(term)
               for term in (-q1*i1**2, q2*i2**2, q11*i11**2)]
b1, b2 = (sum(column) for column in zip(*corrections))
equal(b1, -m*(m + 1)**2/4, "first chamber correction")
equal(b2, m**2*(m - 1)*(m + 1)*(m + 2)**2/32, "second chamber correction")

u1 = empty_log_coefficient(1) + (1/m - m)/12
u2 = empty_log_coefficient(2) + u1**2/2
equal(u1 + b1, (m**2 - 1)**2/(12*m), "published first coefficient")
equal(u2 + u1*b1 + b2, (m**2 - 1)*(m**6 + 3*m**2 - 1)/(288*m**2), "second coefficient")
print("Symbolic identity in m verified for both relative corrections")
