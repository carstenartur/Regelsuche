from submit22 import assemble, rank_export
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


audit = []
guarded = assemble(bundle, 1, mode='guarded', audit=audit)
assert guarded == answer
assert [r['index'] for r in audit] == ['0', '1']
assert all(r['selection']['rank'] == 0 for r in audit)
assert set(answer) == {'submission_id', 'expressions'}
for malformed in ("ABORTED\th\tx0\t1,2", "COMPLETED\twrong\tx0\t1,2",
                  "COMPLETED\th\tx0", "COMPLETED\th\tx0\t1", "COMPLETED\th\tx0\t1,2\nextra"):
    try:
        rank_export(malformed, 'h', x[:2], x[:2, 0], 'stable')
    except ValueError:
        continue
    raise AssertionError("accepted invalid solver output")
print('guarded submission and candidate protocol tests passed')
