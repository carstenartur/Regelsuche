import unittest
from math import inf
from estimate import checkpoint, forecast, score, historical
from pathlib import Path


class EstimateTests(unittest.TestCase):
    def test_strict_winning_suffix(self):
        points = [(1,0),(2,5),(3,2),(4,6),(5,7)]
        self.assertEqual(checkpoint(points,2),4)
        self.assertEqual(checkpoint(points,1),2)
        self.assertEqual(checkpoint(points,7),inf)

    def test_no_lookahead_and_strict_integer_rounding(self):
        points = [(i,2*i) for i in range(1,34)]
        for robust in (False,True):
            for future in (-1e6,1e6):
                self.assertEqual(forecast(points+[(34,future)],70,32,robust),('forecast',36))
            self.assertEqual(forecast(points,66,32,robust),('forecast',34))
            self.assertEqual(forecast(points,60,32,robust),('ahead',31))
            self.assertEqual(forecast([(n,-v) for n,v in points],60,32,robust),('no_slope',inf))

    def test_robust_slope(self):
        points = [(i,2*i) for i in range(1,34)]
        points[16] = (17,90)
        self.assertEqual(forecast(points,70,32,True),('forecast',36))
        self.assertEqual(forecast(points,70,32,False),('no_slope',inf))

    def test_censoring(self):
        self.assertEqual(score(50,inf,100),(50,1))
        self.assertEqual(score(inf,80,100),(25,0))
        self.assertEqual(score(inf,inf,100),(0,0))

    def test_prior(self):
        self.assertEqual(historical(Path(__file__).resolve().parents[1]/'data')[4,'hit']['short'],765352)


if __name__=='__main__':
    unittest.main()
