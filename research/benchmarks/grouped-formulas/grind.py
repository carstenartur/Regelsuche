"""Load measured centreless grinding data. Use disjoint setting groups for all model tuning."""
from hashlib import sha256
from io import BytesIO
from pathlib import Path
from urllib.request import urlopen

import numpy as np
from scipy.io import loadmat

URL = ("https://raw.githubusercontent.com/lohitpentakota-2311/Bayesian-Roundness-Analysis/"
       "4070254babb60a0621660955a11f9420adc6439a/data/InputData.mat")
SHA256 = "3e318c4be56f71f8fd4384d5d5df2c76a4eb7d0399154731b74b609b20d394fe"
SETTINGS = ("hw_mm", "Feed", "Feed-Vel", "CW_rpm")
# Fixed by physical role, independent of the labels. Computed on the completed cut.
SIGNALS = ("Pos-X Std", "Pos-X1 Std", "CW-Speed Std", "CW-IQ RMS", "X-IQ RMS", "X1-IQ RMS")
FEATURES = SETTINGS + SIGNALS


def load(full=False, path=None):
    """Return X, y in micrometres, integer group IDs. full=True retains all 140 raw columns."""
    source = Path(path) if path is not None else Path(__file__).with_name("InputData.mat")
    if source.is_file():
        blob = source.read_bytes()
    elif path is None:
        with urlopen(URL, timeout=60) as response:
            blob = response.read()
    else:
        raise FileNotFoundError(source)
    if sha256(blob).hexdigest() != SHA256:
        raise ValueError("Unexpected InputData.mat SHA-256")
    raw = loadmat(BytesIO(blob), simplify_cells=True, variable_names=["x", "y", "FeatureNames"])
    names = tuple(raw["FeatureNames"])
    x, y = raw["x"], raw["y"]
    if x.shape != (242, 140) or y.shape != (242,) or len(set(names)) != 140 or names[-4:] != SETTINGS:
        raise ValueError("Unexpected grinding dataset shape or settings")
    if not np.isfinite(x).all() or not np.isfinite(y).all():
        raise ValueError("Nonfinite grinding observations")
    unique, groups = np.unique(x[:, -4:], axis=0, return_inverse=True)
    if len(unique) != 185:
        raise ValueError("Unexpected process groups")
    if not full:
        x = x[:, [names.index(name) for name in FEATURES]]
    return x, y, groups.ravel()


if __name__ == "__main__":
    data, target, group = load()
    print(data.shape, target.shape, np.unique(group).size, FEATURES)
