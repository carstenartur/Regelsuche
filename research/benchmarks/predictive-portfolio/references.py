from evaluate import measure
from sklearn.ensemble import ExtraTreesRegressor, RandomForestRegressor, HistGradientBoostingRegressor
from sklearn.linear_model import Ridge
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
from pathlib import Path
import os
assert len(os.sched_getaffinity(0))==1
def candidates(name,x,y,g,q):
    for i,model in enumerate(models):
        yield str(i),repr(model),model.fit(x,y).predict(q)
for d in ['diabetes','petal','linnerud']:
    for f in sorted(Path('work').glob(d+'-*.npz')):
        for arm,models in [('ridge',[make_pipeline(StandardScaler(),Ridge(alpha=a)) for a in [.001,1,10,100]]),
            ('extra',[ExtraTreesRegressor(n_estimators=200,min_samples_leaf=i,n_jobs=1,random_state=42) for i in [1,3,6]]),
            ('forest',[RandomForestRegressor(n_estimators=200,min_samples_leaf=i,n_jobs=1,random_state=42) for i in [1,3,6]]),
            ('hist',[HistGradientBoostingRegressor(min_samples_leaf=i,random_state=42) for i in [2,5,10]])]:
            measure(f,arm,candidates)
