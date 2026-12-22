"""Fresh coordinate permutations and nonradial controls. Neither references nor
external examples are passed to distance_model."""
import numpy as np
from distance import distance_model, predict

rng = np.random.default_rng(8327001)
for family in ('distance','inverse','product','other'):
    good = 0
    replaced = 0
    for i in range(16):
        d = 2 * (1 + i % 3)
        p = i % 4 if family == 'product' else 0
        x = rng.uniform(.25, 2, size=(320,d+p))
        r2 = np.sum((x[:,:d:2] - x[:,1:d:2])**2,axis=1)
        if family == 'other':
            y = np.sin(x[:,0]) + 3*x[:,1]
        elif family == 'inverse':
            y = 2.5 / np.sqrt(r2)
        else:
            y = 1.7 * np.prod(x[:,d:],axis=1) * np.sqrt(r2)
        x = x[:,rng.permutation(d+p)]
        noisy = y[:160] * (1+rng.normal(0,.005,160))
        f = distance_model(x[:160],noisy,'0.5')
        replaced += f != '0.5'
        values = predict(f,x[160:])
        good += int(np.linalg.norm(values-y[160:]) < .02*np.linalg.norm(y[160:]))
    print(family, replaced, good)
    if family == 'other':
        assert replaced == 0
