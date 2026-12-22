import os, subprocess, re, tempfile
import numpy as np
from pathlib import Path
from sklearn.base import BaseEstimator, RegressorMixin
from sklearn.utils.validation import check_is_fitted
from qualified import export
from equations import predict
from prepare import save_matrix

class Candidate(RegressorMixin, BaseEstimator):
    def __init__(self,random_state=0,distance=False):
        self.distance=distance
        self.random_state=random_state
    def fit(self,X,y):
        self.names_=tuple(X.columns)
        self.n_features_in_=len(self.names_)
        x=np.asarray(X,dtype=float)
        with tempfile.TemporaryDirectory() as folder:
            matrix=Path(folder)/"fit.bin"
            save_matrix(matrix,x,y)
            p=subprocess.run(['java','-XX:-UsePerfData','-XX:ActiveProcessorCount=1','-XX:+UseSerialGC',
                              '-Xmx340m','-cp',os.environ['CP'],'Fit'],input=str(matrix)+'\n',
                             text=True,check=True,capture_output=True,timeout=60)
        status,formula=p.stdout.strip().split('\t')
        if status!='COMPLETED': raise RuntimeError(status)
        self.formula_,self.action_=export(formula,x,y)
        if self.distance:
            from distance import distance_model
            self.formula_=distance_model(x,y,self.formula_)
        return self
    def predict(self,X):
        check_is_fitted(self,'formula_')
        if tuple(X.columns)!=self.names_: raise ValueError('column mismatch')
        return predict(self.formula_,np.asarray(X,dtype=float))
def model(est,X=None):
    return re.sub(r'\bx_(\d+)\b',lambda m:est.names_[int(m[1])],est.formula_)
