from submit22 import assemble
from equations import predict
import numpy as np
x = np.linspace(1.,2.,64).reshape(-1,1)
tasks = {str(i):dict(X=x.tolist(),y=(x[:,0]*(i+2)).tolist()) for i in (1,0)}
bundle = dict(submission_id="local-test",problems=tasks)
answer = assemble(bundle,2)
assert answer['submission_id']==bundle['submission_id']
for i,form in enumerate(answer["expressions"]):
    np.testing.assert_allclose(predict(form,x),tasks[str(i)]["y"])
for bad in [{}, {"1":tasks["1"]}]:
    try: assemble(dict(submission_id="local-test",problems=bad),1)
    except ValueError: continue
    raise AssertionError("accepted incorrect index")
print('submission tests passed')
