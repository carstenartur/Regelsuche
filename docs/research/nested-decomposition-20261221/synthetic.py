"""Mechanism probes, branch ambiguities, independent subtrees and negative controls."""
import hashlib
import json
from pathlib import Path
import numpy as np
from numpy import exp, sin, cos, log, sqrt, tanh, arctan

laws = {
    "mixed_sine": lambda x,y,z,a,b,c: sin(a*x+b*y*z+c),
    "log_sine": lambda x,y,z,a,b,c: log(2+sin(x*y)+a*z),
    "two_branches": lambda x,y,z,a,b,c: log(2+a*sin(x)*cos(y)+b*z),
    "double_outer": lambda x,y,z,a,b,c: exp(sin(a*x+b*y*z)),
    "triple_outer": lambda x,y,z,a,b,c: sin(exp(a*x-b*y)),
    "four_outer": lambda x,y,z,a,b,c: exp(tanh(sin(arctan(a*x+b*z)))),
    "five_outer": lambda x,y,z,a,b,c: sin(tanh(exp(sin(arctan(a*x+b*y+c*z))))),
    "root_ratio": lambda x,y,z,a,b,c: sqrt((2+a*x+b*z)/(2+c*y)),
    "tanh_ratio": lambda x,y,z,a,b,c: tanh((a+sin(x))/(2+b*y*z)),
    "exp_product": lambda x,y,z,a,b,c: exp(a*sin(x)*exp(y)+b*z),
    "nested_add": lambda x,y,z,a,b,c: sin(a*x+b*y)+cos(c*y*z),
    "mixed_product": lambda x,y,z,a,b,c: log(2+x)*sin(y+b*z),
    "ambiguous": lambda x,y,z,a,b,c: sin(5*x+3*y+c),
    "root_abs": lambda x,y,z,a,b,c: abs(x*y-b*z),
    "chirp": lambda x,y,z,a,b,c: exp(-a*x)*sin(b*x*x+y*z),
    "nested_div": lambda x,y,z,a,b,c: exp(sin((a*x+b*z)/(2+c*y))),
    "coupled": lambda x,y,z,a,b,c: sin(exp(a*x)+cos(b*y*z)),
    "nested_log": lambda x,y,z,a,b,c: log(2+log(2+a*x*y+b*z)),
    "three_factor": lambda x,y,z,a,b,c: sin(a*x*y*z+b*x),
    "distractors": lambda x,y,z,a,b,c: tanh(sin(a*x+b*z)),
}
root = Path("synthetic")
root.mkdir()
cases = {}
for group, law in laws.items():
    for seed in range(4):
        key = hashlib.sha256(f"nested-probe-v1-{group}-{seed}".encode()).hexdigest()[:24]
        rng = np.random.default_rng(int(key,16))
        params = rng.uniform(.22,.55,3)
        info = dict(group=group,seed=seed,noise=seed==3)
        for part,n in [("train",128),("external",192)]:
            X = rng.uniform(-.6,.6,(n,6 if group=="distractors" else 3))
            if part == "external":
                X[:,0] = rng.choice([-1,1],n)*rng.uniform(.68,1.15,n)
            y = law(*X[:,:3].T,*params)
            if info["noise"] and part=="train":
                y += rng.normal(0,1e-4,n)
            assert np.isfinite(y).all()
            data = np.array(X.shape,dtype=">i4").tobytes()+np.column_stack((X,y)).astype(">f8").tobytes()
            (root/(key+"."+part)).write_bytes(data)
            info[part] = hashlib.sha256(data).hexdigest()
        cases[key]=info
(root/"manifest.json").write_text(json.dumps(cases,sort_keys=True,indent=2))
