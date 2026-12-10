# First public particle-adapter qualification

Declared before acquiring or scoring the new adapter on the public simulator. This is a development benchmark: its contracts and source are publicly available and have been inspected. No reference force law, constants or world name enters the Java fit.

## Fixed inputs

- Upstream: `SampsonML/DiscoverPhysics`, unchanged commit `33b7fa9df96de9c35744efd181ca7e5a8dd60ad5`.
- Panel: the three previously unsupported contracts represented by `circle`, `ether`, `hubble`; seeds 0 and 1; active and uniform policies; five paid trajectories per run. All twelve rows remain in the denominator, including failed, nonfinite or abstained outcomes.
- Noise: unchanged public runner rule `round(0.05 * round(sqrt(world_variance), 6), 6)`. Original executor independently adds position noise σ and velocity noise σ/Δt. No clean state or force is provided to fitting.
- Ring controls: radius uniform on [2,10], tangential velocity uniform on [0,2], duration 10 and ten equally spaced samples including time zero.
- Mass-aware controls: five angle-separated probes, radii [6,20], velocity components [-1.5,1.5], log-uniform masses [0.5,4], duration 5 and ten equally spaced samples including time zero. Observed background positions, velocities and masses define proposed initial states.
- Two common calibration trajectories; remaining offers drawn from the same deterministic menu of sixteen. Uniform uses RNG seed +1. Active compares the full fitted law against the uniform-source/no-field law only if the latter's whole-trajectory CV error is at most twice the full law's error plus 1e-12. The shared core chooses maximal finite acceleration disagreement; no positive finite disagreement falls back to the same uniform draw. Each choice is recorded.

## Fixed learner and execution

Use the shared `ParticleDynamics.Options.defaults()`: radial powers [-2,-1.5,-1,-0.5,0,0.5,1], softenings [0,0.1], two-interval trapezoidal velocity balances, at most 512 candidate structures, 5% simplicity tolerance, mass exponents 0/1, optional independent source weights and affine field. The model family was implemented before public outcome inspection. No Fourier or weak-position balance is enabled in this first run.

Java 25 executes the SDK fit, acquisition score and final Velocity-Verlet law with maximum step 0.01 and the existing 100000-step bound. Python only transports inputs, chooses control settings and calls the original evaluator. Its exported `discovered_law` depends on the recorded Java runtime and is not a standalone Python submission. Java fitting calls have a 180-second process timeout; final prediction calls have an 8-second process timeout inside the original evaluator's 10-second call limit.

Before acquisition, the manifest records learner/upstream revisions, adapter sources including Java transport, package versions, classpath content hashes and Java version. Use the actual `CircleEvaluator`, `EtherEvaluator` and `HubbleEvaluator` supplied by upstream; world identities are confined to this grading side. Freeze each law before evaluator access. Scores use the original per-particle position MSE and the public world variance; threshold 0.1 is trajectory-only and does not include explanation scoring or official acceptance.

## Interpretation and next step

Finite execution establishes an executable adapter contract, not competitive accuracy. Historical unsupported labels describe historical runs and are not rewritten. If velocity noise or another model limitation causes poor prediction, preserve this complete run first. A weak-position variant must receive its own protocol and code freeze and use new declared seeds with a paired comparison. No tuning to these public test outcomes is counted as a blind gain.
