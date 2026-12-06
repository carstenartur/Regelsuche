import unittest

import numpy as np

from probe_search import _radial_basis, fields
from cloud_field_study import CloudProbeLaw, FrozenResponses, cloud_fields, paid_data


class CloudFieldTest(unittest.TestCase):
    def test_isotropic_cloud_reproduces_radial_field_and_collapsed_cloud_stays_finite(self):
        points = np.array([[1., 0.], [0., 1.], [-1., 0.], [0., -1.], [3., .5]])
        for length in (.25, 3.):
            np.testing.assert_array_equal(_radial_basis(points, 1)(-1.5, length), fields(points, 1, -1.5, length))
            np.testing.assert_allclose(cloud_fields(points, 1, -1.5, length), fields(points, 1, -1.5, length))
            collapsed = np.zeros_like(points)
            self.assertTrue(np.isfinite(cloud_fields(collapsed, 1, -2., length)).all())

    def test_tensor_rotates_translates_and_preserves_visible_interactions(self):
        points = np.array([[1., 0.], [-1., 0.], [0., .1], [3., .5]])
        rotation = np.array([[0., -1.], [1., 0.]])
        settings = (1, -1., .25)
        anisotropic = cloud_fields(points, *settings)
        radial = fields(points, *settings)
        np.testing.assert_array_equal(anisotropic[..., 0], radial[..., 0])
        self.assertFalse(np.allclose(anisotropic[..., 1], radial[..., 1]))
        moved = cloud_fields(points @ rotation + [4., -9.], *settings)
        for col in (0, 1):
            np.testing.assert_allclose(anisotropic[..., col] @ rotation, moved[..., col], atol=1e-12)
        batched = cloud_fields(np.stack((points, points)), *settings)
        np.testing.assert_allclose(batched[0], anisotropic)

    def test_export_replays_training_acceleration_and_rejects_mismatched_tapes(self):
        points = np.array([[1., 0.], [-1., 0.], [0., .1], [3., .5]])
        model = CloudProbeLaw(1, -1., .25, (.2, .7), 0.)
        namespace = {}
        exec(model.source(), namespace)
        np.testing.assert_allclose(namespace['fields'](points, 1, -1., .25) @ model.coefficients,
                                   model.acceleration(points))
        with self.assertRaises(ValueError):
            FrozenResponses([dict(x=1)], [dict(y=2)]).run([dict(x=2)])
        with self.assertRaises(ValueError):
            paid_data(dict(acquisitions=[{}]*4))


if __name__ == '__main__':
    unittest.main()
