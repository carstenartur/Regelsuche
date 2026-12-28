"""Independent finite-displacement test against the scalar Kepler equation."""
from itertools import product
from math import cos, factorial, fsum, pi, prod, sin, sqrt
from pathlib import Path
import sys

def anomaly(a, eccentricity, residual):
    mean = (pi/2) / sqrt(a**3) + residual
    angle = mean
    for _ in range(12):
        angle -= (angle-eccentricity*sin(angle)-mean) / (1-eccentricity*cos(angle))
    assert abs(angle-eccentricity*sin(angle)-mean) <= 1e-14
    return angle

for path in sys.argv[1:]:
    terms = {}
    for line in Path(path).read_text().splitlines():
        family, *fields = line.split()
        if family == "kepler":
            p = tuple(map(int, fields[:3]))
            terms[p] = [float(fields[j])/prod(map(factorial,p)) for j in (8,11)]
    assert len(terms) == 165
    origin = anomaly(1,0.5,0)
    for radius in (0.01,0.025,0.05):
        errors = [[],[]]
        for x,y,z in product((-radius,-radius/2,0,radius/2,radius), repeat=3):
            target = anomaly(1+x,0.5+y,z)
            for i in range(2):
                predicted = origin + fsum(c[i]*x**a*y**b*z**d for (a,b,d),c in terms.items())
                errors[i].append(abs(predicted-target))
        print(Path(path).name, 'radius', radius, 'samples', len(errors[0]),
              'max abs rad (reference, candidate)', *(f'{max(e):.8e}' for e in errors))
        assert max(errors[1]) <= max(errors[0])+2e-14
