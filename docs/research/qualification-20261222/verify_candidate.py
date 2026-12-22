from qualified import export
from equations import predict
import numpy as np
x=np.linspace(.1,2.,64).reshape(-1,1)
for formula, expected in [('x0**(-1.0)','x_0 ** (-1)'),('0.5*x0','1 / 2 * x_0')]:
    y=predict(formula.replace('x0','x_0'),x)
    candidate,reason=export(formula,x,y)
    assert candidate==expected,(candidate,expected)
    np.testing.assert_array_equal(predict(candidate,x),y)
assert export('exp(90*x0)',x,x[:,0])[1]=='fallback'
print('export tests passed')
