from sklearn.datasets import load_diabetes,load_iris,load_linnerud
import numpy as np
rng=np.random.default_rng(108451)
iris=load_iris().data
lin=load_linnerud()
for a,x,y in [('diabetes',*load_diabetes(return_X_y=True)),('petal',iris[:,:3],iris[:,3]),('linnerud',lin.data,lin.target[:,0])]:
 for seed in range(5):
    idx=rng.permutation(len(y))
    i,j,k=np.split(idx,[int(.6*len(y)),int(.8*len(y))])
    np.savez(f'work/{a}-{seed}.npz',train=x[i],target=y[i],groups=i,valid=x[j],valid_y=y[j],test=x[k],test_y=y[k])
for a in range(12):
 for seed in range(3):
    x=rng.uniform(-1.5,1.5,(256,2))
    t,u=x.T
    z=[np.sin(t+u),np.exp(t+u)*np.sin(t+u),np.cos(t*u),np.tanh(u-t),t*np.sin(t),abs(t+u),
       np.sin(t)*np.cos(u),np.cos(2*t-u),np.tanh(t*u)+t,np.exp(t)+u,np.sin(t-u)+t*u,t**3-u**2][a]
    y=2.3*z-.7
    noisy=y+rng.normal(0,.001,len(y))
    np.savez(f'work/law-{a:02d}-{seed}.npz',train=x[:96],target=noisy[:96],groups=np.arange(96),valid=x[96:128],valid_y=noisy[96:128],test=x[128:],test_y=y[128:])
