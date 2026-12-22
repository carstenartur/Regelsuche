from distance import distance_model, pairings
from equations import predict
import numpy as np


def test_permuted_axis_pairs():
    rng = np.random.default_rng(42)
    assert len(list(pairings(tuple(range(6)), 0))) == 15
    for d in [2, 4, 6, 8]:
        x = rng.normal(size=(128, d))
        y = np.linalg.norm(x[:, ::2] - x[:, 1::2], axis=1)
        f = distance_model(x, y + rng.normal(0, .001, len(y)), '1')
        assert np.linalg.norm(predict(f, x) - y) < .01
        assert np.isfinite(predict(f, np.zeros_like(x))).all()
        assert distance_model(x, predict(f, x), f) == f
        np.testing.assert_allclose(predict(distance_model(x, y, f), x), y, rtol=1e-12)
        assert distance_model(x, rng.normal(size=len(x)), '1') == '1'


if __name__ == '__main__':
    test_permuted_axis_pairs()
