"""Small opt-in dictionary of scaled Euclidean distance laws for the CAVA adapter."""
import numpy as np
from equations import predict


def pairings(columns, free):
    if not columns:
        if free == 0:
            yield (), ()
        return
    first, rest = columns[0], columns[1:]
    if free:
        for pairs, unused in pairings(rest, free - 1):
            yield pairs, (first,) + unused
    if len(rest) > free:
        for i, second in enumerate(rest):
            for pairs, unused in pairings(rest[:i] + rest[i+1:], free):
                yield ((first,second),) + pairs, unused


def distance_model(x, y, original):
    n, d = x.shape
    if not 2 <= d <= 9 or n < 48:
        return original
    with np.errstate(all='ignore'):
        baseline = np.linalg.norm(predict(original,x)-y)
        target = np.linalg.norm(y)
        if not np.isfinite(target) or target == 0 or baseline < 1e-10*target:
            return original
        # A structured replacement must explain both parts of the training set.
        fit = np.arange(n) % 4 != 0
        val = ~fit
        best = min(.02*target, 1.08*baseline)
        winner = original
        for free in range(d%2,min(d-2,3)+1,2):
            for pairs, unused in pairings(tuple(range(d)),free):
                r2 = sum((x[:,i]-x[:,j])**2 for i,j in pairs)
                factor = np.prod(x[:,unused],axis=1)
                for power in (.5,1.,-.5,-1.):
                    if power < 0 and np.any(r2==0):
                        continue
                    v = factor * np.power(r2,power)
                    scale = (v[fit] @ y[fit]) / (v[fit] @ v[fit])
                    if not np.isfinite(scale):
                        continue
                    residual = v*scale-y
                    error = np.linalg.norm(residual)
                    if not error < best or np.linalg.norm(residual[val]) > .025*np.linalg.norm(y[val]):
                        continue
                    terms = '+'.join(f'(x_{i}-x_{j})**2' for i,j in pairs)
                    radius = f'sqrt({terms})' if abs(power)==.5 else f'({terms})'
                    numerator = '*'.join([repr(float(scale))]+[f'x_{i}' for i in unused])
                    candidate = numerator + ('*' if power>0 else '/') + radius
                    if np.isfinite(predict(candidate,x)).all():
                        best,winner = error,candidate
        return winner
