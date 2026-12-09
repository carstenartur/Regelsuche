# Frozen comparison of recombined nonlinear response functions

Compare the existing Java SDK broad search with the identical search plus one optional fit-fold generator. Both arms return their ordinary first model. Freeze the four anonymous response families and evaluation below before implementing the generator. These constructed families test the intended grammar, including an out-of-grammar negative control. They are development evidence, not an external benchmark.

For each family and seed 173, 419 and 881 use a fresh java.util.Random seeded with that seed. Generate 120 training rows with two independent uniform coordinates in [-1,1] and then 160 fresh evaluation rows with independent uniform coordinates in [-2,2]. Generate each coordinate as range*(2*nextDouble()-1). The third coordinate is absent. In each family, a row's response is

1. 0.3 + 1.7*cos(2.4*x0)*sin(1.3*x1)
2. -0.6 + 0.9*exp(-0.74*x0)*tanh(1.85*x1)
3. 1.2 - 0.8*sin(1.65*x0) + 1.4*tanh(2.2*x1)
4. 2*nextDouble()-1 independently of the coordinates, taking the draw immediately after each pair.

Run both arms on the same arrays. Count a result as a numerical recovery when its evaluation mean squared error divided by the population variance of the evaluation targets is at most 1e-8. Include every family and seed, negative controls and errors. Report per-case scores, elapsed search time and selected family. The evaluation targets and family labels do not enter discovery. Treat these noiseless recoveries as predictive evidence, distinct from symbolic identities. Do not select thresholds or features based on the trial results.
