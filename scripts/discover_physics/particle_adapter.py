"""Public multi-particle observation contracts; all fitting and dynamics execute in the Java SDK."""
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import subprocess

import numpy as np


@dataclass(frozen=True)
class Runtime:
    command: tuple[str, ...]

    @classmethod
    def configured(cls):
        classpath = os.environ.get("REGELSUCHE_PARTICLE_CLASSPATH")
        if not classpath:
            raise RuntimeError("REGELSUCHE_PARTICLE_CLASSPATH must contain ParticleBridge and the built SDK runtime")
        return cls((os.environ.get("REGELSUCHE_PARTICLE_JAVA", "java"), "-Xmx384m", "-cp", classpath, "ParticleBridge"))

    def call(self, request, timeout=180):
        completed = subprocess.run(self.command, input=json.dumps(request, allow_nan=False) + "\n",
                                   text=True, capture_output=True, timeout=timeout, check=False)
        if completed.returncode:
            raise RuntimeError("Java particle SDK failed: " + completed.stderr[-2000:])
        return json.loads(completed.stdout)


def runtime_evidence():
    """Record executable inputs as content hashes, including generated Java class files."""
    if not os.environ.get("REGELSUCHE_PARTICLE_CLASSPATH"):
        return None
    runtime = Runtime.configured()
    entries = []
    for component in runtime.command[3].split(os.pathsep):
        path = Path(component).resolve()
        if not path.exists():
            raise ValueError(f"missing particle classpath entry: {path}")
        digest = hashlib.sha256()
        files = sorted(path.rglob("*.class")) if path.is_dir() else [path]
        for file in files:
            relative = str(file.relative_to(path)) if path.is_dir() else file.name
            digest.update(relative.encode("utf-8") + b"\0")
            digest.update(hashlib.sha256(file.read_bytes()).digest())
        entries.append(dict(path=str(path), class_files=len(files), sha256=digest.hexdigest()))
    version = subprocess.run([runtime.command[0], "-version"], capture_output=True, text=True, timeout=10, check=True)
    return dict(command=list(runtime.command), version=version.stderr + version.stdout, classpath=entries)


@dataclass(frozen=True)
class ParticleModel:
    encoded: str
    runtime: Runtime
    with_masses: bool

    @property
    def cv_error(self):
        return json.loads(self.encoded)["fit"]["validationError"]

    def source(self):
        payload = json.loads(self.encoded)
        signature = "positions, velocities, masses, duration" if self.with_masses else "positions, velocities, duration"
        masses = "masses" if self.with_masses else "[1.0] * len(positions)"
        # This source is a Java execution bridge, not a second Python force implementation.
        return ("import json\nimport subprocess\n"
                f"_command = {list(self.runtime.command)!r}\n"
                f"_law = json.loads({json.dumps(payload['fit']['law'], allow_nan=False)!r})\n"
                f"def discovered_law({signature}):\n"
                f"    state = dict(positions=positions, velocities=velocities, masses={masses})\n"
                "    request = dict(mode='predict', law=_law, state=state, duration=duration, maximumStep=0.01)\n"
                "    result = subprocess.run(_command, input=json.dumps(request, allow_nan=False)+'\\n',\n"
                "                            text=True, capture_output=True, timeout=8, check=True)\n"
                "    return json.loads(result.stdout)['positions']\n")

    def explanation(self):
        payload = json.loads(self.encoded)
        fit = payload["fit"]
        weak = payload.get("options", {}).get("weakPosition", False)
        balance = ("Observed positions were fitted using compact weak acceleration balances of radial particle forces in the shared Java core. "
                   if weak else "Observed velocity increments were fitted against integral radial particle forces in the shared Java core. ")
        noise = "Position noise" if weak else "Velocity noise"
        return (balance +
                "Entire trajectories were withheld for structure selection; no world identity or reference force entered fitting. "
                "Source weights and any stationary hypothesis were learned from observations. "
                f"The dimensionless trajectory-validation error is {fit['validationError']:.9g}. "
                "The exported law requires the recorded Java runtime; it is not a standalone Python submission. "
                f"{noise} and finite sampling can bias the inferred law.\n"
                + json.dumps(fit, sort_keys=True, allow_nan=False))


def observations(response):
    positions = response["positions"]
    masses = response.get("particle_masses", [1.0] * len(positions[0]))
    return dict(times=response["measurement_times"], positions=positions,
                velocities=response["velocities"], masses=masses)


def ring_settings(rng, count):
    return [dict(ring_radius=float(rng.uniform(2, 10)), initial_tangential_velocity=float(rng.uniform(0, 2)),
                 duration=10., measurement_times=np.linspace(0, 10, 10).tolist()) for _ in range(count)]


def mass_settings(rng, count):
    requests = []
    for _ in range(count):
        angles = np.arange(5) * 2 * np.pi / 5 + rng.uniform(-.2, .2, 5)
        radii = rng.uniform(6, 20, 5)
        requests.append(dict(probe_positions=np.column_stack([radii * np.cos(angles), radii * np.sin(angles)]).tolist(),
                             probe_velocities=rng.uniform(-1.5, 1.5, (5, 2)).tolist(),
                             probe_masses=np.exp(rng.uniform(np.log(.5), np.log(4), 5)).tolist(),
                             duration=5., measurement_times=np.linspace(0, 5, 10).tolist()))
    return requests


def initial_state(request, observed):
    if "ring_radius" in request:
        count = len(observed["positions"][0]) - 1
        angles = np.arange(count) * 2 * np.pi / count
        positions = np.vstack([[0., 0.], request["ring_radius"] * np.column_stack([np.cos(angles), np.sin(angles)])])
        velocities = np.vstack([[0., 0.], request["initial_tangential_velocity"] * np.column_stack([-np.sin(angles), np.cos(angles)])])
        return dict(positions=positions.tolist(), velocities=velocities.tolist(), masses=[1.] * len(positions))
    background = observed["background_initial_positions"]
    return dict(positions=background + request["probe_positions"],
                velocities=observed["background_initial_velocities"] + request["probe_velocities"],
                masses=observed["particle_masses"][:len(background)] + request["probe_masses"])


def acquire(run, seed, budget, active, with_masses, runtime=None):
    if not 2 <= budget <= 18:
        raise ValueError("particle experiment budget must be 2..18")
    runtime = runtime or Runtime.configured()
    rng, choices = np.random.default_rng(seed), np.random.default_rng(seed + 1)
    settings = mass_settings if with_masses else ring_settings
    initial, menu = settings(rng, 2), settings(rng, 16)
    tape, trajectories = [], []
    for request in initial:
        response, = run([request])
        tape.append(dict(request=request, response=response, calibration=True))
        trajectories.append(observations(response))
    for _ in range(budget - 2):
        choice, decision = int(choices.integers(len(menu))), "uniform"
        if active:
            fitted = runtime.call(dict(mode="fit", trajectories=trajectories))
            selection = runtime.call(dict(mode="select", laws=fitted.get("hypotheses", []),
                                          states=[initial_state(request, tape[0]["response"]) for request in menu]))
            if selection["choice"] >= 0:
                choice, decision = selection["choice"], "acceleration-disagreement"
            else:
                decision = "uniform-no-finite-disagreement"
        request = menu.pop(choice)
        response, = run([request])
        tape.append(dict(request=request, response=response, acquisition=decision))
        trajectories.append(observations(response))
    fitted = runtime.call(dict(mode="fit", trajectories=trajectories))
    if fitted.get("status") == "abstained":
        raise ValueError("particle SDK abstained: no identifiable finite force model")
    return ParticleModel(json.dumps(fitted, allow_nan=False, sort_keys=True), runtime, with_masses), tape


def collect_uniform(run, seed, budget, with_masses, observer=None):
    """Acquire the same uniform-policy tape without fitting, so all comparison arms share observations."""
    if not 2 <= budget <= 18:
        raise ValueError("particle experiment budget must be 2..18")
    rng, choices = np.random.default_rng(seed), np.random.default_rng(seed + 1)
    settings = mass_settings if with_masses else ring_settings
    initial, menu = settings(rng, 2), settings(rng, 16)
    tape = []
    for request in initial:
        response, = run([request])
        tape.append(dict(request=request, response=response, calibration=True))
        if observer is not None:
            observer(tape)
    for _ in range(budget - 2):
        request = menu.pop(int(choices.integers(len(menu))))
        response, = run([request])
        tape.append(dict(request=request, response=response, acquisition="uniform"))
        if observer is not None:
            observer(tape)
    return tape


def acquire_ring(run, seed, budget, active, stop_nmse=None, confirmations=1):
    if stop_nmse is not None or confirmations != 1:
        raise ValueError("particle adapters currently use a fixed acquisition budget without early confirmation")
    return acquire(run, seed, budget, active, False)


def acquire_masses(run, seed, budget, active, stop_nmse=None, confirmations=1):
    if stop_nmse is not None or confirmations != 1:
        raise ValueError("particle adapters currently use a fixed acquisition budget without early confirmation")
    return acquire(run, seed, budget, active, True)
