"""One of the five seeds of the NOx paper, with its source-only Extra Trees settings."""
from evaluate import measure
from sklearn.ensemble import ExtraTreesRegressor
from pathlib import Path
import os,sys
def model(name,x,y,g,q):
    et=ExtraTreesRegressor(n_estimators=451,max_depth=26,max_features=.8,min_samples_leaf=1,
                           min_samples_split=3,n_jobs=1,random_state=42)
    yield 'ET451 seed 42','',et.fit(x,y).predict(q)
if __name__=='__main__':
    assert len(os.sched_getaffinity(0))==1
    measure(Path('work/gas-'+sys.argv[1]+'.npz'),'ET451',model)
