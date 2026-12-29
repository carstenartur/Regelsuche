import unittest
from analyse import crossing


class CrossingTests(unittest.TestCase):
    def test_strict_and_sustained(self):
        points = [(1,-2),(10,4),(20,2),(30,5),(40,6)]
        self.assertEqual((30,20),crossing(points,2))
        self.assertEqual((10,1),crossing(points,1))
        self.assertEqual((0,0),crossing(points,6))
        self.assertEqual((0,0),crossing(points,2,4))
        self.assertEqual((10,1),crossing(points,1,4))
        self.assertEqual((1,0),crossing([(1,1)],0))


if __name__=='__main__':
    unittest.main()
